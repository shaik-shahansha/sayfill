using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;

namespace Sayfill
{
    public sealed class NativeApi : IDisposable
    {
        [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
        private static extern IntPtr LoadLibraryW(string lpFileName);

        [DllImport("kernel32", CharSet = CharSet.Ansi, SetLastError = true, BestFitMapping = false)]
        private static extern IntPtr GetProcAddress(IntPtr hModule, string procName);

        [DllImport("kernel32", SetLastError = true)]
        private static extern bool FreeLibrary(IntPtr hModule);

        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int VersionFn();
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int ThreadsFn();
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate IntPtr LoadModelFn(IntPtr asrPath, IntPtr vadPath, IntPtr paraPath, int threads);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate void FreeHandleFn(IntPtr handle);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate IntPtr CreateSessionFn(IntPtr model, IntPtr language);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate IntPtr PushFn(IntPtr session, IntPtr samples, int len);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate IntPtr FinishFn(IntPtr session);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate IntPtr LastErrorFn();

        private IntPtr module;
        private VersionFn version;
        private ThreadsFn defaultThreads;
        private LoadModelFn loadModel;
        private FreeHandleFn freeModel;
        private CreateSessionFn createSession;
        private PushFn push;
        private FinishFn finish;
        private FreeHandleFn freeSession;
        private LastErrorFn lastError;

        public static NativeApi Load(string dllPath)
        {
            if (!File.Exists(dllPath)) throw new FileNotFoundException("Native engine DLL is missing.", dllPath);
            NativeApi api = new NativeApi();
            api.module = LoadLibraryW(dllPath);
            if (api.module == IntPtr.Zero)
                throw new InvalidOperationException("Could not load native engine DLL (error " + Marshal.GetLastWin32Error() + ").");
            api.version = api.bind<VersionFn>("sayfill_version");
            api.defaultThreads = api.bind<ThreadsFn>("sayfill_default_threads");
            api.loadModel = api.bind<LoadModelFn>("sayfill_load_model");
            api.freeModel = api.bind<FreeHandleFn>("sayfill_free_model");
            api.createSession = api.bind<CreateSessionFn>("sayfill_create_session");
            api.push = api.bind<PushFn>("sayfill_push");
            api.finish = api.bind<FinishFn>("sayfill_finish");
            api.freeSession = api.bind<FreeHandleFn>("sayfill_free_session");
            api.lastError = api.bind<LastErrorFn>("sayfill_last_error");
            return api;
        }

        private T bind<T>(string name) where T : class
        {
            IntPtr p = GetProcAddress(module, name);
            if (p == IntPtr.Zero) throw new EntryPointNotFoundException("Native engine export missing: " + name);
            return (T)(object)Marshal.GetDelegateForFunctionPointer(p, typeof(T));
        }

        public int Version() { return version(); }
        public int DefaultThreads() { return defaultThreads(); }
        public string LastError() { return PtrToStringUtf8(lastError()); }

        public IntPtr LoadModel(string asrPath, string vadPath, string paraPath, int threads)
        {
            IntPtr pAsr = Utf8Ptr(asrPath);
            IntPtr pVad = Utf8Ptr(vadPath);
            IntPtr pPara = Utf8Ptr(paraPath);
            try
            {
                return loadModel(pAsr, pVad, pPara, threads);
            }
            finally
            {
                Marshal.FreeHGlobal(pAsr);
                Marshal.FreeHGlobal(pVad);
                Marshal.FreeHGlobal(pPara);
            }
        }

        public void FreeModel(IntPtr model) { if (model != IntPtr.Zero) freeModel(model); }

        public IntPtr CreateSession(IntPtr model, string language)
        {
            IntPtr pLang = Utf8Ptr(language);
            try { return createSession(model, pLang); }
            finally { Marshal.FreeHGlobal(pLang); }
        }

        public string Push(IntPtr session, float[] samples, int len)
        {
            if (len <= 0) return "[]";
            GCHandle handle = GCHandle.Alloc(samples, GCHandleType.Pinned);
            try
            {
                IntPtr p = push(session, handle.AddrOfPinnedObject(), len);
                return PtrToStringUtf8(p);
            }
            finally { handle.Free(); }
        }

        public string Finish(IntPtr session)
        {
            return PtrToStringUtf8(finish(session));
        }

        public void FreeSession(IntPtr session) { if (session != IntPtr.Zero) freeSession(session); }

        private static IntPtr Utf8Ptr(string value)
        {
            if (value == null) value = "";
            byte[] bytes = Encoding.UTF8.GetBytes(value);
            IntPtr p = Marshal.AllocHGlobal(bytes.Length + 1);
            Marshal.Copy(bytes, 0, p, bytes.Length);
            Marshal.WriteByte(p, bytes.Length, 0);
            return p;
        }

        private static string PtrToStringUtf8(IntPtr p)
        {
            if (p == IntPtr.Zero) return "";
            int len = 0;
            while (Marshal.ReadByte(p, len) != 0) len++;
            if (len == 0) return "";
            byte[] bytes = new byte[len];
            Marshal.Copy(p, bytes, 0, len);
            return Encoding.UTF8.GetString(bytes);
        }

        public void Dispose()
        {
            if (module != IntPtr.Zero)
            {
                FreeLibrary(module);
                module = IntPtr.Zero;
            }
        }
    }

