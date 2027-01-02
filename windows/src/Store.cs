using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using System.Text;
using System.Web.Script.Serialization;

namespace Sayfill
{
    public static class AppPaths
    {
        public static readonly string DataDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Sayfill");
        public static readonly string PrefsPath = Path.Combine(DataDir, "prefs.json");
        public static readonly string NotesPath = Path.Combine(DataDir, "notes.json");

        public static string NativeDllPath
        {
            get { return Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "sayfill_core.dll"); }
        }

        public static void EnsureDataDirs()
        {
            Directory.CreateDirectory(DataDir);
        }

        public static void EnsureNativeDll()
        {
            // Portable folder layout: Sayfill.exe, sayfill_core.dll and models.json live together.
            // No runtime extraction or dropped files in AppData, which keeps endpoint security happy.
            if (!File.Exists(NativeDllPath))
                throw new FileNotFoundException("sayfill_core.dll is missing. Keep it in the same folder as Sayfill.exe.");
        }
    }

    public class Preferences
    {
        public string LocaleId { get; set; }
        public bool ShowFloating { get; set; }
        public bool AutoSaveNotes { get; set; }
        public bool AutoStopEnabled { get; set; }
        public int AutoStopSeconds { get; set; }
        public string HotkeyPreset { get; set; }
        public int WidgetX { get; set; }
        public int WidgetY { get; set; }
        public bool CloseToTrayNoticeShown { get; set; }

        public Preferences()
        {
            LocaleId = "en";
            ShowFloating = true;
            AutoSaveNotes = false;
            AutoStopEnabled = true;
            AutoStopSeconds = 3;
            HotkeyPreset = "Ctrl+Alt+Space";
            WidgetX = -1;
            WidgetY = -1;
            CloseToTrayNoticeShown = false;
        }
    }

    public class NoteItem
    {
        public string Text { get; set; }
        public string At { get; set; }
        public string Source { get; set; }
    }

    public class PrefsStore
    {
        private static readonly JavaScriptSerializer js = new JavaScriptSerializer();

        public static Preferences Load()
        {
            try
            {
                if (File.Exists(AppPaths.PrefsPath))
                {
                    Preferences p = js.Deserialize<Preferences>(File.ReadAllText(AppPaths.PrefsPath, Encoding.UTF8));
                    if (p != null)
                    {
                        if (string.IsNullOrEmpty(p.LocaleId)) p.LocaleId = "en";
                        return p;
                    }
                }
            }
            catch { }
            return new Preferences();
        }

        public static void Save(Preferences prefs)
        {
            try
            {
                AppPaths.EnsureDataDirs();
                File.WriteAllText(AppPaths.PrefsPath, js.Serialize(prefs), Encoding.UTF8);
            }
            catch { }
        }
    }

    public class NotesStore
    {
        private static readonly JavaScriptSerializer js = new JavaScriptSerializer();

        public static List<NoteItem> Load()
        {
            try
            {
                if (File.Exists(AppPaths.NotesPath))
                {
                    List<NoteItem> list = js.Deserialize<List<NoteItem>>(File.ReadAllText(AppPaths.NotesPath, Encoding.UTF8));
                    if (list != null) return list;
                }
            }
            catch { }
            return new List<NoteItem>();
        }

        public static void Save(List<NoteItem> notes)
        {
            try
            {
                AppPaths.EnsureDataDirs();
                File.WriteAllText(AppPaths.NotesPath, js.Serialize(notes), Encoding.UTF8);
            }
            catch { }
        }

        public static void Add(string text, string source)
        {
            if (string.IsNullOrEmpty(text) || text.Trim().Length == 0) return;
            List<NoteItem> notes = Load();
            notes.Insert(0, new NoteItem { Text = text.Trim(), At = DateTime.Now.ToString("dd MMM yyyy, HH:mm"), Source = source });
            if (notes.Count > 200) notes.RemoveRange(200, notes.Count - 200);
            Save(notes);
        }
    }
}
