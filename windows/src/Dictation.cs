using System;
using System.Collections.Generic;
using System.Collections.Concurrent;
using System.IO;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;

namespace Sayfill
{
    public enum DictationState { Idle, Loading, Listening, Processing, Error }
    public enum DictationMode { External, TestPad }

    public class DictationEventArgs : EventArgs
    {
        public DictationState State;
        public DictationMode Mode;
        public string Message;
        public string Text;
    }

    public class DictationManager
    {
        public static readonly DictationManager Instance = new DictationManager();

        private class Word
        {
            public string Text;
            public bool Join;
        }

        private class Accumulator
        {
            private readonly List<Word> committed = new List<Word>();
            private List<Word> open = new List<Word>();
            private List<Word> tail = new List<Word>();
            private static readonly JavaScriptSerializer js = new JavaScriptSerializer();

            public void Reset()
            {
                committed.Clear();
                open = new List<Word>();
                tail = new List<Word>();
            }

            public void Apply(string json)
            {
                if (string.IsNullOrEmpty(json)) return;
                object parsed;
                try { parsed = js.DeserializeObject(json); }
                catch { return; }
                object[] events = parsed as object[];
                if (events == null) return;
                foreach (object item in events)
                {
                    Dictionary<string, object> ev = item as Dictionary<string, object>;
                    if (ev == null || !ev.ContainsKey("type")) continue;
                    string type = Convert.ToString(ev["type"]);
                    if (type == "commit")
                    {
                        committed.AddRange(readWords(ev.ContainsKey("words") ? ev["words"] as object[] : null));
                        open = new List<Word>();
                        tail = new List<Word>();
                    }
                    else if (type == "replace")
                    {
                        committed.Clear();
                        committed.AddRange(readWords(ev.ContainsKey("words") ? ev["words"] as object[] : null));
                        open = new List<Word>();
                        tail = new List<Word>();
                    }
                    else if (type == "partial")
                    {
                        open = readWords(ev.ContainsKey("open") ? ev["open"] as object[] : null);
                        tail = readWords(ev.ContainsKey("tail") ? ev["tail"] as object[] : null);
                    }
                }
            }

            private static List<Word> readWords(object[] array)
            {
                List<Word> result = new List<Word>();
                if (array == null) return result;
                foreach (object item in array)
                {
                    Dictionary<string, object> obj = item as Dictionary<string, object>;
                    if (obj == null) continue;
                    string text = obj.ContainsKey("text") && obj["text"] != null ? Convert.ToString(obj["text"]) : "";
                    if (text.Length == 0) continue;
                    bool join = obj.ContainsKey("join") && obj["join"] != null && Convert.ToBoolean(obj["join"]);
                    result.Add(new Word { Text = text, Join = join });
                }
                return result;
            }

            public string Text()
            {
                List<Word> all = new List<Word>(committed.Count + open.Count + tail.Count);
                all.AddRange(committed);
                all.AddRange(open);
                all.AddRange(tail);
                return joinWords(all);
            }

            private static string joinWords(List<Word> words)
            {
                StringBuilder sb = new StringBuilder();
                foreach (Word word in words)
                {
                    string text = word.Text;
                    if (text == "\n" || text == "\n\n" || text == "\r\n")
                    {
                        sb.Append(text);
                        continue;
                    }
                    if (!word.Join && sb.Length > 0 && !char.IsWhiteSpace(sb[sb.Length - 1])) sb.Append(' ');
                    sb.Append(text);
                }
                return sb.ToString();
            }
        }

        private class Run
        {
            public LocaleSpec Locale;
            public DictationMode Mode;
            public long AutoStopPauseMs;
            public volatile bool StopRequested;
            public volatile bool Cancelled;
            public WaveInCapture Capture;
        }

        private const int CaptureSampleRate = 16000;
        private const double SpeechRmsThreshold = 0.012;

        private readonly BlockingCollection<Run> pending = new BlockingCollection<Run>();
        private readonly Accumulator accumulator = new Accumulator();
        private readonly object stateLock = new object();
        private volatile Run currentRun;
        private NativeApi api;
        private ModelCatalog catalog;
        private ModelStorage storage;
        private IntPtr modelHandle = IntPtr.Zero;
        private string loadedPackId;
        private bool workerStarted;

