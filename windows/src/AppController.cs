using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Forms;

namespace Sayfill
{
    public class AppController
    {
        public const int HotkeyId = 0x51A1;
        public const int WmHotkey = 0x0312;
        public const int WmShowApp = 0x8001;

        [DllImport("user32.dll")]
        private static extern bool RegisterHotKey(IntPtr hWnd, int id, uint fsModifiers, uint vk);
        [DllImport("user32.dll")]
        private static extern bool UnregisterHotKey(IntPtr hWnd, int id);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern IntPtr FindWindow(string lpClassName, string lpWindowName);
        [DllImport("user32.dll")]
        private static extern bool PostMessage(IntPtr hWnd, int msg, IntPtr wParam, IntPtr lParam);

        public ModelCatalog Catalog;
        public ModelStorage Storage;
        public Preferences Prefs;
        public NativeApi Native;
        public MainForm Main;
        public FloatingWidget Floating;
        public CaptionForm Caption;
        public NotifyIcon Tray;
        public bool Exiting;
        public bool HotkeyRegistered;
        public string HotkeyLabel = "Ctrl+Alt+Space";
        public string LastTranscript = "";
        public readonly string EngineStatus = "";

        private ContextMenuStrip trayMenu;
        private SynchronizationContext ui;
        private IntPtr externalTarget = IntPtr.Zero;
        private int engineVersion;
        private bool floatingHideNoticeShown;

        public int EngineVersion { get { return engineVersion; } }

        public LocaleSpec CurrentLocale
        {
            get
            {
                LocaleSpec l = Catalog.Locale(Prefs.LocaleId);
                if (l != null) return l;
                l = Catalog.Locale("en");
                if (l != null) return l;
                return Catalog.Locales.Count > 0 ? Catalog.Locales[0] : null;
            }
        }

        public void Initialize()
        {
            ui = SynchronizationContext.Current;
            AppPaths.EnsureDataDirs();
            Catalog = ModelCatalog.LoadEmbedded();
            Storage = new ModelStorage(AppPaths.DataDir);
            Prefs = PrefsStore.Load();
            AppPaths.EnsureNativeDll();
            Native = NativeApi.Load(AppPaths.NativeDllPath);
            engineVersion = Native.Version();
            DictationManager.Instance.Configure(Native, Catalog, Storage);
            DictationManager.Instance.StateChanged += onDictationState;
            DictationManager.Instance.PartialTextChanged += onDictationPartial;
            DictationManager.Instance.FinalText += onDictationFinal;
            DictationManager.Instance.Cancelled += onDictationCancelled;

            Main = new MainForm(this);
            IntPtr unused = Main.Handle; // create the window handle for hotkey/messages
            Floating = new FloatingWidget(this);
            Floating.ApplySavedPosition(Prefs);
            Caption = new CaptionForm();

            registerHotkeys();
            setupTray();
            if (Prefs.ShowFloating)
            {
                Floating.Show();
                Floating.SetState(DictationState.Idle);
            }
            Main.RefreshAll();
        }

        public static readonly string[] HotkeyOptions = { "Ctrl+Alt+Space", "Ctrl+Alt+D", "Ctrl+Shift+Space", "Ctrl+Alt+R" };

        private static bool parseHotkey(string preset, out uint modifiers, out uint vk)
        {
            modifiers = 0;
            vk = 0;
            switch (preset)
            {
                case "Ctrl+Alt+Space": modifiers = 0x0002 | 0x0001; vk = 0x20; return true;
                case "Ctrl+Alt+D": modifiers = 0x0002 | 0x0001; vk = 0x44; return true;
                case "Ctrl+Shift+Space": modifiers = 0x0002 | 0x0004; vk = 0x20; return true;
                case "Ctrl+Alt+R": modifiers = 0x0002 | 0x0001; vk = 0x52; return true;
                default: return false;
            }
        }

        private void registerHotkeys()
        {
            if (HotkeyRegistered && Main != null && Main.IsHandleCreated)
            {
                try { UnregisterHotKey(Main.Handle, HotkeyId); } catch { }
                HotkeyRegistered = false;
            }
            string preset = Prefs.HotkeyPreset;
            uint modifiers;
            uint vk;
            if (string.IsNullOrEmpty(preset) || !parseHotkey(preset, out modifiers, out vk))
            {
                preset = HotkeyOptions[0];
                Prefs.HotkeyPreset = preset;
                parseHotkey(preset, out modifiers, out vk);
            }
            bool ok = RegisterHotKey(Main.Handle, HotkeyId, modifiers | 0x4000, vk);
            HotkeyRegistered = ok;
            HotkeyLabel = ok ? preset : preset + " (in use by another app)";
        }