    public sealed class WaveInCapture : IDisposable
    {
        private const int CallbackFunction = 0x00030000;
        private const int WimData = 0x3C0; // MM_WIM_DATA — waveIn buffer is ready (0x3BD is waveOut WOM_DONE)
        private const uint WaveMapper = 0xFFFFFFFF; // use the Windows default recording device
        private const int SampleRate = 16000;
        private const int BufferSamples = 1600; // 100 ms at 16 kHz

        [StructLayout(LayoutKind.Sequential)]
        private struct WAVEFORMATEX
        {
            public ushort wFormatTag;
            public ushort nChannels;
            public uint nSamplesPerSec;
            public uint nAvgBytesPerSec;
            public ushort nBlockAlign;
            public ushort wBitsPerSample;
            public ushort cbSize;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct WAVEHDR
        {
            public IntPtr lpData;
            public uint dwBufferLength;
            public uint dwBytesRecorded;
            public IntPtr dwUser;
            public uint dwFlags;
            public uint dwLoops;
            public IntPtr lpNext;
            public IntPtr reserved;
        }

        private delegate void WaveInProc(IntPtr hwi, uint uMsg, IntPtr dwInstance, IntPtr dwParam1, IntPtr dwParam2);

        [DllImport("winmm.dll", CharSet = CharSet.Auto, SetLastError = true)]
        private static extern int waveInOpen(out IntPtr hWaveIn, uint uDeviceID, ref WAVEFORMATEX lpFormat, WaveInProc dwCallback, IntPtr dwInstance, int dwFlags);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInPrepareHeader(IntPtr hWaveIn, IntPtr lpWaveInHdr, int uSize);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInUnprepareHeader(IntPtr hWaveIn, IntPtr lpWaveInHdr, int uSize);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInAddBuffer(IntPtr hWaveIn, IntPtr lpWaveInHdr, int uSize);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInStart(IntPtr hWaveIn);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInStop(IntPtr hWaveIn);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInReset(IntPtr hWaveIn);
        [DllImport("winmm.dll", SetLastError = true)]
        private static extern int waveInClose(IntPtr hWaveIn);

        private readonly BlockingCollection<float[]> queue = new BlockingCollection<float[]>();
        private readonly object sync = new object();
        private readonly List<IntPtr> headers = new List<IntPtr>();
        private readonly List<IntPtr> buffers = new List<IntPtr>();
        private IntPtr hwi = IntPtr.Zero;
        private WaveInProc proc;
        private volatile bool running;
        private volatile bool closing;