        public event EventHandler<DictationEventArgs> StateChanged;
        public event EventHandler<DictationEventArgs> PartialTextChanged;
        public event EventHandler<DictationEventArgs> FinalText;
        public event EventHandler<DictationEventArgs> Cancelled;

        private DictationManager() { }

        public bool IsActive
        {
            get { Run r = currentRun; return r != null && !r.Cancelled; }
        }

        public DictationMode ActiveMode
        {
            get
            {
                Run r = currentRun;
                return r != null ? r.Mode : DictationMode.External;
            }
        }

        public void Configure(NativeApi native, ModelCatalog modelCatalog, ModelStorage modelStorage)
        {
            api = native;
            catalog = modelCatalog;
            storage = modelStorage;
        }

        private void ensureWorker()
        {
            if (workerStarted) return;
            lock (stateLock)
            {
                if (workerStarted) return;
                workerStarted = true;
                Thread thread = new Thread(workerLoop);
                thread.IsBackground = true;
                thread.Name = "sayfill-dictation";
                thread.Start();
            }
        }

        public void Start(LocaleSpec locale, DictationMode mode, long autoStopPauseMs)
        {
            if (locale == null) throw new InvalidOperationException("Choose a language first.");
            ensureWorker();
            lock (stateLock)
            {
                Run old = currentRun;
                if (old != null)
                {
                    old.Cancelled = true;
                    old.StopRequested = true;
                }
                Run run = new Run();
                run.Locale = locale;
                run.Mode = mode;
                run.AutoStopPauseMs = Math.Max(0, autoStopPauseMs);
                currentRun = run;
                pending.Add(run);
            }
            postState(locale, mode, DictationState.Loading, "Preparing offline model…");
        }

        public void Stop()
        {
            Run r = currentRun;
            if (r != null) r.StopRequested = true;
        }

        public void Cancel()
        {
            Run r = currentRun;
            if (r != null)
            {
                r.Cancelled = true;
                r.StopRequested = true;
            }
        }

        private void workerLoop()
        {
            foreach (Run run in pending.GetConsumingEnumerable())
            {
                process(run);
            }
        }

        private void process(Run run)
        {
            IntPtr session = IntPtr.Zero;
            WaveInCapture capture = null;
            try
            {
                if (run.Cancelled || run.StopRequested)
                {
                    postCancelled(run);
                    return;
                }
                if (api == null || catalog == null || storage == null)
                    throw new InvalidOperationException("Dictation engine is not configured.");
                PackSpec pack = catalog.PackFor(run.Locale);
                if (!storage.IsPackReady(pack))
                    throw new InvalidOperationException("Download the " + run.Locale.EnglishName + " language pack in the Languages tab first.");

                ensureModel(run, pack);
                if (run.Cancelled || run.StopRequested)
                {
                    postCancelled(run);
                    return;
                }
                postState(run.Locale, run.Mode, DictationState.Loading, "Starting offline engine…");
                session = api.CreateSession(modelHandle, run.Locale.ModelLang);
                if (session == IntPtr.Zero)
                    throw new InvalidOperationException(api.LastError().Length > 0 ? api.LastError() : "Could not start recognition for " + run.Locale.EnglishName + ".");

                accumulator.Reset();
                capture = new WaveInCapture();
                run.Capture = capture;
                capture.Start();
                postState(run.Locale, run.Mode, DictationState.Listening, null);
                string lastPreview = "";
                float[] samples;
                bool sawSpeech = false;
                long silenceMs = 0;
                while (!run.StopRequested && !run.Cancelled)
                {
                    if (capture.TryTake(out samples, 50))
                    {
                        double sumSquares = 0;
                        for (int i = 0; i < samples.Length; i++) sumSquares += samples[i] * samples[i];
                        string json = api.Push(session, samples, samples.Length);
                        accumulator.Apply(json);
                        string preview = accumulator.Text();
                        if (preview != lastPreview)
                        {
                            lastPreview = preview;
                            postPartial(run, preview);
                        }
                        if (run.AutoStopPauseMs > 0 && samples.Length > 0)
                        {
                            double rms = Math.Sqrt(sumSquares / samples.Length);
                            long chunkMs = samples.Length * 1000L / CaptureSampleRate;
                            if (rms >= SpeechRmsThreshold)
                            {
                                sawSpeech = true;
                                silenceMs = 0;
                            }
                            else
                            {
                                silenceMs += chunkMs;
                                long limit = sawSpeech ? run.AutoStopPauseMs : Math.Max(run.AutoStopPauseMs * 2L, 6000L);
                                if (silenceMs >= limit) run.StopRequested = true;
                            }
                        }
                    }
                    if (capture.IsCompleted) break;
                }
                capture.Stop();
                while (capture.TryTakeNow(out samples))
                {
                    string json = api.Push(session, samples, samples.Length);
                    accumulator.Apply(json);
                }
                run.Capture = null;
                if (run.Cancelled)
                {
                    postCancelled(run);
                    return;
                }
                postState(run.Locale, run.Mode, DictationState.Processing, "Finishing…");
                string finalJson = api.Finish(session);
                accumulator.Apply(finalJson);
                string finalText = accumulator.Text();
                postState(run.Locale, run.Mode, DictationState.Idle, null);
                postFinal(run, finalText);
            }
            catch (Exception e)
            {
                if (!run.Cancelled)
                    postState(run.Locale, run.Mode, DictationState.Error, e.Message);
                else
                    postCancelled(run);
            }
            finally
            {
                run.Capture = null;
                if (capture != null)
                {
                    try { capture.Stop(); } catch { }
                    try { capture.Dispose(); } catch { }
                }
                if (session != IntPtr.Zero && api != null)
                {
                    try { api.FreeSession(session); } catch { }
                }
                lock (stateLock)
                {
                    if (currentRun == run) currentRun = null;
                }
            }
        }