        public bool SetHotkeyPreset(string preset)
        {
            uint modifiers;
            uint vk;
            if (!parseHotkey(preset, out modifiers, out vk)) return false;
            Prefs.HotkeyPreset = preset;
            PrefsStore.Save(Prefs);
            registerHotkeys();
            if (Main != null) Main.RefreshAll();
            return HotkeyRegistered;
        }

        private void setupTray()
        {
            Tray = new NotifyIcon();
            Tray.Icon = IconFactory.CreateIcon(32);
            Tray.Text = "Sayfill Keyboard — local voice typing";
            Tray.Visible = true;
            trayMenu = BuildContextMenu();
            trayMenu.Opening += delegate { syncMenuChecks(trayMenu); };
            Tray.ContextMenuStrip = trayMenu;
            Tray.DoubleClick += delegate { ShowMain(-1); };
        }

        public ContextMenuStrip BuildContextMenu()
        {
            ContextMenuStrip menu = new ContextMenuStrip();
            menu.Font = Ui.Font(9.5f, false);

            ToolStripMenuItem open = new ToolStripMenuItem("Open Sayfill");
            open.Font = Ui.Font(9.5f, true);
            open.Click += delegate { ShowMain(-1); };
            menu.Items.Add(open);

            ToolStripMenuItem dictate = new ToolStripMenuItem("Start dictation");
            dictate.Click += delegate { ToggleDictation(); };
            menu.Items.Add(dictate);

            menu.Items.Add(new ToolStripSeparator());

            ToolStripMenuItem floating = new ToolStripMenuItem("Show floating microphone");
            floating.Click += delegate
            {
                SetFloatingVisible(!FloatingVisible);
            };
            menu.Items.Add(floating);

            menu.Items.Add(new ToolStripSeparator());
            ToolStripMenuItem exit = new ToolStripMenuItem("Exit Sayfill");
            exit.Click += delegate { ExitApp(); };
            menu.Items.Add(exit);

            menu.Opening += delegate
            {
                dictate.Text = DictationManager.Instance.IsActive ? "Stop dictation" : "Start dictation";
                floating.Checked = FloatingVisible;
            };
            return menu;
        }

        private void syncMenuChecks(ContextMenuStrip menu)
        {
            // The tray menu's own Opening event is registered after build; refresh explicitly here.
            foreach (ToolStripItem item in menu.Items)
            {
                ToolStripMenuItem mi = item as ToolStripMenuItem;
                if (mi == null) continue;
                if (mi.Text.StartsWith("Start dictation") || mi.Text.StartsWith("Stop dictation"))
                    mi.Text = DictationManager.Instance.IsActive ? "Stop dictation" : "Start dictation";
                else if (mi.Text == "Show floating microphone") mi.Checked = FloatingVisible;
            }
        }

        public void SetFloatingVisible(bool visible)
        {
            Prefs.ShowFloating = visible;
            PrefsStore.Save(Prefs);
            if (visible)
            {
                if (!Floating.Visible) Floating.Show();
                Floating.SetState(DictationState.Idle);
                if (DictationManager.Instance.IsActive && DictationManager.Instance.ActiveMode == DictationMode.External)
                    Floating.SetState(DictationState.Listening);
                BringFloatingToFront();
            }
            else
            {
                Floating.Hide();
                Caption.HideNow();
            }
            if (Main != null) Main.RefreshAll();
            if (trayMenu != null) syncMenuChecks(trayMenu);
        }

        public bool FloatingVisible
        {
            get { return Floating != null && Floating.Visible; }
        }

        public void HideFloatingForSession()
        {
            // The × button only hides the bar for this session; it comes back on next launch
            // unless the user turns it off in General or the tray menu (which persists).
            Caption.HideNow();
            if (Floating != null) Floating.Hide();
            if (Main != null) Main.RefreshAll();
            if (trayMenu != null) syncMenuChecks(trayMenu);
            if (!floatingHideNoticeShown && Tray != null)
            {
                floatingHideNoticeShown = true;
                Tray.ShowBalloonTip(4500, "Floating mic hidden", "Right-click the Sayfill tray icon → Show floating microphone, or tick \"Show floating microphone bar\" in General. It returns automatically next launch.", ToolTipIcon.Info);
            }
        }

