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
    public class MainForm : Form
    {
        private const int CardWidth = 510;
        private const int InnerWidth = 474;
        private const int ControlWidth = 466;

        private class LocaleItem
        {
            public LocaleSpec Locale;
            public bool Ready;
            public override string ToString()
            {
                string name = Locale.Name;
                if (!string.Equals(Locale.Name, Locale.EnglishName, StringComparison.OrdinalIgnoreCase))
                    name = Locale.Name + " — " + Locale.EnglishName;
                return name + (Ready ? "" : " (needs download)");
            }
        }

        private readonly AppController controller;
        private readonly Panel contentHost;
        private readonly FlowLayoutPanel[] tabRoots = new FlowLayoutPanel[4];
        private readonly Button[] navButtons = new Button[4];
        private int currentTab;
        private bool syncing;
        private bool refreshing;

        // General
        private Label genMicLabel;
        private Label genEngineLabel;
        private Label genLanguageLabel;
        private Label genHotkeyLabel;
        private Label genFloatingNote;
        private CheckBox chkFloating;
        private CheckBox chkAutoStop;
        private ComboBox autoStopSecondsCombo;
        private ComboBox hotkeyCombo;
        private Label behaviourStatus;

        // Dictate
        private ComboBox dictateLangCombo;
        private TextBox dictateText;
        private Label dictateStatus;
        private Button dictateStartButton;
        private Button dictateCopyButton;
        private Button dictateSaveButton;
        private Button dictateClearButton;
        private Label dictateLastLabel;
        private bool comboUpdating;
        private bool textUpdating;

        // Languages
        private TextBox langSearch;
        private ListView langList;
        private Label langInfo;
        private Label langProgressLabel;
        private Label langStorageLabel;
        private ProgressBar langProgress;
        private Button btnLangDownload;
        private Button btnLangUse;
        private Button btnLangRemove;
        private bool downloading;
        private string downloadingPackId = "";
        private int downloadPercent;
        private bool langListUpdating;

        // Notes
        private CheckBox chkAutoSave;
        private Label notesSummary;
        private Label notesStatus;
        private Button btnSaveLast;
        private Button btnCopyAll;
        private Button btnClearAll;
        private readonly List<Control> noteCards = new List<Control>();
        private Panel notesEmpty;

        public bool ExitRequested;

        [DllImport("winmm.dll")]
        private static extern uint waveInGetNumDevs();

        public MainForm(AppController controller)
        {
            this.controller = controller;
            AutoScaleMode = AutoScaleMode.None;
            Text = Ui.AppName;
            Icon = IconFactory.CreateIcon(32);
            Font = Ui.Font(9.5f, false);
            BackColor = Palette.Bg;
            ForeColor = Palette.Ink;
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            MinimizeBox = true;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(560, 760);
            KeyPreview = true;

            contentHost = new Panel();
            contentHost.Dock = DockStyle.Fill;
            contentHost.BackColor = Palette.Bg;

            Panel header = buildHeader();
            Panel nav = buildNav();

            Controls.Add(contentHost);
            Controls.Add(nav);
            Controls.Add(header);

            string[] names = { "General", "Dictate", "Languages", "Notes" };
            for (int i = 0; i < 4; i++)
            {
                FlowLayoutPanel root = new FlowLayoutPanel();
                root.Dock = DockStyle.Fill;
                root.FlowDirection = FlowDirection.TopDown;
                root.WrapContents = false;
                root.AutoScroll = true;
                root.BackColor = Palette.Bg;
                root.Padding = new Padding(16, 14, 16, 16);
                root.Visible = false;
                tabRoots[i] = root;
                root.Resize += delegate { centerRoot(root); };
                contentHost.Controls.Add(root);
            }
            buildGeneralTab();
            buildDictateTab();
            buildLanguagesTab();
            buildNotesTab();
            centerTabCards();
            selectTabInternal(0);

            FormClosing += onFormClosing;
            FormClosed += delegate { };
        }

        private void centerRoot(FlowLayoutPanel root)
        {
            if (root == null || root.ClientSize.Width <= 0) return;
            int full = contentHost != null && contentHost.ClientSize.Width > 0 ? contentHost.ClientSize.Width : root.ClientSize.Width;
            int usable = root.ClientSize.Width;
            // Center the card in the visible window, taking the vertical scrollbar into account on
            // the right so the leftover space looks balanced instead of leaving a wide right strip.
            int left = Math.Max(8, (full - CardWidth) / 2);
            int right = usable - left - CardWidth;
            if (right < 0)
            {
                left = Math.Max(8, usable - CardWidth - 8);
                right = Math.Max(0, usable - left - CardWidth);
            }
            Padding p = root.Padding;
            if (p.Left != left || p.Right != right)
                root.Padding = new Padding(left, p.Top, right, p.Bottom);
        }

        private void centerTabCards()
        {
            foreach (FlowLayoutPanel root in tabRoots)
                if (root != null) centerRoot(root);
        }

        protected override void OnShown(EventArgs e)
        {
            base.OnShown(e);
            centerTabCards();
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            centerTabCards();
        }

        private Panel buildHeader()
        {
            Panel header = new Panel();
            header.Dock = DockStyle.Top;
            header.Height = 88;
            header.BackColor = Palette.Brand;
            Label title = Ui.Label("Sayfill Keyboard", 19f, true, Color.White);
            title.Location = new Point(22, 17);
            header.Controls.Add(title);
            Label sub = Ui.Label("Local voice typing for Windows · 75+ languages · 100% on-device", 9.2f, false, Color.FromArgb(210, 238, 229));
            sub.Location = new Point(24, 52);
            header.Controls.Add(sub);
            return header;
        }

        private Panel buildNav()
        {
            Panel nav = new Panel();
            nav.Dock = DockStyle.Bottom;
            nav.Height = 64;
            nav.BackColor = Color.White;
            nav.Paint += delegate(object s, PaintEventArgs e)
            {
                using (Pen p = new Pen(Palette.Line)) e.Graphics.DrawLine(p, 0, 0, nav.Width, 0);
            };
            TableLayoutPanel grid = new TableLayoutPanel();
            grid.Dock = DockStyle.Fill;
            grid.ColumnCount = 4;
            grid.RowCount = 1;
            grid.Padding = new Padding(8, 4, 8, 4);
            for (int i = 0; i < 4; i++) grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 25f));
            string[] labels = { "General", "Dictate", "Languages", "Notes" };
            for (int i = 0; i < 4; i++)
            {
                int index = i;
                Button b = new Button();
                b.Text = labels[i];
                b.Dock = DockStyle.Fill;
                b.Margin = new Padding(4, 3, 4, 3);
                b.FlatStyle = FlatStyle.Flat;
                b.FlatAppearance.BorderSize = 0;
                b.Font = Ui.Font(9.5f, true);
                b.Cursor = Cursors.Hand;
                b.UseVisualStyleBackColor = false;
                b.Click += delegate { SelectTab(index); };
                navButtons[i] = b;
                grid.Controls.Add(b, i, 0);
            }
            nav.Controls.Add(grid);
            return nav;
        }

        private FlowLayoutPanel createCard(FlowLayoutPanel root, string title, string subtitle)
        {
            CardPanel card = new CardPanel();
            card.Width = CardWidth;
            card.MinimumSize = new Size(CardWidth, 0);
            card.AutoSize = true;
            card.AutoSizeMode = AutoSizeMode.GrowAndShrink;
            card.Margin = new Padding(0, 0, 0, 12);
            FlowLayoutPanel inner = new FlowLayoutPanel();
            inner.FlowDirection = FlowDirection.TopDown;
            inner.WrapContents = false;
            inner.AutoSize = true;
            inner.AutoSizeMode = AutoSizeMode.GrowAndShrink;
            inner.Width = InnerWidth;
            inner.MinimumSize = new Size(InnerWidth, 0);
            inner.BackColor = Color.White;
            inner.Margin = new Padding(0);
            card.Controls.Add(inner);
            if (title != null)
            {
                Label t = Ui.Label(title, 12.5f, true, Palette.Ink);
                t.Margin = new Padding(0, 0, 0, subtitle == null ? 8 : 4);
                inner.Controls.Add(t);
            }
            if (subtitle != null)
            {
                Label s = Ui.WrapLabel(subtitle, 9.2f, false, Palette.Muted, ControlWidth);
                s.Margin = new Padding(0, 0, 0, 10);
                inner.Controls.Add(s);
            }
            root.Controls.Add(card);
            return inner;
        }

        private Label addBody(FlowLayoutPanel parent, string text, float size, bool bold, Color color, int bottomMargin)
        {
            Label l = Ui.WrapLabel(text, size, bold, color, ControlWidth);
            l.Margin = new Padding(0, 0, 0, bottomMargin);
            parent.Controls.Add(l);
            return l;
        }

        private FlowLayoutPanel addRow(FlowLayoutPanel parent, int bottomMargin)
        {
            FlowLayoutPanel row = new FlowLayoutPanel();
            row.FlowDirection = FlowDirection.LeftToRight;
            row.WrapContents = true;
            row.AutoSize = true;
            row.AutoSizeMode = AutoSizeMode.GrowAndShrink;
            row.Width = ControlWidth;
            row.Margin = new Padding(0, 0, 0, bottomMargin);
            row.BackColor = Color.White;
            parent.Controls.Add(row);
            return row;
        }

        private Button addRowButton(FlowLayoutPanel row, string text, bool primary, int width, int height)
        {
            Button b = Ui.Button(text, primary, height);
            b.Width = width;
            b.Margin = new Padding(0, 0, 8, 6);
            row.Controls.Add(b);
            return b;
        }

        private void buildGeneralTab()
        {
            FlowLayoutPanel root = tabRoots[0];

            FlowLayoutPanel ready = createCard(root, "Ready to dictate", "Sayfill runs TinyASR entirely on this PC. Your voice and text never leave the device.");
            genMicLabel = addBody(ready, "Microphone: checking…", 9.5f, false, Palette.Ink, 6);
            genEngineLabel = addBody(ready, "Offline engine: TinyASR", 9.5f, false, Palette.Ink, 6);
            genLanguageLabel = addBody(ready, "Language: English", 9.5f, false, Palette.Ink, 6);
            genHotkeyLabel = addBody(ready, "Shortcut: Ctrl+Alt+Space", 9.5f, false, Palette.Ink, 10);
            FlowLayoutPanel readyRow = addRow(ready, 0);
            Button openDictate = addRowButton(readyRow, "Test in Dictate", true, 220, 36);
            openDictate.Click += delegate { SelectTab(1); };
            Button openLanguages = addRowButton(readyRow, "Manage languages", false, 220, 36);
            openLanguages.Click += delegate { SelectTab(2); };

            FlowLayoutPanel floating = createCard(root, "Floating microphone", "A compact microphone bar stays on top of every app. Click the center mic, speak, then click again. Sayfill types into whatever field you were using — chat apps, email, browsers, forms or documents. Use the gear for Sayfill, × to hide, or drag to move.");
            chkFloating = Ui.CheckBox("Show floating microphone bar", controller.Prefs.ShowFloating);
            chkFloating.Margin = new Padding(0, 0, 0, 8);
            chkFloating.CheckedChanged += delegate
            {
                if (syncing) return;
                controller.SetFloatingVisible(chkFloating.Checked);
            };
            floating.Controls.Add(chkFloating);
            genFloatingNote = addBody(floating, "Click the floating mic or press " + controller.HotkeyLabel + " anywhere to start and stop dictation. Right-click the microphone for options.", 9.2f, false, Palette.Muted, 0);

            FlowLayoutPanel behaviour = createCard(root, "Dictation behaviour", "Control when recording stops automatically and which shortcut starts or stops it from any app.");
            chkAutoStop = Ui.CheckBox("Auto-stop after a long pause", controller.Prefs.AutoStopEnabled);
            chkAutoStop.Margin = new Padding(0, 0, 0, 6);
            chkAutoStop.CheckedChanged += delegate
            {
                if (syncing) return;
                controller.Prefs.AutoStopEnabled = chkAutoStop.Checked;
                PrefsStore.Save(controller.Prefs);
                if (autoStopSecondsCombo != null) autoStopSecondsCombo.Enabled = chkAutoStop.Checked;
                behaviourStatus.Text = chkAutoStop.Checked
                    ? "Auto-stop on: recording finishes after " + controller.Prefs.AutoStopSeconds + " seconds of silence."
                    : "Auto-stop off: click Stop or use the shortcut to finish.";
                behaviourStatus.ForeColor = Palette.Brand;
            };
            behaviour.Controls.Add(chkAutoStop);
            FlowLayoutPanel autoRow = addRow(behaviour, 6);
            Label autoLabel = Ui.Label("Silence before stopping:", 9.2f, false, Palette.Ink);
            autoLabel.Margin = new Padding(0, 7, 8, 0);
            autoRow.Controls.Add(autoLabel);
            autoStopSecondsCombo = new ComboBox();
            Ui.StyleCombo(autoStopSecondsCombo);
            autoStopSecondsCombo.Width = 130;
            autoStopSecondsCombo.Margin = new Padding(0, 3, 0, 4);
            autoStopSecondsCombo.Items.Add("2 seconds");
            autoStopSecondsCombo.Items.Add("3 seconds");
            autoStopSecondsCombo.Items.Add("5 seconds");
            autoStopSecondsCombo.SelectedIndex = controller.Prefs.AutoStopSeconds <= 2 ? 0 : (controller.Prefs.AutoStopSeconds >= 5 ? 2 : 1);
            autoStopSecondsCombo.Enabled = controller.Prefs.AutoStopEnabled;
            autoStopSecondsCombo.SelectedIndexChanged += delegate
            {
                if (syncing) return;
                int idx = autoStopSecondsCombo.SelectedIndex;
                controller.Prefs.AutoStopSeconds = idx == 0 ? 2 : (idx == 2 ? 5 : 3);
                PrefsStore.Save(controller.Prefs);
                behaviourStatus.Text = "Auto-stop after " + controller.Prefs.AutoStopSeconds + " seconds of silence.";
                behaviourStatus.ForeColor = Palette.Brand;
            };
            autoRow.Controls.Add(autoStopSecondsCombo);

            FlowLayoutPanel hotkeyRow = addRow(behaviour, 4);
            Label hotkeyLabel = Ui.Label("Start/stop shortcut:", 9.2f, false, Palette.Ink);
            hotkeyLabel.Margin = new Padding(0, 7, 8, 0);
            hotkeyRow.Controls.Add(hotkeyLabel);
            hotkeyCombo = new ComboBox();
            Ui.StyleCombo(hotkeyCombo);
            hotkeyCombo.Width = 190;
            hotkeyCombo.Margin = new Padding(0, 3, 0, 4);
            foreach (string option in AppController.HotkeyOptions) hotkeyCombo.Items.Add(option);
            hotkeyCombo.SelectedItem = controller.Prefs.HotkeyPreset;
            if (hotkeyCombo.SelectedIndex < 0) hotkeyCombo.SelectedIndex = 0;
            hotkeyCombo.SelectedIndexChanged += delegate
            {
                if (syncing) return;
                string preset = hotkeyCombo.SelectedItem as string;
                if (string.IsNullOrEmpty(preset)) return;
                bool ok = controller.SetHotkeyPreset(preset);
                behaviourStatus.Text = ok
                    ? "Shortcut set to " + preset + ". It starts and stops recording from any app."
                    : preset + " is already used by another app. Choose a different shortcut.";
                behaviourStatus.ForeColor = ok ? Palette.Brand : Palette.Red;
            };
            hotkeyRow.Controls.Add(hotkeyCombo);
            behaviourStatus = addBody(behaviour, "Auto-stop keeps your transcript and inserts it as usual. The shortcut works while another app is focused; the floating mic and tray menu also start/stop recording.", 9.0f, false, Palette.Muted, 0);

            FlowLayoutPanel quick = createCard(root, "Quick start", null);
            addBody(quick, "1. Open Languages and download a pack once (English is ~32 MB; related languages share one pack).", 9.3f, false, Palette.Ink, 5);
            addBody(quick, "2. Click the floating microphone (or press " + controller.HotkeyLabel + ") and speak.", 9.3f, false, Palette.Ink, 5);
            addBody(quick, "3. Click again to stop. The transcript is typed into the focused input, or copied to the clipboard if you changed windows.", 9.3f, false, Palette.Muted, 0);

            FlowLayoutPanel win = createCard(root, "Windows & privacy", "All data stays on this PC under " + AppPaths.DataDir);
            FlowLayoutPanel winRow = addRow(win, 8);
            Button openFolder = addRowButton(winRow, "Open data folder", false, 190, 36);
            openFolder.Click += delegate
            {
                try { Process.Start("explorer.exe", AppPaths.DataDir); } catch { }
            };
            addBody(win, "Portable, no-install app: Sayfill runs while you use it and stores only settings, text notes (optional) and downloaded language packs on this PC. It does not change your startup items, install services, create shortcuts or run in the background after Exit.", 9.0f, false, Palette.Muted, 6);
            addBody(win, "Audio is processed in memory and discarded when dictation stops. No recordings, no account, no ads, no analytics. Optional notes store text only, stay local and are off by default. Administrator apps cannot receive simulated typing unless Sayfill also runs as administrator.", 9.0f, false, Palette.Muted, 0);

            FlowLayoutPanel about = createCard(root, "About Sayfill Keyboard for Windows", null);
            addBody(about, "Version 1.0.0 · 75+ languages in 37 shared packs · Built-in QWERTY on Android shares the same TinyASR engine.", 9.2f, false, Palette.Ink, 4);
            addBody(about, "Sayfill app code is MIT licensed. TinyASR is Apache-2.0. Offline speed and accuracy depend on your microphone, CPU and language pack. Review important text before sending.", 9.0f, false, Palette.Muted, 0);
        }

        private void buildDictateTab()
        {
            FlowLayoutPanel root = tabRoots[1];

            FlowLayoutPanel card = createCard(root, "Try dictation", "Test Sayfill here first. Nothing is uploaded or stored unless you choose Save note.");
            Label langLabel = Ui.Label("Language", 9.2f, true, Palette.Ink);
            langLabel.Margin = new Padding(0, 0, 0, 4);
            card.Controls.Add(langLabel);
            dictateLangCombo = new ComboBox();
            Ui.StyleCombo(dictateLangCombo);
            dictateLangCombo.Width = ControlWidth;
            dictateLangCombo.Margin = new Padding(0, 0, 0, 10);
            dictateLangCombo.SelectedIndexChanged += delegate
            {
                if (comboUpdating) return;
                LocaleItem item = dictateLangCombo.SelectedItem as LocaleItem;
                if (item != null) controller.SelectLocale(item.Locale.Id);
            };
            card.Controls.Add(dictateLangCombo);

            dictateText = Ui.TextBox(true, "Click Start speaking and your words will appear here…");
            dictateText.Width = ControlWidth;
            dictateText.Height = 150;
            dictateText.Margin = new Padding(0, 0, 0, 8);
            dictateText.TextChanged += delegate { updateDictateButtons(); };
            card.Controls.Add(dictateText);

            dictateStatus = addBody(card, "Ready. Click Start speaking and talk.", 9.2f, true, Palette.Brand, 8);

            dictateStartButton = Ui.Button("Start speaking", true, 44);
            dictateStartButton.Width = ControlWidth;
            dictateStartButton.Margin = new Padding(0, 0, 0, 10);
            dictateStartButton.Click += delegate { onDictateStartClicked(); };
            card.Controls.Add(dictateStartButton);

            FlowLayoutPanel actions = addRow(card, 4);
            dictateCopyButton = addRowButton(actions, "Copy", false, 146, 34);
            dictateSaveButton = addRowButton(actions, "Save note", false, 146, 34);
            dictateClearButton = addRowButton(actions, "Clear", false, 146, 34);
            dictateCopyButton.Click += delegate
            {
                if (dictateText.TextLength == 0) return;
                try { Clipboard.SetText(dictateText.Text); dictateStatus.Text = "Copied to clipboard."; dictateStatus.ForeColor = Palette.Brand; } catch { }
            };
            dictateSaveButton.Click += delegate
            {
                string text = dictateText.Text.Trim();
                if (text.Length == 0) return;
                NotesStore.Add(text, "Test pad");
                controller.LastTranscript = text;
                dictateStatus.Text = "Saved to Notes.";
                dictateStatus.ForeColor = Palette.Brand;
                RefreshNotes();
            };
            dictateClearButton.Click += delegate
            {
                if (DictationManager.Instance.IsActive) return;
                dictateText.Text = "";
                dictateStatus.Text = "Cleared. Ready to dictate.";
                dictateStatus.ForeColor = Palette.Muted;
                updateDictateButtons();
            };
            addBody(card, "Tip: Select all (Ctrl+A) then Backspace clears the field when you are editing.", 8.8f, false, Palette.Muted, 0);

            FlowLayoutPanel last = createCard(root, "Last transcript", null);
            dictateLastLabel = addBody(last, "Nothing dictated yet.", 9.2f, false, Palette.Muted, 0);

            FlowLayoutPanel help = createCard(root, "Use it anywhere", "The floating microphone works in any app with a standard text field: WhatsApp Desktop, Telegram, Slack, Teams, Gmail, Outlook, Notepad, Word, browsers and more.");
            addBody(help, "Click the floating mic, speak, then click it again to finish. You can keep working in the target field while Sayfill listens — clicking the microphone does not take focus away from your app.", 9.2f, false, Palette.Ink, 5);
            addBody(help, "If you switch to a different window before recognition finishes, Sayfill will not type into the wrong place: it copies the transcript to the clipboard instead. Windows does not allow simulated typing into apps running as administrator unless Sayfill is also started as administrator.", 9.0f, false, Palette.Muted, 0);
        }

        private void buildLanguagesTab()
        {
            FlowLayoutPanel root = tabRoots[2];
            FlowLayoutPanel head = createCard(root, "75+ languages, 37 shared packs", "Download a pack once, then dictate offline. Related languages share one pack — for example en-ru-uk covers English, Russian and Ukrainian. Downloaded packs are listed first.");
            langStorageLabel = addBody(head, "Installed: calculating…", 9.2f, true, Palette.Brand, 8);
            langSearch = Ui.TextBox(false, "Search languages or pack ID");
            langSearch.Width = ControlWidth;
            langSearch.Margin = new Padding(0, 0, 0, 0);
            langSearch.TextChanged += delegate { refreshLanguageList(); };
            head.Controls.Add(langSearch);

            FlowLayoutPanel listCard = createCard(root, null, null);
            langList = new ListView();
            langList.View = View.Details;
            langList.FullRowSelect = true;
            langList.HideSelection = false;
            langList.MultiSelect = false;
            langList.GridLines = false;
            langList.Font = Ui.Font(9.2f, false);
            langList.Width = ControlWidth;
            langList.Height = 300;
            langList.Margin = new Padding(0, 0, 0, 10);
            langList.Columns.Add("Language", 210);
            langList.Columns.Add("Pack", 72);
            langList.Columns.Add("Status", 130);
            langList.SelectedIndexChanged += delegate { updateLanguageSelectionUi(); };
            langList.DoubleClick += delegate
            {
                LocaleSpec l = selectedLanguage();
                if (l == null) return;
                PackSpec p = controller.Catalog.PackFor(l);
                if (controller.Storage.IsPackReady(p)) controller.SelectLocale(l.Id);
                else startLanguageDownload(l);
            };
            listCard.Controls.Add(langList);

            FlowLayoutPanel detailCard = createCard(root, null, null);
            langInfo = addBody(detailCard, "Select a language to see details.", 9.2f, false, Palette.Muted, 8);
            langProgress = new ProgressBar();
            langProgress.Width = ControlWidth;
            langProgress.Height = 14;
            langProgress.Margin = new Padding(0, 0, 0, 6);
            langProgress.Visible = false;
            detailCard.Controls.Add(langProgress);
            langProgressLabel = addBody(detailCard, "", 9.2f, true, Palette.Brand, 8);
            FlowLayoutPanel langRow = addRow(detailCard, 0);
            btnLangDownload = addRowButton(langRow, "Download", true, 146, 36);
            btnLangUse = addRowButton(langRow, "Use language", false, 146, 36);
            btnLangRemove = addRowButton(langRow, "Remove pack", false, 146, 36);
            btnLangDownload.Click += delegate
            {
                LocaleSpec l = selectedLanguage();
                if (l != null) startLanguageDownload(l);
            };
            btnLangUse.Click += delegate
            {
                LocaleSpec l = selectedLanguage();
                if (l == null) return;
                PackSpec p = controller.Catalog.PackFor(l);
                if (controller.Storage.IsPackReady(p)) controller.SelectLocale(l.Id);
            };
            btnLangRemove.Click += delegate
            {
                LocaleSpec l = selectedLanguage();
                if (l == null || downloading) return;
                PackSpec p = controller.Catalog.PackFor(l);
                if (!controller.Storage.IsPackInstalled(p)) return;
                DialogResult r = MessageBox.Show(this, "Remove the " + p.Id + " language pack?\n\nYou can download it again later. Other languages that share this pack will also need it downloaded again.", "Remove language pack", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
                if (r != DialogResult.Yes) return;
                controller.Storage.DeletePack(p);
                refreshLanguageList();
                RefreshAll();
                langProgressLabel.Text = "Removed " + p.Id + " pack. You can download it again anytime.";
                langProgressLabel.ForeColor = Palette.Muted;
            };
        }

        private void buildNotesTab()
        {
            FlowLayoutPanel root = tabRoots[3];
            FlowLayoutPanel head = createCard(root, "Notes", "Optional text-only transcripts saved on this PC. No recordings, no cloud. Auto-save is off by default.");
            chkAutoSave = Ui.CheckBox("Auto-save keyboard dictations", controller.Prefs.AutoSaveNotes);
            chkAutoSave.Margin = new Padding(0, 0, 0, 4);
            chkAutoSave.CheckedChanged += delegate
            {
                if (syncing) return;
                controller.SetAutoSaveNotes(chkAutoSave.Checked);
            };
            head.Controls.Add(chkAutoSave);
            addBody(head, "Keeps text only from dictations made with the floating microphone. Review sensitive text before enabling this option.", 9.0f, false, Palette.Muted, 10);
            FlowLayoutPanel noteRow = addRow(head, 4);
            btnSaveLast = addRowButton(noteRow, "Save last result", false, 148, 34);
            btnCopyAll = addRowButton(noteRow, "Copy all", false, 148, 34);
            btnClearAll = addRowButton(noteRow, "Clear all", false, 148, 34);
            btnClearAll.ForeColor = Palette.Red;
            btnClearAll.BackColor = Color.FromArgb(253, 237, 235);
            btnSaveLast.Click += delegate
            {
                if (string.IsNullOrEmpty(controller.LastTranscript))
                {
                    notesStatus.Text = "Nothing to save yet — dictate something first.";
                    notesStatus.ForeColor = Palette.Muted;
                    return;
                }
                NotesStore.Add(controller.LastTranscript, "Last result");
                notesStatus.Text = "Saved to Notes.";
                notesStatus.ForeColor = Palette.Brand;
                RefreshNotes();
            };
            btnCopyAll.Click += delegate
            {
                List<NoteItem> notes = NotesStore.Load();
                if (notes.Count == 0) return;
                System.Text.StringBuilder sb = new System.Text.StringBuilder();
                foreach (NoteItem n in notes)
                {
                    if (sb.Length > 0) sb.Append("\r\n\r\n");
                    sb.Append(n.Text);
                }
                try { Clipboard.SetText(sb.ToString()); notesStatus.Text = "Copied all notes to clipboard."; notesStatus.ForeColor = Palette.Brand; } catch { }
            };
            btnClearAll.Click += delegate
            {
                List<NoteItem> notes = NotesStore.Load();
                if (notes.Count == 0) return;
                DialogResult r = MessageBox.Show(this, "Delete all " + notes.Count + " saved notes?\n\nThis cannot be undone.", "Clear all notes", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
                if (r != DialogResult.Yes) return;
                NotesStore.Save(new List<NoteItem>());
                notesStatus.Text = "All notes cleared.";
                notesStatus.ForeColor = Palette.Muted;
                RefreshNotes();
            };
            notesSummary = addBody(head, "Saved notes (0)", 10f, true, Palette.Ink, 4);
            notesStatus = addBody(head, "", 9.0f, true, Palette.Brand, 0);
        }

        public void SelectTab(int index)
        {
            if (index < 0 || index > 3) return;
            selectTabInternal(index);
        }

        private void selectTabInternal(int index)
        {
            currentTab = index;
            for (int i = 0; i < 4; i++)
            {
                tabRoots[i].Visible = i == index;
                bool selected = i == index;
                navButtons[i].BackColor = selected ? Palette.Mint : Color.White;
                navButtons[i].ForeColor = selected ? Palette.Brand : Palette.Muted;
            }
            centerRoot(tabRoots[index]);
            if (index == 2) refreshLanguageList();
            if (index == 3) RefreshNotes();
        }

        private void onFormClosing(object sender, FormClosingEventArgs e)
        {
            if (!ExitRequested && e.CloseReason == CloseReason.UserClosing)
            {
                e.Cancel = true;
                Hide();
                if (!controller.Prefs.CloseToTrayNoticeShown)
                {
                    controller.Prefs.CloseToTrayNoticeShown = true;
                    PrefsStore.Save(controller.Prefs);
                    if (controller.Tray != null)
                        controller.Tray.ShowBalloonTip(3500, "Sayfill is still running", "Use the floating microphone or press " + controller.HotkeyLabel + " anywhere. Right-click the tray icon to exit.", ToolTipIcon.Info);
                }
            }
        }

        public void NotifyLastTranscript(string text)
        {
            if (dictateLastLabel != null)
            {
                string t = text == null ? "" : text.Trim();
                dictateLastLabel.Text = t.Length == 0 ? "Nothing dictated yet." : "Last inserted: " + (t.Length > 240 ? t.Substring(0, 237) + "…" : t);
                dictateLastLabel.ForeColor = t.Length == 0 ? Palette.Muted : Palette.Ink;
            }
            updateNotesActions();
        }

        public void RefreshAll()
        {
            if (refreshing) return;
            refreshing = true;
            try
            {
                refreshGeneral();
                refreshDictateCombo();
                refreshLanguageList();
                RefreshNotes();
                updateDictateButtons();
                updateNotesActions();
            }
            finally { refreshing = false; }
        }

        private void refreshGeneral()
        {
            if (genMicLabel == null) return;
            uint mics = 0;
            try { mics = waveInGetNumDevs(); } catch { }
            if (mics == 0)
            {
                genMicLabel.Text = "Microphone: none detected — connect one and allow microphone access for desktop apps in Windows Settings.";
                genMicLabel.ForeColor = Palette.Red;
            }
            else
            {
                genMicLabel.Text = "Microphone: ready (" + mics + " input device" + (mics == 1 ? "" : "s") + ")";
                genMicLabel.ForeColor = Palette.Ink;
            }
            genEngineLabel.Text = "Offline engine: TinyASR v" + controller.EngineVersion + " · ready";
            genEngineLabel.ForeColor = Palette.Ink;

            LocaleSpec loc = controller.CurrentLocale;
            if (loc != null)
            {
                PackSpec pack = controller.Catalog.PackFor(loc);
                bool ready = controller.Storage.IsPackReady(pack);
                string name = loc.Name;
                if (!string.Equals(loc.Name, loc.EnglishName, StringComparison.OrdinalIgnoreCase)) name += " — " + loc.EnglishName;
                if (ready)
                {
                    genLanguageLabel.Text = "Language: " + name + " — ready offline";
                    genLanguageLabel.ForeColor = Palette.Brand;
                }
                else
                {
                    genLanguageLabel.Text = "Language: " + name + " — needs one-time download (" + ModelDownloader.FormatMegabytes(ModelDownloader.DownloadSizeBytes(controller.Catalog, controller.Storage, pack)) + ")";
                    genLanguageLabel.ForeColor = Palette.Amber;
                }
            }
            genHotkeyLabel.Text = "Shortcut: " + controller.HotkeyLabel;
            genHotkeyLabel.ForeColor = controller.HotkeyRegistered ? Palette.Ink : Palette.Amber;
            if (genFloatingNote != null)
                genFloatingNote.Text = "Click the floating mic or press " + controller.HotkeyLabel + " anywhere to start and stop dictation. Right-click the microphone for options.";
            syncing = true;
            chkFloating.Checked = controller.FloatingVisible;
            if (chkAutoStop != null) chkAutoStop.Checked = controller.Prefs.AutoStopEnabled;
            if (autoStopSecondsCombo != null)
            {
                int idx = controller.Prefs.AutoStopSeconds <= 2 ? 0 : (controller.Prefs.AutoStopSeconds >= 5 ? 2 : 1);
                if (autoStopSecondsCombo.SelectedIndex != idx) autoStopSecondsCombo.SelectedIndex = idx;
                autoStopSecondsCombo.Enabled = controller.Prefs.AutoStopEnabled;
            }
            if (hotkeyCombo != null)
            {
                string preset = controller.Prefs.HotkeyPreset;
                if (!string.Equals(hotkeyCombo.SelectedItem as string, preset, StringComparison.Ordinal))
                {
                    int i = hotkeyCombo.Items.IndexOf(preset);
                    if (i >= 0) hotkeyCombo.SelectedIndex = i;
                }
            }
            syncing = false;
        }

        private List<LocaleItem> sortedLocaleItems()
        {
            List<LocaleItem> ready = new List<LocaleItem>();
            List<LocaleItem> other = new List<LocaleItem>();
            foreach (LocaleSpec l in controller.Catalog.Locales)
            {
                PackSpec p = controller.Catalog.PackFor(l);
                bool r = controller.Storage.IsPackReady(p);
                LocaleItem item = new LocaleItem();
                item.Locale = l;
                item.Ready = r;
                if (r) ready.Add(item); else other.Add(item);
            }
            Comparison<LocaleItem> cmp = delegate(LocaleItem a, LocaleItem b)
            {
                return string.Compare(a.Locale.EnglishName, b.Locale.EnglishName, StringComparison.OrdinalIgnoreCase);
            };
            ready.Sort(cmp);
            other.Sort(cmp);
            ready.AddRange(other);
            return ready;
        }

        private void refreshDictateCombo()
        {
            if (dictateLangCombo == null) return;
            comboUpdating = true;
            try
            {
                string currentId = controller.CurrentLocale != null ? controller.CurrentLocale.Id : "en";
                dictateLangCombo.Items.Clear();
                int selectIndex = 0;
                List<LocaleItem> items = sortedLocaleItems();
                for (int i = 0; i < items.Count; i++)
                {
                    dictateLangCombo.Items.Add(items[i]);
                    if (string.Equals(items[i].Locale.Id, currentId, StringComparison.OrdinalIgnoreCase)) selectIndex = i;
                }
                if (dictateLangCombo.Items.Count > 0) dictateLangCombo.SelectedIndex = selectIndex;
            }
            finally { comboUpdating = false; }
        }

        private void onDictateStartClicked()
        {
            if (DictationManager.Instance.IsActive)
            {
                controller.StopDictation();
                return;
            }
            LocaleSpec loc = controller.CurrentLocale;
            if (loc == null) return;
            PackSpec pack = controller.Catalog.PackFor(loc);
            if (!controller.Storage.IsPackReady(pack))
            {
                dictateStatus.Text = "Download the " + loc.EnglishName + " language pack in Languages first.";
                dictateStatus.ForeColor = Palette.Amber;
                SelectTab(2);
                return;
            }
            dictateStatus.Text = "Preparing offline model…";
            dictateStatus.ForeColor = Palette.Brand;
            controller.StartDictation(loc, DictationMode.TestPad);
        }

        private void updateDictateButtons()
        {
            bool hasText = dictateText != null && dictateText.TextLength > 0 && !textUpdating;
            if (dictateCopyButton != null)
            {
                dictateCopyButton.Enabled = hasText;
                dictateSaveButton.Enabled = hasText;
                dictateClearButton.Enabled = hasText && !DictationManager.Instance.IsActive;
            }
        }

        public void SetDictatePartial(DictationMode mode, string text)
        {
            if (mode != DictationMode.TestPad || dictateText == null) return;
            textUpdating = true;
            try
            {
                if (dictateText.Text != text)
                {
                    dictateText.Text = text;
                    dictateText.SelectionStart = dictateText.TextLength;
                    dictateText.ScrollToCaret();
                }
            }
            finally { textUpdating = false; }
            updateDictateButtons();
        }

        public void SetDictateFinal(string text)
        {
            if (dictateText == null) return;
            textUpdating = true;
            try
            {
                dictateText.Text = text;
                dictateText.SelectionStart = dictateText.TextLength;
                dictateText.ScrollToCaret();
            }
            finally { textUpdating = false; }
            if (dictateStatus != null)
            {
                dictateStatus.Text = string.IsNullOrEmpty(text) ? "No speech detected. Try again." : "Done. Review the text, then copy or save it as a note.";
                dictateStatus.ForeColor = string.IsNullOrEmpty(text) ? Palette.Muted : Palette.Brand;
            }
            updateDictateButtons();
        }

        public void SetDictationState(DictationState state, string message, DictationMode mode, string localeName)
        {
            if (dictateStartButton == null) return;
            bool active = state == DictationState.Loading || state == DictationState.Listening || state == DictationState.Processing;
            dictateStartButton.Text = active ? "Stop dictation" : "Start speaking";
            dictateStartButton.BackColor = active ? Palette.Coral : Palette.Brand;
            dictateStartButton.FlatAppearance.MouseOverBackColor = active ? Color.FromArgb(210, 86, 56) : Palette.BrandDark;
            dictateStartButton.FlatAppearance.MouseDownBackColor = dictateStartButton.FlatAppearance.MouseOverBackColor;
            dictateLangCombo.Enabled = !active;
            if (dictateStatus != null)
            {
                if (state == DictationState.Loading)
                {
                    dictateStatus.Text = message ?? "Preparing offline model…";
                    dictateStatus.ForeColor = Palette.Brand;
                }
                else if (state == DictationState.Listening)
                {
                    string stopHint = controller.Prefs.AutoStopEnabled
                        ? " Auto-stops after " + controller.Prefs.AutoStopSeconds + "s of silence."
                        : " Click Stop dictation when finished.";
                    dictateStatus.Text = mode == DictationMode.TestPad
                        ? "Listening… speak now." + stopHint
                        : "Listening in the active app… click Stop dictation or the floating mic to finish." + (controller.Prefs.AutoStopEnabled ? " Auto-stops after " + controller.Prefs.AutoStopSeconds + "s of silence." : "");
                    dictateStatus.ForeColor = Palette.Coral;
                }
                else if (state == DictationState.Processing)
                {
                    dictateStatus.Text = "Finishing…";
                    dictateStatus.ForeColor = Palette.Amber;
                }
                else if (state == DictationState.Error)
                {
                    dictateStatus.Text = "Error: " + (message ?? "Dictation failed.");
                    dictateStatus.ForeColor = Palette.Red;
                }
                else
                {
                    if (mode == DictationMode.TestPad && dictateText != null && dictateText.TextLength > 0 && string.IsNullOrEmpty(message))
                        dictateStatus.Text = "Ready.";
                    else if (!string.IsNullOrEmpty(message))
                        dictateStatus.Text = message;
                    else
                        dictateStatus.Text = "Ready. Click Start speaking and talk.";
                    dictateStatus.ForeColor = Palette.Muted;
                }
            }
            updateDictateButtons();
            if (mode == DictationMode.External && active && dictationStateIsListening(state))
            {
                // Keep General status in sync if visible.
                refreshGeneral();
            }
        }

        private static bool dictationStateIsListening(DictationState state)
        {
            return state == DictationState.Listening;
        }

        private LocaleSpec selectedLanguage()
        {
            if (langList == null || langList.SelectedItems.Count == 0) return null;
            return langList.SelectedItems[0].Tag as LocaleSpec;
        }

        private string localeDisplay(LocaleSpec l)
        {
            if (string.Equals(l.Name, l.EnglishName, StringComparison.OrdinalIgnoreCase)) return l.Name;
            return l.Name + " · " + l.EnglishName;
        }

        private void refreshLanguageList()
        {
            if (langList == null || langListUpdating) return;
            langListUpdating = true;
            try
            {
                string selectedId = null;
                LocaleSpec sel = selectedLanguage();
                if (sel != null) selectedId = sel.Id;
                else if (controller.CurrentLocale != null) selectedId = controller.CurrentLocale.Id;
                string query = langSearch != null ? langSearch.Text.Trim() : "";
                LocaleSpec current = controller.CurrentLocale;

                List<LocaleItem> items = sortedLocaleItems();
                langList.BeginUpdate();
                langList.Items.Clear();
                ListViewItem toSelect = null;
                foreach (LocaleItem item in items)
                {
                    LocaleSpec l = item.Locale;
                    if (query.Length > 0)
                    {
                        bool match = contains(l.Name, query) || contains(l.EnglishName, query) || contains(l.Id, query) || contains(l.Pack, query);
                        if (!match) continue;
                    }
                    PackSpec pack = controller.Catalog.PackFor(l);
                    bool ready = controller.Storage.IsPackReady(pack);
                    string status;
                    if (downloading && pack.Id == downloadingPackId)
                        status = "Downloading " + downloadPercent + "%";
                    else if (ready)
                        status = (current != null && current.Id == l.Id) ? "Ready · selected" : "Ready offline";
                    else
                        status = "Download " + ModelDownloader.FormatMegabytes(ModelDownloader.DownloadSizeBytes(controller.Catalog, controller.Storage, pack));
                    ListViewItem row = new ListViewItem(localeDisplay(l));
                    row.SubItems.Add(pack.Id);
                    row.SubItems.Add(status);
                    row.Tag = l;
                    if (ready) row.ForeColor = Palette.Ink;
                    else row.ForeColor = Color.FromArgb(100, 110, 105);
                    langList.Items.Add(row);
                    if (selectedId != null && string.Equals(l.Id, selectedId, StringComparison.OrdinalIgnoreCase)) toSelect = row;
                }
                if (toSelect != null) toSelect.Selected = true; // triggers selection UI
                else if (langList.Items.Count > 0) langList.Items[0].Selected = true;
                langList.EndUpdate();
            }
            finally { langListUpdating = false; }
            updateLanguageStorageLabel();
            updateLanguageSelectionUi();
        }

        private static bool contains(string source, string query)
        {
            if (source == null) return false;
            return source.IndexOf(query, StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private void updateLanguageStorageLabel()
        {
            if (langStorageLabel == null) return;
            long bytes = controller.Storage.InstalledBytes(controller.Catalog);
            int readyPacks = 0;
            foreach (PackSpec p in controller.Catalog.Packs.Values)
                if (controller.Storage.IsPackReady(p)) readyPacks++;
            langStorageLabel.Text = readyPacks + " of " + controller.Catalog.Packs.Count + " packs ready offline · " + ModelDownloader.FormatMegabytes(bytes) + " installed";
        }

        private void updateLanguageSelectionUi()
        {
            LocaleSpec l = selectedLanguage();
            if (l == null)
            {
                if (langInfo != null) langInfo.Text = "Select a language to see details.";
                if (btnLangDownload != null) btnLangDownload.Enabled = false;
                if (btnLangUse != null) btnLangUse.Enabled = false;
                if (btnLangRemove != null) btnLangRemove.Enabled = false;
                return;
            }
            PackSpec pack = controller.Catalog.PackFor(l);
            bool ready = controller.Storage.IsPackReady(pack);
            bool selected = controller.CurrentLocale != null && string.Equals(controller.CurrentLocale.Id, l.Id, StringComparison.OrdinalIgnoreCase);
            bool isDownloading = downloading && pack.Id == downloadingPackId;
            string languages = string.Join(", ", pack.Languages.ToArray());
            if (isDownloading)
                langInfo.Text = localeDisplay(l) + " · pack " + pack.Id + " (" + languages + ") · downloading " + downloadPercent + "%";
            else if (ready)
                langInfo.Text = localeDisplay(l) + " · pack " + pack.Id + " (" + languages + ") · ready offline" + (selected ? " · selected" : "");
            else
                langInfo.Text = localeDisplay(l) + " · pack " + pack.Id + " (" + languages + ") · download " + ModelDownloader.FormatMegabytes(ModelDownloader.DownloadSizeBytes(controller.Catalog, controller.Storage, pack));
            langInfo.ForeColor = ready ? Palette.Brand : Palette.Muted;
            if (btnLangDownload != null)
            {
                btnLangDownload.Enabled = !downloading && !ready;
                btnLangDownload.Text = ready ? "Downloaded" : (isDownloading ? "Downloading…" : "Download · " + ModelDownloader.FormatMegabytes(ModelDownloader.DownloadSizeBytes(controller.Catalog, controller.Storage, pack)));
            }
            if (btnLangUse != null)
            {
                btnLangUse.Enabled = !downloading && ready && !selected;
                btnLangUse.Text = selected ? "Selected" : "Use language";
            }
            if (btnLangRemove != null)
                btnLangRemove.Enabled = !downloading && controller.Storage.IsPackInstalled(pack);
        }

        private void startLanguageDownload(LocaleSpec locale)
        {
            if (downloading || locale == null) return;
            PackSpec pack = controller.Catalog.PackFor(locale);
            if (controller.Storage.IsPackReady(pack)) return;
            downloading = true;
            downloadingPackId = pack.Id;
            downloadPercent = 0;
            langProgress.Visible = true;
            langProgress.Value = 0;
            langProgressLabel.ForeColor = Palette.Brand;
            langProgressLabel.Text = "Starting download of " + locale.EnglishName + " pack…";
            refreshLanguageList();
            langInfo.Text = localeDisplay(locale) + " · pack " + pack.Id + " · starting download…";

            Thread t = new Thread(delegate()
            {
                try
                {
                    ModelDownloader.DownloadPack(controller.Catalog, controller.Storage, pack, delegate(int pct, string label)
                    {
                        int safe = Math.Max(0, Math.Min(100, pct));
                        PostUi(delegate
                        {
                            if (IsDisposed) return;
                            downloadPercent = safe;
                            langProgress.Value = safe;
                            langProgressLabel.Text = "Downloading " + label + "… " + safe + "%";
                            updateDownloadRowStatus(pack.Id, safe);
                            updateLanguageSelectionUi();
                        });
                    });
                    PostUi(delegate
                    {
                        if (IsDisposed) return;
                        downloading = false;
                        downloadingPackId = "";
                        langProgress.Visible = false;
                        langProgress.Value = 0;
                        langProgressLabel.ForeColor = Palette.Brand;
                        langProgressLabel.Text = pack.Id + " downloaded — " + locale.EnglishName + " is ready offline.";
                        controller.SelectLocale(locale.Id);
                        RefreshAll();
                    });
                }
                catch (Exception ex)
                {
                    PostUi(delegate
                    {
                        if (IsDisposed) return;
                        downloading = false;
                        downloadingPackId = "";
                        langProgress.Visible = false;
                        langProgressLabel.ForeColor = Palette.Red;
                        langProgressLabel.Text = "Download failed: " + ex.Message;
                        RefreshAll();
                    });
                }
            });
            t.IsBackground = true;
            t.Name = "sayfill-download";
            t.Start();
        }

        private void PostUi(Action action)
        {
            if (IsDisposed || !IsHandleCreated) return;
            try { BeginInvoke(action); } catch { }
        }

        private void updateDownloadRowStatus(string packId, int pct)
        {
            langListUpdating = true;
            try
            {
                foreach (ListViewItem item in langList.Items)
                {
                    LocaleSpec l = item.Tag as LocaleSpec;
                    if (l == null) continue;
                    if (string.Equals(l.Pack, packId, StringComparison.OrdinalIgnoreCase) && item.SubItems.Count > 2)
                        item.SubItems[2].Text = "Downloading " + pct + "%";
                }
            }
            finally { langListUpdating = false; }
        }

        private void addNoteCard(NoteItem note, FlowLayoutPanel root)
        {
            CardPanel card = new CardPanel();
            card.Width = CardWidth;
            card.MinimumSize = new Size(CardWidth, 0);
            card.AutoSize = true;
            card.AutoSizeMode = AutoSizeMode.GrowAndShrink;
            card.Margin = new Padding(0, 0, 0, 10);
            FlowLayoutPanel inner = new FlowLayoutPanel();
            inner.FlowDirection = FlowDirection.TopDown;
            inner.WrapContents = false;
            inner.AutoSize = true;
            inner.AutoSizeMode = AutoSizeMode.GrowAndShrink;
            inner.Width = InnerWidth;
            inner.MinimumSize = new Size(InnerWidth, 0);
            inner.BackColor = Color.White;
            inner.Margin = new Padding(0);
            card.Controls.Add(inner);

            Label text = Ui.WrapLabel(note.Text, 10.2f, false, Palette.Ink, ControlWidth);
            text.Margin = new Padding(0, 0, 0, 6);
            inner.Controls.Add(text);
            string source = string.IsNullOrEmpty(note.Source) ? "Note" : note.Source;
            Label meta = Ui.WrapLabel(source + " · " + note.At, 8.6f, false, Palette.Muted, ControlWidth);
            meta.Margin = new Padding(0, 0, 0, 4);
            inner.Controls.Add(meta);
            FlowLayoutPanel row = new FlowLayoutPanel();
            row.FlowDirection = FlowDirection.LeftToRight;
            row.WrapContents = false;
            row.AutoSize = true;
            row.Width = ControlWidth;
            row.Margin = new Padding(0, 0, 0, 0);
            row.BackColor = Color.White;
            inner.Controls.Add(row);
            Button copy = Ui.Button("Copy", false, 30);
            copy.Width = 110;
            copy.Font = Ui.Font(8.8f, true);
            copy.Margin = new Padding(0, 0, 8, 0);
            Button del = Ui.Button("Delete", false, 30);
            del.Width = 110;
            del.Font = Ui.Font(8.8f, true);
            del.ForeColor = Palette.Red;
            del.BackColor = Color.FromArgb(253, 237, 235);
            del.Margin = new Padding(0, 0, 0, 0);
            copy.Click += delegate
            {
                try { Clipboard.SetText(note.Text); notesStatus.Text = "Copied note to clipboard."; notesStatus.ForeColor = Palette.Brand; } catch { }
            };
            del.Click += delegate
            {
                List<NoteItem> notes = NotesStore.Load();
                notes.Remove(note);
                NotesStore.Save(notes);
                notesStatus.Text = "Note deleted.";
                notesStatus.ForeColor = Palette.Muted;
                RefreshNotes();
            };
            row.Controls.Add(copy);
            row.Controls.Add(del);
            root.Controls.Add(card);
            noteCards.Add(card);
        }

        public void RefreshNotes()
        {
            if (notesSummary == null) return;
            FlowLayoutPanel root = tabRoots[3];
            foreach (Control c in noteCards) { root.Controls.Remove(c); c.Dispose(); }
            noteCards.Clear();
            if (notesEmpty != null)
            {
                root.Controls.Remove(notesEmpty);
                notesEmpty.Dispose();
                notesEmpty = null;
            }
            List<NoteItem> notes = NotesStore.Load();
            notesSummary.Text = "Saved notes (" + notes.Count + ")";
            if (notes.Count == 0)
            {
                notesEmpty = new CardPanel();
                notesEmpty.Width = CardWidth;
                notesEmpty.MinimumSize = new Size(CardWidth, 0);
                notesEmpty.AutoSize = true;
                notesEmpty.AutoSizeMode = AutoSizeMode.GrowAndShrink;
                notesEmpty.Margin = new Padding(0, 0, 0, 10);
                FlowLayoutPanel emptyInner = new FlowLayoutPanel();
                emptyInner.FlowDirection = FlowDirection.TopDown;
                emptyInner.WrapContents = false;
                emptyInner.AutoSize = true;
                emptyInner.AutoSizeMode = AutoSizeMode.GrowAndShrink;
                emptyInner.Width = InnerWidth;
                emptyInner.MinimumSize = new Size(InnerWidth, 0);
                emptyInner.BackColor = Color.White;
                emptyInner.Margin = new Padding(0);
                Label emptyLabel = Ui.WrapLabel("No saved notes yet. Use “Save note” in Dictate, “Save last result” above, or turn on auto-save for floating-mic dictations.", 9.2f, false, Palette.Muted, ControlWidth);
                emptyLabel.Margin = new Padding(0);
                emptyInner.Controls.Add(emptyLabel);
                notesEmpty.Controls.Add(emptyInner);
                noteCards.Add(notesEmpty);
                root.Controls.Add(notesEmpty);
            }
            else
            {
                foreach (NoteItem n in notes) addNoteCard(n, root);
            }
            syncing = true;
            chkAutoSave.Checked = controller.Prefs.AutoSaveNotes;
            syncing = false;
            updateNotesActions();
        }

        private void updateNotesActions()
        {
            if (btnSaveLast == null) return;
            bool hasLast = !string.IsNullOrEmpty(controller.LastTranscript);
            btnSaveLast.Enabled = hasLast;
            List<NoteItem> notes = NotesStore.Load();
            btnCopyAll.Enabled = notes.Count > 0;
            btnClearAll.Enabled = notes.Count > 0;
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == AppController.WmHotkey && m.WParam.ToInt32() == AppController.HotkeyId)
            {
                controller.OnHotkeyMessage();
                return;
            }
            if (m.Msg == AppController.WmShowApp)
            {
                controller.ShowMain(-1);
                return;
            }
            base.WndProc(ref m);
        }
    }
}