        public void Start()
        {
            WAVEFORMATEX fmt = new WAVEFORMATEX();
            fmt.wFormatTag = 1; // PCM
            fmt.nChannels = 1;
            fmt.nSamplesPerSec = SampleRate;
            fmt.wBitsPerSample = 16;
            fmt.nBlockAlign = 2;
            fmt.nAvgBytesPerSec = SampleRate * 2;
            fmt.cbSize = 0;

            proc = onWaveIn;
            int rc = waveInOpen(out hwi, WaveMapper, ref fmt, proc, IntPtr.Zero, CallbackFunction);
            if (rc != 0)
                throw new IOException("Could not open the microphone (waveInOpen error " + rc + "). Check that a microphone is connected and allowed for desktop apps in Windows privacy settings.");

            try
            {
                int bufferBytes = BufferSamples * 2;
                int headerSize = Marshal.SizeOf(typeof(WAVEHDR));
                for (int i = 0; i < 4; i++)
                {
                    IntPtr data = Marshal.AllocHGlobal(bufferBytes);
                    IntPtr hdrPtr = Marshal.AllocHGlobal(headerSize);
                    WAVEHDR hdr = new WAVEHDR();
                    hdr.lpData = data;
                    hdr.dwBufferLength = (uint)bufferBytes;
                    Marshal.StructureToPtr(hdr, hdrPtr, false);
                    headers.Add(hdrPtr);
                    buffers.Add(data);
                    rc = waveInPrepareHeader(hwi, hdrPtr, headerSize);
                    if (rc != 0) throw new IOException("Could not prepare microphone buffer (error " + rc + ").");
                    rc = waveInAddBuffer(hwi, hdrPtr, headerSize);
                    if (rc != 0) throw new IOException("Could not queue microphone buffer (error " + rc + ").");
                }
                running = true;
                closing = false;
                rc = waveInStart(hwi);
                if (rc != 0) throw new IOException("Could not start microphone capture (error " + rc + ").");
            }
            catch
            {
                releaseNative();
                throw;
            }
        }

        private void onWaveIn(IntPtr hwiHandle, uint uMsg, IntPtr dwInstance, IntPtr dwParam1, IntPtr dwParam2)
        {
            if (uMsg != WimData || dwParam1 == IntPtr.Zero) return;
            lock (sync)
            {
                if (!running)
                    return;
                try
                {
                    WAVEHDR hdr = (WAVEHDR)Marshal.PtrToStructure(dwParam1, typeof(WAVEHDR));
                    int count = (int)(hdr.dwBytesRecorded / 2);
                    if (count > 0)
                    {
                        short[] tmp = new short[count];
                        Marshal.Copy(hdr.lpData, tmp, 0, count);
                        float[] samples = new float[count];
                        for (int i = 0; i < count; i++) samples[i] = tmp[i] / 32768f;
                        try { queue.Add(samples); } catch (InvalidOperationException) { }
                    }
                    if (!closing)
                    {
                        // Keep WHDR_PREPARED set; only clear WHDR_DONE. Zeroing all flags makes
                        // waveInAddBuffer reject the buffer after the first four callbacks, which
                        // limits capture to ~400 ms and produces no transcript.
                        hdr.dwFlags = hdr.dwFlags & ~0x1u;
                        hdr.dwBytesRecorded = 0;
                        Marshal.StructureToPtr(hdr, dwParam1, false);
                        waveInAddBuffer(hwiHandle, dwParam1, Marshal.SizeOf(typeof(WAVEHDR)));
                    }
                }
                catch { }
            }
        }

        public bool TryTake(out float[] samples, int timeoutMs)
        {
            if (queue.TryTake(out samples, timeoutMs)) return true;
            samples = null;
            return false;
        }

        public bool TryTakeNow(out float[] samples)
        {
            return queue.TryTake(out samples);
        }