        private void BringFloatingToFront()
        {
            try
            {
                if (Floating != null && Floating.Visible)
                {
                    Floating.TopMost = true;
                    Floating.BringToFront();
                }
            }
            catch { }
        }

        public void OnFloatingClicked()
        {
            ToggleDictation();
        }

        public void ToggleDictation()
        {
            if (Exiting) return;
            if (DictationManager.Instance.IsActive)
            {
                DictationManager.Instance.Stop();
                return;
            }
            LocaleSpec locale = CurrentLocale;
            if (locale == null) return;
            PackSpec pack = Catalog.PackFor(locale);
            if (!Storage.IsPackReady(pack))
            {
                string msg = "Download the " + locale.EnglishName + " language pack first.";
                showCaption(msg, 3500);
                if (Tray != null) Tray.ShowBalloonTip(3500, "Sayfill", msg, ToolTipIcon.Info);
                ShowMain(2);
                return;
            }
            externalTarget = TextInjector.GetForegroundWindow();
            StartDictation(locale, DictationMode.External);
        }

        public void StartDictation(LocaleSpec locale, DictationMode mode)
        {
            if (locale == null) return;
            if (mode == DictationMode.TestPad) externalTarget = IntPtr.Zero;
            if (mode == DictationMode.External && externalTarget == IntPtr.Zero)
                externalTarget = TextInjector.GetForegroundWindow();
            try
            {
                long autoStopMs = 0;
                if (Prefs.AutoStopEnabled)
                {
                    int seconds = Math.Max(2, Math.Min(5, Prefs.AutoStopSeconds));
                    autoStopMs = seconds * 1000L;
                }
                DictationManager.Instance.Start(locale, mode, autoStopMs);
            }
            catch (Exception e)
            {
                showError(e.Message);
            }
        }

        public void StopDictation()
        {
            DictationManager.Instance.Stop();
        }

        public void ToggleFromHotkey()
        {
            ToggleDictation();
        }

        public void OnHotkeyMessage()
        {
            ToggleDictation();
        }

        private void onDictationState(object sender, DictationEventArgs e)
        {
            Post(delegate
            {
                if (Exiting) return;
                Floating.SetState(e.State);
                if (Main != null) Main.SetDictationState(e.State, e.Message, e.Mode, e.Text);
                if (e.Mode == DictationMode.External)
                {
                    if (e.State == DictationState.Loading)
                    {
                        showCaption(e.Message ?? "Preparing offline model…", 0);
                    }
                    else if (e.State == DictationState.Listening)
                    {
                        string listening = Prefs.AutoStopEnabled
                            ? "Listening… speak now (auto-stops after " + Prefs.AutoStopSeconds + "s pause)"
                            : "Listening… speak now";
                        showCaption(listening, 0);
                    }
                    else if (e.State == DictationState.Processing)
                    {
                        showCaption("Finishing…", 0);
                    }
                    else if (e.State == DictationState.Error)
                    {
                        showCaption(e.Message ?? "Dictation failed.", 5000);
                        if (Tray != null) Tray.ShowBalloonTip(4000, "Sayfill", e.Message ?? "Dictation failed.", ToolTipIcon.Warning);
                        if (Prefs.ShowFloating && DictationManager.Instance.IsActive) Caption.PositionNear(Floating.Bounds);
                    }
                }
            });
        }

        private void onDictationPartial(object sender, DictationEventArgs e)
        {
            Post(delegate
            {
                if (Exiting) return;
                if (e.Mode == DictationMode.External)
                {
                    showCaptionPartial(e.Text);
                }
                if (Main != null) Main.SetDictatePartial(e.Mode, e.Text);
            });
        }

        private void onDictationFinal(object sender, DictationEventArgs e)
        {
            Post(delegate
            {
                if (Exiting) return;
                string text = e.Text == null ? "" : e.Text.Trim();
                if (e.Mode == DictationMode.TestPad)
                {
                    if (Main != null) Main.SetDictateFinal(text);
                    if (text.Length > 0) LastTranscript = text;
                    return;
                }
                if (text.Length == 0)
                {
                    showCaption("No speech detected. Try again.", 3000);
                    return;
                }
                LastTranscript = text;
                bool sameFocus = externalTarget == IntPtr.Zero || TextInjector.GetForegroundWindow() == externalTarget;
                if (sameFocus && TextInjector.InsertUnicode(text))
                {
                    showCaption("Inserted: " + clip(text, 105), 2600);
                    if (Prefs.AutoSaveNotes)
                    {
                        NotesStore.Add(text, "Dictation");
                        if (Main != null) Main.RefreshNotes();
                    }
                }
                else
                {
                    try { Clipboard.SetText(text); } catch { }
                    if (sameFocus) showCaption("Couldn't type into this app. Transcript copied to clipboard.", 4500);
                    else showCaption("Focus changed — transcript copied to clipboard.", 4500);
                    if (Prefs.AutoSaveNotes)
                    {
                        NotesStore.Add(text, "Dictation");
                        if (Main != null) Main.RefreshNotes();
                    }
                }
                if (Main != null) Main.NotifyLastTranscript(text);
            });
        }

