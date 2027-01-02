using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Text;
using System.Web.Script.Serialization;

namespace Sayfill
{
    public class HelperSpec
    {
        public string Key;
        public string File;
        public string Url;
        public string MirrorUrl;
        public int Version;
        public long SizeBytes;
    }

    public class PackSpec
    {
        public string Id;
        public string File;
        public string Url;
        public string MirrorUrl;
        public int Version;
        public long SizeBytes;
        public List<string> Languages;
    }

    public class LocaleSpec
    {
        public string Id;
        public string Name;
        public string EnglishName;
        public string Pack;
        public string ModelLang;
    }

    public class ModelCatalog
    {
        public int TinyAsrVersion;
        public string UpstreamCommit;
        public Dictionary<string, HelperSpec> Helpers = new Dictionary<string, HelperSpec>();
        public Dictionary<string, PackSpec> Packs = new Dictionary<string, PackSpec>();
        public List<string> PackOrder = new List<string>();
        public List<LocaleSpec> Locales = new List<LocaleSpec>();

        public PackSpec PackFor(LocaleSpec locale)
        {
            PackSpec pack;
            Packs.TryGetValue(locale.Pack, out pack);
            if (pack == null) throw new InvalidOperationException("Language pack not found: " + locale.Pack);
            return pack;
        }

        public LocaleSpec Locale(string id)
        {
            foreach (LocaleSpec l in Locales)
                if (string.Equals(l.Id, id, StringComparison.OrdinalIgnoreCase)) return l;
            return null;
        }

        public List<LocaleSpec> LocalesForPack(string packId)
        {
            List<LocaleSpec> result = new List<LocaleSpec>();
            foreach (LocaleSpec l in Locales)
                if (string.Equals(l.Pack, packId, StringComparison.OrdinalIgnoreCase)) result.Add(l);
            return result;
        }

        public static ModelCatalog LoadEmbedded()
        {
            Assembly asm = Assembly.GetExecutingAssembly();
            string text = null;
            using (Stream s = asm.GetManifestResourceStream("models.json"))
            {
                if (s != null)
                {
                    using (StreamReader r = new StreamReader(s, Encoding.UTF8))
                        text = r.ReadToEnd();
                }
            }
            if (text == null)
            {
                string local = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "models.json");
                if (File.Exists(local)) text = File.ReadAllText(local, Encoding.UTF8);
            }
            if (text == null) throw new InvalidOperationException("models.json is missing from the app resources.");
            return Parse(text);
        }