        public bool IsCompleted { get { return queue.IsCompleted; } }

        public void Stop()
        {
            if (hwi == IntPtr.Zero)
            {
                try { queue.CompleteAdding(); } catch { }
                return;
            }
            closing = true;
            try { waveInStop(hwi); } catch { }
            try { waveInReset(hwi); } catch { }
            releaseNative();
            running = false;
            try { queue.CompleteAdding(); } catch { }
        }

        private void releaseNative()
        {
            lock (sync)
            {
                if (hwi != IntPtr.Zero)
                {
                    int headerSize = Marshal.SizeOf(typeof(WAVEHDR));
                    foreach (IntPtr hdrPtr in headers)
                    {
                        try { waveInUnprepareHeader(hwi, hdrPtr, headerSize); } catch { }
                        Marshal.FreeHGlobal(hdrPtr);
                    }
                    foreach (IntPtr buf in buffers) Marshal.FreeHGlobal(buf);
                    headers.Clear();
                    buffers.Clear();
                    try { waveInClose(hwi); } catch { }
                    hwi = IntPtr.Zero;
                }
            }
        }

        public void Dispose()
        {
            if (hwi != IntPtr.Zero) Stop();
            try { queue.Dispose(); } catch { }
        }
    }

    public static class TextInjector
    {
        [StructLayout(LayoutKind.Sequential)]
        private struct MOUSEINPUT
        {
            public int dx;
            public int dy;
            public uint mouseData;
            public uint dwFlags;
            public uint time;
            public IntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct KEYBDINPUT
        {
            public ushort wVk;
            public ushort wScan;
            public uint dwFlags;
            public uint time;
            public IntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Explicit)]
        private struct INPUTUNION
        {
            [FieldOffset(0)] public MOUSEINPUT mi;
            [FieldOffset(0)] public KEYBDINPUT ki;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct INPUT
        {
            public uint type;
            public INPUTUNION u;
        }

        [DllImport("user32.dll", SetLastError = true)]
        private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

        [DllImport("user32.dll")]
        public static extern IntPtr GetForegroundWindow();

        [DllImport("user32.dll")]
        private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);

        public static bool IsForegroundOwnedByCurrentProcess()
        {
            IntPtr fg = GetForegroundWindow();
            if (fg == IntPtr.Zero) return false;
            uint pid;
            GetWindowThreadProcessId(fg, out pid);
            return pid == (uint)System.Diagnostics.Process.GetCurrentProcess().Id;
        }

        public static bool InsertUnicode(string text)
        {
            if (string.IsNullOrEmpty(text)) return true;
            string clean = text.Replace("\r\n", " ").Replace("\n", " ").Replace("\r", " ");
            const int chunkChars = 1024;
            for (int offset = 0; offset < clean.Length; offset += chunkChars)
            {
                int count = Math.Min(chunkChars, clean.Length - offset);
                INPUT[] inputs = new INPUT[count * 2];
                for (int i = 0; i < count; i++)
                {
                    ushort scan = (ushort)clean[offset + i];
                    inputs[i * 2].type = 1; // INPUT_KEYBOARD
                    inputs[i * 2].u.ki.wVk = 0;
                    inputs[i * 2].u.ki.wScan = scan;
                    inputs[i * 2].u.ki.dwFlags = 0x0004; // KEYEVENTF_UNICODE
                    inputs[i * 2 + 1].type = 1;
                    inputs[i * 2 + 1].u.ki.wVk = 0;
                    inputs[i * 2 + 1].u.ki.wScan = scan;
                    inputs[i * 2 + 1].u.ki.dwFlags = 0x0004 | 0x0002; // UNICODE + KEYUP
                }
                uint sent = SendInput((uint)inputs.Length, inputs, Marshal.SizeOf(typeof(INPUT)));
                if (sent != inputs.Length) return false;
            }
            return true;
        }
    }
}