        private void onDictationCancelled(object sender, DictationEventArgs e)
        {
            Post(delegate
            {
                if (Exiting) return;
                Floating.SetState(DictationState.Idle);
                Caption.HideNow();
                if (Main != null) Main.SetDictationState(DictationState.Idle, "Stopped.", e.Mode, "");
            });
        }

        private void showCaption(string text, int autoHideMs)
        {
            if (!Prefs.ShowFloating) return;
            Caption.PositionNear(Floating.Bounds);
            Caption.ShowMessage(text, autoHideMs);
        }

        private void showCaptionPartial(string text)
        {
            if (!Prefs.ShowFloating) return;
            Caption.PositionNear(Floating.Bounds);
            Caption.ShowPartial(text);
        }

        private void showError(string message)
        {
            showCaption(message, 4500);
            if (Tray != null) Tray.ShowBalloonTip(4000, "Sayfill", message, ToolTipIcon.Warning);
        }

        private static string clip(string text, int max)
        {
            if (text == null) return "";
            if (text.Length <= max) return text;
            return text.Substring(0, max - 1) + "…";
        }

        public void ShowMain(int tabIndex)
        {
            if (Main == null) return;
            if (tabIndex >= 0) Main.SelectTab(tabIndex);
            if (!Main.Visible) Main.Show();
            if (Main.WindowState == FormWindowState.Minimized) Main.WindowState = FormWindowState.Normal;
            Main.BringToFront();
            Main.Activate();
            Main.RefreshAll();
        }

        public void SaveWidgetPosition()
        {
            Floating.SavePosition(Prefs);
            PrefsStore.Save(Prefs);
        }

        public void SelectLocale(string id)
        {
            LocaleSpec l = Catalog.Locale(id);
            if (l == null) return;
            Prefs.LocaleId = l.Id;
            PrefsStore.Save(Prefs);
            if (Main != null) Main.RefreshAll();
        }

        public void SetAutoSaveNotes(bool enabled)
        {
            Prefs.AutoSaveNotes = enabled;
            PrefsStore.Save(Prefs);
        }

        public void ExitApp()
        {
            if (Exiting) return;
            Exiting = true;
            try { PrefsStore.Save(Prefs); } catch { }
            try { if (HotkeyRegistered) UnregisterHotKey(Main.Handle, HotkeyId); } catch { }
            try { DictationManager.Instance.Shutdown(); } catch { }
            try { if (Tray != null) { Tray.Visible = false; Tray.Dispose(); } } catch { }
            try { Caption.HideNow(); Caption.Dispose(); } catch { }
            try { Floating.Hide(); Floating.Dispose(); } catch { }
            try { if (Native != null) Native.Dispose(); } catch { }
            if (Main != null) Main.ExitRequested = true;
            try { if (Main != null) Main.Close(); } catch { }
            Application.ExitThread();
        }

        public void Post(Action action)
        {
            if (action == null) return;
            try
            {
                // Dictation callbacks arrive on the worker thread. Always marshal through the
                // window handle so UI updates (live captions, test pad, final insert) actually run
                // on the UI thread. SynchronizationContext.Current is often null before
                // Application.Run starts, so the old context-only fallback silently dropped them.
                if (Main != null && Main.IsHandleCreated)
                {
                    if (Main.InvokeRequired) Main.BeginInvoke(action);
                    else action();
                    return;
                }
                SynchronizationContext ctx = ui;
                if (ctx != null) ctx.Post(delegate { action(); }, null);
                else action();
            }
            catch { }
        }

        public static IntPtr FindMainWindow()
        {
            return FindWindow(null, Ui.AppName);
        }

        public static void SignalExistingInstance(IntPtr hwnd)
        {
            if (hwnd != IntPtr.Zero) PostMessage(hwnd, WmShowApp, IntPtr.Zero, IntPtr.Zero);
        }
    }
}