        public static ModelCatalog Parse(string text)
        {
            JavaScriptSerializer js = new JavaScriptSerializer();
            Dictionary<string, object> root = (Dictionary<string, object>)js.DeserializeObject(text);
            ModelCatalog catalog = new ModelCatalog();
            catalog.TinyAsrVersion = ToInt(root.ContainsKey("tinyasrVersion") ? root["tinyasrVersion"] : 0, 10);
            if (root.ContainsKey("upstreamCommit") && root["upstreamCommit"] != null)
                catalog.UpstreamCommit = Convert.ToString(root["upstreamCommit"]);

            Dictionary<string, object> helpers = root.ContainsKey("helpers") ? root["helpers"] as Dictionary<string, object> : null;
            if (helpers != null)
            {
                foreach (KeyValuePair<string, object> kv in helpers)
                {
                    Dictionary<string, object> h = (Dictionary<string, object>)kv.Value;
                    HelperSpec spec = new HelperSpec();
                    spec.Key = kv.Key;
                    spec.File = Str(h, "file");
                    spec.Url = Str(h, "url");
                    spec.MirrorUrl = Str(h, "mirrorUrl");
                    spec.Version = ToInt(h.ContainsKey("version") ? h["version"] : 10, 10);
                    spec.SizeBytes = ToLong(h.ContainsKey("sizeBytes") ? h["sizeBytes"] : 0L);
                    catalog.Helpers[kv.Key] = spec;
                }
            }

            object[] packs = root.ContainsKey("packs") ? root["packs"] as object[] : null;
            if (packs != null)
            {
                foreach (object item in packs)
                {
                    Dictionary<string, object> p = (Dictionary<string, object>)item;
                    PackSpec spec = new PackSpec();
                    spec.Id = Str(p, "id");
                    spec.File = Str(p, "file");
                    spec.Url = Str(p, "url");
                    spec.MirrorUrl = Str(p, "mirrorUrl");
                    spec.Version = ToInt(p.ContainsKey("version") ? p["version"] : 10, 10);
                    spec.SizeBytes = ToLong(p.ContainsKey("sizeBytes") ? p["sizeBytes"] : 0L);
                    spec.Languages = new List<string>();
                    object[] langs = p.ContainsKey("languages") ? p["languages"] as object[] : null;
                    if (langs != null)
                        foreach (object lang in langs) spec.Languages.Add(Convert.ToString(lang));
                    catalog.Packs[spec.Id] = spec;
                    catalog.PackOrder.Add(spec.Id);
                }
            }

            object[] locales = root.ContainsKey("locales") ? root["locales"] as object[] : null;
            if (locales != null)
            {
                foreach (object item in locales)
                {
                    Dictionary<string, object> l = (Dictionary<string, object>)item;
                    LocaleSpec spec = new LocaleSpec();
                    spec.Id = Str(l, "id");
                    spec.Name = Str(l, "name");
                    spec.EnglishName = Str(l, "englishName");
                    if (string.IsNullOrEmpty(spec.EnglishName)) spec.EnglishName = spec.Id;
                    spec.Pack = Str(l, "pack");
                    spec.ModelLang = Str(l, "modelLang");
                    catalog.Locales.Add(spec);
                }
            }
            return catalog;
        }

        private static string Str(Dictionary<string, object> d, string key)
        {
            if (!d.ContainsKey(key) || d[key] == null) return "";
            return Convert.ToString(d[key]);
        }

        private static int ToInt(object v, int fallback)
        {
            if (v == null) return fallback;
            try { return Convert.ToInt32(v); } catch { return fallback; }
        }