        private void ensureModel(Run run, PackSpec pack)
        {
            if (modelHandle != IntPtr.Zero && loadedPackId == pack.Id) return;
            if (modelHandle != IntPtr.Zero)
            {
                try { api.FreeModel(modelHandle); } catch { }
                modelHandle = IntPtr.Zero;
                loadedPackId = null;
            }
            postState(run.Locale, run.Mode, DictationState.Loading, "Loading " + pack.Id + " offline model…");
            string asr = storage.PackPath(pack);
            string vad = storage.VadPath();
            string para = File.Exists(storage.ParaPath()) ? storage.ParaPath() : "";
            IntPtr handle = api.LoadModel(asr, vad, para, api.DefaultThreads());
            if (handle == IntPtr.Zero)
                throw new InvalidOperationException(api.LastError().Length > 0 ? api.LastError() : "Could not load the " + pack.Id + " language pack.");
            modelHandle = handle;
            loadedPackId = pack.Id;
        }

        public void Shutdown()
        {
            Cancel();
            lock (stateLock)
            {
                if (modelHandle != IntPtr.Zero && api != null)
                {
                    try { api.FreeModel(modelHandle); } catch { }
                    modelHandle = IntPtr.Zero;
                    loadedPackId = null;
                }
            }
        }

        private void postState(LocaleSpec locale, DictationMode mode, DictationState state, string message)
        {
            EventHandler<DictationEventArgs> handler = StateChanged;
            if (handler == null) return;
            DictationEventArgs args = new DictationEventArgs();
            args.State = state;
            args.Mode = mode;
            args.Message = message;
            args.Text = locale != null ? locale.EnglishName : "";
            try { handler(this, args); } catch { }
        }

        private void postPartial(Run run, string text)
        {
            if (currentRun != run) return;
            EventHandler<DictationEventArgs> handler = PartialTextChanged;
            if (handler == null) return;
            DictationEventArgs args = new DictationEventArgs();
            args.Mode = run.Mode;
            args.Text = text;
            args.State = DictationState.Listening;
            try { handler(this, args); } catch { }
        }

        private void postFinal(Run run, string text)
        {
            if (currentRun != run) return;
            EventHandler<DictationEventArgs> handler = FinalText;
            if (handler == null) return;
            DictationEventArgs args = new DictationEventArgs();
            args.Mode = run.Mode;
            args.Text = text;
            try { handler(this, args); } catch { }
        }

        private void postCancelled(Run run)
        {
            if (currentRun != run) return;
            EventHandler<DictationEventArgs> handler = Cancelled;
            if (handler == null) return;
            DictationEventArgs args = new DictationEventArgs();
            args.Mode = run.Mode;
            try { handler(this, args); } catch { }
        }
    }
}