        private static long ToLong(object v)
        {
            if (v == null) return 0L;
            try { return Convert.ToInt64(v); } catch { return 0L; }
        }
    }

    public class ModelStorage
    {
        public const string HelperVadFile = "silero_vad.onnx";
        public const string HelperParaFile = "tinypar.tpar";

        public readonly string ModelsDir;

        public ModelStorage(string dataDir)
        {
            ModelsDir = Path.Combine(dataDir, "models");
            Directory.CreateDirectory(ModelsDir);
        }

        public string PathForFile(string fileName) { return Path.Combine(ModelsDir, fileName); }
        public string PackPath(PackSpec pack) { return PathForFile(pack.File); }
        public string VadPath() { return PathForFile(HelperVadFile); }
        public string ParaPath() { return PathForFile(HelperParaFile); }

        public bool IsPackInstalled(PackSpec pack)
        {
            FileInfo fi = new FileInfo(PackPath(pack));
            return fi.Exists && fi.Length > 0;
        }

        public bool IsVadInstalled()
        {
            FileInfo fi = new FileInfo(VadPath());
            return fi.Exists && fi.Length > 0;
        }

        public bool IsParaInstalled()
        {
            FileInfo fi = new FileInfo(ParaPath());
            return fi.Exists && fi.Length > 0;
        }

        public bool IsPackReady(PackSpec pack) { return IsPackInstalled(pack) && IsVadInstalled(); }

        public long InstalledBytes(ModelCatalog catalog)
        {
            long total = 0;
            foreach (PackSpec p in catalog.Packs.Values) if (IsPackInstalled(p)) total += new FileInfo(PackPath(p)).Length;
            if (IsVadInstalled()) total += new FileInfo(VadPath()).Length;
            if (IsParaInstalled()) total += new FileInfo(ParaPath()).Length;
            return total;
        }

        public void DeletePack(PackSpec pack)
        {
            TryDelete(PackPath(pack));
            TryDelete(PackPath(pack) + ".part");
            TryDelete(PackPath(pack) + ".gz.part");
        }

        private static void TryDelete(string path)
        {
            try { if (File.Exists(path)) File.Delete(path); } catch { }
        }
    }

    public class ModelDownloadException : Exception
    {
        public ModelDownloadException(string message) : base(message) { }
    }

    public static class ModelDownloader
    {
        static ModelDownloader()
        {
            try { ServicePointManager.SecurityProtocol = (SecurityProtocolType)3072; } // TLS 1.2
            catch { }
        }

        private class DownloadItem
        {
            public string File;
            public string Url;
            public string MirrorUrl;
            public long SizeBytes;
            public string Label;
        }

        public static long DownloadSizeBytes(ModelCatalog catalog, ModelStorage storage, PackSpec pack)
        {
            long total = 0L;
            if (!storage.IsVadInstalled() && catalog.Helpers.ContainsKey("vad")) total += catalog.Helpers["vad"].SizeBytes;
            if (!storage.IsParaInstalled() && catalog.Helpers.ContainsKey("para")) total += catalog.Helpers["para"].SizeBytes;
            if (!storage.IsPackInstalled(pack)) total += pack.SizeBytes;
            return total;
        }

        public static string FormatMegabytes(long bytes)
        {
            if (bytes <= 0L) return "30–38 MB";
            double mb = bytes / (1024.0 * 1024.0);
            if (mb >= 10.0) return Math.Round(mb).ToString("0") + " MB";
            return mb.ToString("0.0") + " MB";
        }

        public static void DownloadPack(ModelCatalog catalog, ModelStorage storage, PackSpec pack, Action<int, string> onProgress)
        {
            List<DownloadItem> items = new List<DownloadItem>();
            HelperSpec h;
            if (!storage.IsVadInstalled())
            {
                if (!catalog.Helpers.TryGetValue("vad", out h)) throw new ModelDownloadException("Manifest is missing the VAD helper");
                items.Add(new DownloadItem { File = h.File, Url = h.Url, MirrorUrl = h.MirrorUrl, SizeBytes = h.SizeBytes, Label = "voice activity model" });
            }
            if (!storage.IsParaInstalled() && catalog.Helpers.TryGetValue("para", out h))
            {
                items.Add(new DownloadItem { File = h.File, Url = h.Url, MirrorUrl = h.MirrorUrl, SizeBytes = h.SizeBytes, Label = "paragraph helper" });
            }
            if (!storage.IsPackInstalled(pack))
            {
                items.Add(new DownloadItem { File = pack.File, Url = pack.Url, MirrorUrl = pack.MirrorUrl, SizeBytes = pack.SizeBytes, Label = pack.Id + " language pack" });
            }
            if (items.Count == 0)
            {
                if (onProgress != null) onProgress(100, pack.Id + " ready");
                return;
            }

            long totalExpected = 0;
            foreach (DownloadItem item in items) if (item.SizeBytes > 0) totalExpected += item.SizeBytes;
            long completed = 0;
            int lastPercent = -2;
            string lastLabel = "";
            Stopwatch throttle = Stopwatch.StartNew();

            Action<int, string, bool> emit = delegate(int percent, string label, bool force)
            {
                if (!force && percent == lastPercent && label == lastLabel) return;
                if (!force && percent == lastPercent && label == lastLabel && throttle.ElapsedMilliseconds < 125) return;
                lastPercent = percent;
                lastLabel = label;
                throttle.Restart();
                if (onProgress != null) onProgress(percent, label);
            };

            foreach (DownloadItem item in items)
            {
                string destination = storage.PathForFile(item.File);
                long size = item.SizeBytes > 0 ? item.SizeBytes : 0;
                long baseDone = completed;
                emit(totalExpected > 0 ? (int)Math.Min(99, (baseDone * 100L) / totalExpected) : -1, item.Label, true);
                int capturedPercent = totalExpected > 0 ? 0 : -1;
                downloadAndUnpack(item, destination, delegate(long currentBytes)
                {
                    if (totalExpected > 0)
                    {
                        long done = baseDone + Math.Min(Math.Max(currentBytes, 0), size);
                        int pct = (int)Math.Min(99, (done * 100L) / totalExpected);
                        if (pct != capturedPercent)
                        {
                            capturedPercent = pct;
                            emit(pct, item.Label, false);
                        }
                    }
                });
                completed += size;
            }
            emit(100, pack.Id + " ready", true);
        }

        private static void downloadAndUnpack(DownloadItem item, string destination, Action<long> onBytes)
        {
            string parent = Path.GetDirectoryName(destination);
            if (!Directory.Exists(parent)) Directory.CreateDirectory(parent);
            string gzTemp = destination + ".gz.part";
            string outTemp = destination + ".part";
            try
            {
                downloadToTemp(new string[] { item.Url, item.MirrorUrl }, gzTemp, item.SizeBytes, onBytes);
                using (FileStream input = new FileStream(gzTemp, FileMode.Open, FileAccess.Read, FileShare.Read))
                using (GZipStream gzip = new GZipStream(input, CompressionMode.Decompress))
                using (FileStream output = new FileStream(outTemp, FileMode.Create, FileAccess.Write, FileShare.None))
                {
                    byte[] buffer = new byte[65536];
                    int read;
                    while ((read = gzip.Read(buffer, 0, buffer.Length)) > 0) output.Write(buffer, 0, read);
                }
                if (new FileInfo(outTemp).Length <= 0) throw new IOException("Unpacked file is empty");
                if (File.Exists(destination)) File.Delete(destination);
                File.Move(outTemp, destination);
            }
            catch (ModelDownloadException)
            {
                throw;
            }
            catch (Exception e)
            {
                throw new ModelDownloadException(e.Message);
            }
            finally
            {
                try { if (File.Exists(gzTemp)) File.Delete(gzTemp); } catch { }
                try { if (File.Exists(outTemp)) File.Delete(outTemp); } catch { }
            }
        }

        private static void downloadToTemp(string[] urls, string temp, long expectedSize, Action<long> onBytes)
        {
            Exception lastError = null;
            List<string> tried = new List<string>();
            foreach (string raw in urls)
            {
                if (string.IsNullOrEmpty(raw)) continue;
                if (tried.Contains(raw)) continue;
                tried.Add(raw);
                try { if (File.Exists(temp)) File.Delete(temp); } catch { }
                HttpWebResponse response = null;
                try
                {
                    Uri uri = new Uri(raw);
                    if (!string.Equals(uri.Scheme, "https", StringComparison.OrdinalIgnoreCase))
                        throw new IOException("Only HTTPS downloads are allowed");
                    HttpWebRequest request = (HttpWebRequest)WebRequest.Create(uri);
                    request.Method = "GET";
                    request.Timeout = 30000;
                    request.ReadWriteTimeout = 30000;
                    request.AllowAutoRedirect = true;
                    request.UserAgent = "Sayfill-Windows/1.0";
                    request.Headers["Accept-Encoding"] = "identity";
                    response = (HttpWebResponse)request.GetResponse();
                    if ((int)response.StatusCode < 200 || (int)response.StatusCode > 299)
                        throw new IOException("HTTP " + (int)response.StatusCode);
                    long contentLength = response.ContentLength;
                    long got = 0;
                    byte[] buffer = new byte[131072];
                    using (Stream input = response.GetResponseStream())
                    using (FileStream output = new FileStream(temp, FileMode.Create, FileAccess.Write, FileShare.None))
                    {
                        int read;
                        while ((read = input.Read(buffer, 0, buffer.Length)) > 0)
                        {
                            output.Write(buffer, 0, read);
                            got += read;
                            if (onBytes != null) onBytes(got);
                        }
                    }
                    if (got <= 0) throw new IOException("Empty download");
                    if (contentLength > 0 && got != contentLength) throw new IOException("Incomplete download");
                    if (expectedSize > 0 && got != expectedSize) throw new IOException("Unexpected file size");
                    return;
                }
                catch (Exception e)
                {
                    lastError = e;
                    try { if (File.Exists(temp)) File.Delete(temp); } catch { }
                }
                finally
                {
                    if (response != null) response.Close();
                }
            }
            throw new ModelDownloadException(lastError != null ? lastError.Message : "Network error");
        }
    }
}
