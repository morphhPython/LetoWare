// Install + launch pipeline for LetoWare Loader.
// Everything is downloaded into %APPDATA%\.letoware so the loader never touches
// the user's own .minecraft install, except to reuse an existing asset store
// when one is already on disk (700 MB of assets is a silly thing to fetch twice).

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace LetoWare.Loader
{
    internal static class Launcher
    {
        // The loader form sets this too, but a static start makes the pipeline
        // safe no matter which entry point (GUI, harness) calls it first.
        static Launcher()
        {
            System.Net.ServicePointManager.SecurityProtocol = SecurityProtocolType.Tls12;
        }

        private const string MinecraftVersion = "1.21.11";
        private const string ManifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
        private const string FabricLoaderApi = "https://meta.fabricmc.net/v2/versions/loader/" + MinecraftVersion;
        private const string FabricProfileApi = "https://meta.fabricmc.net/v2/versions/loader/" + MinecraftVersion + "/{0}/profile/json";
        private const string AdoptiumUrl = "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse?project=jdk";
        private const string FabricApiProject = "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%22"
            + MinecraftVersion + "%22%5D&loaders=%5B%22fabric%22%5D";

        private static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };

        // ------------------------------------------------------------ entry points

        public static void Install(Paths paths, Settings settings, Reporter log)
        {
            paths.Ensure();
            log.Step("java");
            string java = EnsureJava(paths, log);
            log.Log("java: " + java);

            log.Step("version manifest");
            Dictionary<string, object> vanilla = DownloadVanilla(paths, log);

            log.Step("fabric");
            Dictionary<string, object> fabric = DownloadFabric(settings, log);
            string fabricDir = Path.Combine(paths.Versions, "fabric");
            Directory.CreateDirectory(fabricDir);
            File.WriteAllText(Path.Combine(fabricDir, "profile.json"), Json.Serialize(fabric));

            log.Step("libraries");
            List<Dictionary<string, object>> libraries = MergeLibraries(vanilla, fabric);
            DownloadLibraries(paths, libraries, log);

            log.Step("client jar");
            DownloadClient(paths, vanilla, log);

            log.Step("assets");
            DownloadAssets(paths, vanilla, log);

            log.Step("mods");
            DropMods(paths, log);
        }

        public static Process Launch(Paths paths, Settings settings, Reporter log)
        {
            Dictionary<string, object> vanilla = ReadJson(Path.Combine(paths.Versions, MinecraftVersion, MinecraftVersion + ".json"));
            Dictionary<string, object> fabric = ReadJson(Path.Combine(paths.Versions, "fabric", "profile.json"));
            if (vanilla == null || fabric == null)
            {
                throw new InvalidOperationException("version files missing - press download first");
            }

            string java = EnsureJava(paths, log);
            string natives = paths.Natives;
            ExtractNatives(paths, MergeLibraries(vanilla, fabric), natives);

            string classpath = BuildClasspath(paths, vanilla, fabric);
            string assetsDir = AssetsDir(paths, vanilla);
            string assetIndex = Convert.ToString(((Dictionary<string, object>)vanilla["assetIndex"])["id"]);

            string uuid = OfflineUuid(settings.Nick);
            var vars = new Dictionary<string, string>();
            vars["auth_player_name"] = settings.Nick;
            vars["version_name"] = MinecraftVersion;
            vars["game_directory"] = paths.Game;
            vars["assets_root"] = assetsDir;
            vars["assets_index_name"] = assetIndex;
            vars["auth_uuid"] = uuid;
            vars["auth_access_token"] = "0";
            vars["clientid"] = "letoware";
            vars["auth_xuid"] = "0";
            vars["user_type"] = "legacy";
            vars["version_type"] = Convert.ToString(vanilla.ContainsKey("type") ? vanilla["type"] : "release");
            vars["natives_directory"] = natives;
            vars["launcher_name"] = Program.AppName;
            vars["launcher_version"] = Program.Version;
            vars["classpath"] = classpath;
            vars["classpath_separator"] = ";";
            vars["library_directory"] = paths.Libraries;
            vars["resolution_width"] = "1280";
            vars["resolution_height"] = "720";

            var args = new List<string>();
            args.Add("-Xmx" + settings.RamMb + "M");
            args.Add("-Xms" + Math.Min(1024, settings.RamMb) + "M");
            args.Add("-Djava.library.path=" + natives);
            args.Add("-Dminecraft.launcher.brand=" + Program.AppName);
            args.Add("-Dminecraft.launcher.version=" + Program.Version);
            // Tells the client where its configs, auth and friends files live.
            args.Add("-Dletoware.home=" + paths.Root);
            // JVM args carry ${classpath} and ${natives_directory}. Without the
            // substitution the -cp value is the literal placeholder and the JVM
            // cannot find KnotClient, which is exactly the failure this replaces.
            foreach (string raw in CollectArguments(vanilla, "jvm"))
            {
                args.Add(Substitute(raw, vars));
            }
            foreach (string raw in CollectArguments(fabric, "jvm"))
            {
                args.Add(Substitute(raw, vars));
            }

            string mainClass = Convert.ToString(fabric.ContainsKey("mainClass") ? fabric["mainClass"] : vanilla["mainClass"]);
            args.Add(mainClass);

            var gameArgs = new List<string>();
            gameArgs.AddRange(CollectArguments(vanilla, "game"));
            gameArgs.AddRange(CollectArguments(fabric, "game"));
            if (gameArgs.Count == 0 && vanilla.ContainsKey("minecraftArguments"))
            {
                gameArgs.AddRange(Convert.ToString(vanilla["minecraftArguments"]).Split(' '));
            }
            foreach (string raw in gameArgs)
            {
                args.Add(Substitute(raw, vars));
            }

            var info = new ProcessStartInfo(java);
            info.WorkingDirectory = paths.Game;
            info.UseShellExecute = false;
            info.CreateNoWindow = false;
            info.RedirectStandardOutput = false;
            info.Arguments = string.Join(" ", args.Select(Quote).ToArray());

            log.Log("command: " + java);
            return Process.Start(info);
        }

        // ------------------------------------------------------------ java

        private static string EnsureJava(Paths paths, Reporter log)
        {
            string local = Path.Combine(paths.Jre, "bin", "javaw.exe");
            if (File.Exists(local)) return local;

            var candidates = new List<string>();
            string home = Environment.GetEnvironmentVariable("JAVA_HOME");
            // 1.21.11 wants Java 21. A JDK 17 or a bleeding-edge 25 in JAVA_HOME
            // is worse than the 200 MB download, so only 21-qualified paths count.
            if (!string.IsNullOrEmpty(home) && home.IndexOf("21", StringComparison.Ordinal) >= 0)
            {
                candidates.Add(Path.Combine(home, "bin", "javaw.exe"));
            }
            string pf = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles);
            string pf86 = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86);
            foreach (string vendor in new[] { "Eclipse Adoptium", "Java", "Microsoft", "Amazon Corretto", "BellSoft", "Zulu" })
            {
                foreach (string root in new[] { pf, pf86 })
                {
                    string dir = Path.Combine(root, vendor);
                    if (!Directory.Exists(dir)) continue;
                    foreach (string sub in Directory.GetDirectories(dir))
                    {
                        if (sub.IndexOf("21", StringComparison.Ordinal) >= 0)
                        {
                            candidates.Add(Path.Combine(sub, "bin", "javaw.exe"));
                        }
                    }
                }
            }
            foreach (string candidate in candidates)
            {
                if (File.Exists(candidate)) return candidate;
            }

            log.Log("no jdk found - downloading jre 21");
            string zip = Path.Combine(paths.Root, "jre21.zip");
            Download(AdoptiumUrl, zip, "temurin-jre21", log, null);
            log.Step("extracting jre");
            if (Directory.Exists(paths.Jre)) Directory.Delete(paths.Jre, true);
            ZipFile.ExtractToDirectory(zip, paths.Jre);
            File.Delete(zip);

            // Adoptium zips carry a single top level folder; flatten it.
            string[] dirs = Directory.GetDirectories(paths.Jre);
            if (dirs.Length == 1 && !Directory.Exists(Path.Combine(paths.Jre, "bin")))
            {
                string inner = dirs[0];
                foreach (string file in Directory.GetFiles(inner, "*", SearchOption.AllDirectories))
                {
                    string rel = file.Substring(inner.Length + 1);
                    string dest = Path.Combine(paths.Jre, rel);
                    Directory.CreateDirectory(Path.GetDirectoryName(dest));
                    File.Move(file, dest);
                }
                foreach (string dir in Directory.GetDirectories(inner, "*", SearchOption.AllDirectories).OrderByDescending(d => d.Length))
                {
                    Directory.Delete(dir, true);
                }
                Directory.Delete(inner, true);
            }

            if (!File.Exists(local)) throw new InvalidOperationException("jre extraction failed");
            return local;
        }

        // ------------------------------------------------------------ versions

        private static Dictionary<string, object> DownloadVanilla(Paths paths, Reporter log)
        {
            string dir = Path.Combine(paths.Versions, MinecraftVersion);
            Directory.CreateDirectory(dir);
            string file = Path.Combine(dir, MinecraftVersion + ".json");

            var manifest = DownloadJson(ManifestUrl, "version manifest");
            string url = null;
            foreach (object entry in Objects(manifest["versions"]))
            {
                var version = (Dictionary<string, object>)entry;
                if (Convert.ToString(version["id"]) == MinecraftVersion)
                {
                    url = Convert.ToString(version["url"]);
                    break;
                }
            }
            if (url == null) throw new InvalidOperationException("minecraft " + MinecraftVersion + " not in the manifest");

            log.Log("vanilla json " + url);
            Download(url, file, "version.json", log, null);
            return ReadJson(file);
        }

        private static Dictionary<string, object> DownloadFabric(Settings settings, Reporter log)
        {
            string loader = settings.FabricLoader;
            if (string.IsNullOrEmpty(loader))
            {
                var versions = Objects(Parse(DownloadText(FabricLoaderApi, "fabric loader list")));
                if (versions.Count == 0) throw new InvalidOperationException("fabric loader list empty");
                var first = (Dictionary<string, object>)versions[0];
                loader = Convert.ToString(((Dictionary<string, object>)first["loader"])["version"]);
                settings.FabricLoader = loader;
            }
            string profile = string.Format(FabricProfileApi, loader);
            log.Log("fabric loader " + loader);
            return (Dictionary<string, object>)Parse(DownloadText(profile, "fabric profile"));
        }

        private static void DownloadClient(Paths paths, Dictionary<string, object> vanilla, Reporter log)
        {
            var downloads = (Dictionary<string, object>)vanilla["downloads"];
            var client = (Dictionary<string, object>)downloads["client"];
            string target = Path.Combine(paths.Versions, MinecraftVersion, MinecraftVersion + ".jar");
            string url = Convert.ToString(client["url"]);
            if (File.Exists(target) && new FileInfo(target).Length > 1000000) return;
            Download(url, target, "client.jar", log, null);
        }

        private static List<Dictionary<string, object>> MergeLibraries(Dictionary<string, object> vanilla, Dictionary<string, object> fabric)
        {
            var merged = new List<Dictionary<string, object>>();
            if (vanilla.ContainsKey("libraries"))
            {
                foreach (object entry in Objects(vanilla["libraries"])) merged.Add((Dictionary<string, object>)entry);
            }
            if (fabric != null && fabric.ContainsKey("libraries"))
            {
                foreach (object entry in Objects(fabric["libraries"])) merged.Add((Dictionary<string, object>)entry);
            }
            return merged;
        }

        private static void DownloadLibraries(Paths paths, List<Dictionary<string, object>> libraries, Reporter log)
        {
            int index = 0;
            foreach (var library in libraries)
            {
                index++;
                if (!Allowed(library)) continue;
                string path = null;
                string url = null;

                if (library.ContainsKey("downloads"))
                {
                    var downloads = (Dictionary<string, object>)library["downloads"];
                    if (downloads.ContainsKey("artifact") && downloads["artifact"] != null)
                    {
                        var artifact = (Dictionary<string, object>)downloads["artifact"];
                        path = Convert.ToString(artifact["path"]);
                        url = Convert.ToString(artifact["url"]);
                    }
                    if (downloads.ContainsKey("classifiers"))
                    {
                        var classifiers = (Dictionary<string, object>)downloads["classifiers"];
                        string classifier = NativeClassifier(library);
                        if (classifier != null && classifiers.ContainsKey(classifier))
                        {
                            var native = (Dictionary<string, object>)classifiers[classifier];
                            DownloadTo(paths.Libraries, Convert.ToString(native["path"]), Convert.ToString(native["url"]), log);
                        }
                    }
                }
                else if (library.ContainsKey("name"))
                {
                    var maven = MavenPath(Convert.ToString(library["name"]), Convert.ToString(library.ContainsKey("url") ? library["url"] : null));
                    if (maven != null)
                    {
                        path = maven[0];
                        url = maven[1];
                    }
                }

                if (path != null && url != null)
                {
                    DownloadTo(paths.Libraries, path, url, log);
                }
                log.Progress(index, libraries.Count);
            }
        }

        private static void DownloadTo(string root, string relative, string url, Reporter log)
        {
            if (relative == null || url == null) return;
            string target = Path.Combine(root, relative.Replace('/', Path.DirectorySeparatorChar));
            if (File.Exists(target) && new FileInfo(target).Length > 0) return;
            Download(url, target, Path.GetFileName(relative), log, null);
        }

        // ------------------------------------------------------------ assets

        private static string AssetsDir(Paths paths, Dictionary<string, object> vanilla)
        {
            string shared = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".minecraft", "assets");
            var indexInfo = vanilla.ContainsKey("assetIndex") ? (Dictionary<string, object>)vanilla["assetIndex"] : null;
            string indexId = indexInfo == null ? "" : Convert.ToString(indexInfo["id"]);
            if (!string.IsNullOrEmpty(indexId) && File.Exists(Path.Combine(shared, "indexes", indexId + ".json")))
            {
                return shared;
            }
            return paths.Assets;
        }

        private static void DownloadAssets(Paths paths, Dictionary<string, object> vanilla, Reporter log)
        {
            string assetsDir = AssetsDir(paths, vanilla);
            var indexInfo = (Dictionary<string, object>)vanilla["assetIndex"];
            string indexId = Convert.ToString(indexInfo["id"]);
            string indexFile = Path.Combine(assetsDir, "indexes", indexId + ".json");
            Directory.CreateDirectory(Path.GetDirectoryName(indexFile));
            if (!File.Exists(indexFile))
            {
                Download(Convert.ToString(indexInfo["url"]), indexFile, "asset index", log, null);
            }

            var index = ReadJson(indexFile);
            var objects = (Dictionary<string, object>)index["objects"];
            log.Log("assets " + objects.Count + " objects (" + assetsDir + ")");

            var keys = new List<string>(objects.Keys);
            int done = 0;
            int missing = 0;
            object gate = new object();
            Parallel.ForEach(keys, new ParallelOptions { MaxDegreeOfParallelism = 12 }, delegate(string key)
            {
                var entry = (Dictionary<string, object>)objects[key];
                string hash = Convert.ToString(entry["hash"]);
                string sub = hash.Substring(0, 2);
                string target = Path.Combine(assetsDir, "objects", sub, hash);
                long size = Convert.ToInt64(entry["size"]);
                bool needs = !File.Exists(target) || new FileInfo(target).Length != size;
                if (needs)
                {
                    lock (gate) { missing++; }
                    try
                    {
                        Download("https://resources.download.minecraft.net/" + sub + "/" + hash, target, hash.Substring(0, 8), null, null);
                    }
                    catch (Exception ex)
                    {
                        if (log != null) log.Log("asset failed " + hash + ": " + ex.Message);
                    }
                }
                int now = Interlocked.Increment(ref done);
                if (now % 50 == 0 || now == keys.Count) log.Progress(now, keys.Count);
            });
            log.Log("assets ok, fetched " + missing);
        }

        // ------------------------------------------------------------ mods

        private static void DropMods(Paths paths, Reporter log)
        {
            Directory.CreateDirectory(paths.Mods);
            // A jar from a previous build left in the instance would sit next to
            // the fresh one and boot old modules, so stale LetoWare jars go first.
            foreach (string stale in Directory.GetFiles(paths.Mods, "letoware-*.jar"))
            {
                try { File.Delete(stale); }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
            string clientPath = Path.Combine(paths.Mods, Program.ClientJarName);
            // Always replace: the loader ships a matching client and an old jar
            // left in the instance from a previous run would boot old modules.
            using (Stream stream = typeof(Launcher).Assembly.GetManifestResourceStream("letoware.jar"))
            {
                if (stream == null) throw new InvalidOperationException("embedded client missing from the loader");
                using (FileStream file = File.Create(clientPath))
                {
                    stream.CopyTo(file);
                }
            }
            log.Log("client written " + new FileInfo(clientPath).Length + " B");

            bool hasApi = Directory.GetFiles(paths.Mods, "fabric-api*.jar").Length > 0;
            if (!hasApi)
            {
                log.Step("fabric api");
                try
                {
                    var versions = Objects(Parse(DownloadText(FabricApiProject, "fabric api index")));
                    if (versions.Count > 0)
                    {
                        var version = (Dictionary<string, object>)versions[0];
                        var files = Objects(version["files"]);
                        if (files.Count > 0)
                        {
                            var file = (Dictionary<string, object>)files[0];
                            string url = Convert.ToString(file["url"]);
                            string name = Convert.ToString(file["filename"]);
                            Download(url, Path.Combine(paths.Mods, name), name, log, null);
                        }
                    }
                }
                catch (Exception ex)
                {
                    log.Log("fabric api download failed: " + ex.Message + " - the client will not load without it");
                }
            }
        }

        // ------------------------------------------------------------ classpath / natives

        private static string BuildClasspath(Paths paths, Dictionary<string, object> vanilla, Dictionary<string, object> fabric)
        {
            var parts = new List<string>();
            string clientJar = Path.Combine(paths.Versions, MinecraftVersion, MinecraftVersion + ".jar");
            if (File.Exists(clientJar)) parts.Add(clientJar);

            foreach (var library in MergeLibraries(vanilla, fabric))
            {
                if (!Allowed(library)) continue;
                string path = LibraryPath(library);
                if (path == null) continue;
                string full = Path.Combine(paths.Libraries, path.Replace('/', Path.DirectorySeparatorChar));
                if (File.Exists(full)) parts.Add(full);
            }
            return string.Join(";", parts.ToArray());
        }

        private static void ExtractNatives(Paths paths, List<Dictionary<string, object>> libraries, string natives)
        {
            Directory.CreateDirectory(natives);
            foreach (var library in libraries)
            {
                if (!Allowed(library)) continue;
                if (!library.ContainsKey("downloads")) continue;
                var downloads = (Dictionary<string, object>)library["downloads"];

                string full = null;
                if (downloads.ContainsKey("classifiers"))
                {
                    var classifiers = (Dictionary<string, object>)downloads["classifiers"];
                    string classifier = NativeClassifier(library);
                    if (classifier != null && classifiers.ContainsKey(classifier))
                    {
                        full = Convert.ToString(((Dictionary<string, object>)classifiers[classifier])["path"]);
                    }
                }
                else if (downloads.ContainsKey("artifact") && downloads["artifact"] != null)
                {
                    // 1.19+ ships every native as its own library entry, named
                    // group:artifact:version:natives-windows[-arch].
                    string name = library.ContainsKey("name") ? Convert.ToString(library["name"]) : "";
                    if (name.IndexOf(":natives-windows", StringComparison.OrdinalIgnoreCase) >= 0)
                    {
                        full = Convert.ToString(((Dictionary<string, object>)downloads["artifact"])["path"]);
                    }
                }
                if (full == null) continue;
                full = Path.Combine(paths.Libraries, full.Replace('/', Path.DirectorySeparatorChar));
                if (!File.Exists(full)) continue;

                var exclude = new List<string>();
                if (library.ContainsKey("extract"))
                {
                    var extract = (Dictionary<string, object>)library["extract"];
                    if (extract.ContainsKey("exclude"))
                    {
                        foreach (object pattern in Objects(extract["exclude"]))
                        {
                            exclude.Add(Convert.ToString(pattern).Replace('/', Path.DirectorySeparatorChar));
                        }
                    }
                }

                using (var archive = ZipFile.OpenRead(full))
                {
                    foreach (var entry in archive.Entries)
                    {
                        if (string.IsNullOrEmpty(entry.Name)) continue;
                        string rel = entry.FullName.Replace('/', Path.DirectorySeparatorChar);
                        bool skip = exclude.Any(p => rel.StartsWith(p, StringComparison.OrdinalIgnoreCase));
                        if (skip) continue;
                        string target = Path.Combine(natives, rel);
                        Directory.CreateDirectory(Path.GetDirectoryName(target));
                        entry.ExtractToFile(target, true);
                    }
                }
            }
        }

        private static string LibraryPath(Dictionary<string, object> library)
        {
            if (library.ContainsKey("downloads"))
            {
                var downloads = (Dictionary<string, object>)library["downloads"];
                if (downloads.ContainsKey("artifact") && downloads["artifact"] != null)
                {
                    return Convert.ToString(((Dictionary<string, object>)downloads["artifact"])["path"]);
                }
            }
            if (library.ContainsKey("name"))
            {
                var maven = MavenPath(Convert.ToString(library["name"]), Convert.ToString(library.ContainsKey("url") ? library["url"] : null));
                if (maven != null) return maven[0];
            }
            return null;
        }

        /// <summary>group:artifact:version[:classifier] -> relative path + url.</summary>
        private static string[] MavenPath(string name, string baseUrl)
        {
            if (string.IsNullOrEmpty(name)) return null;
            string[] parts = name.Split(':');
            if (parts.Length < 3) return null;
            string group = parts[0].Replace('.', '/');
            string artifact = parts[1];
            string version = parts[2];
            string classifier = parts.Length > 3 ? "-" + parts[3] : "";
            string rel = group + "/" + artifact + "/" + version + "/" + artifact + "-" + version + classifier + ".jar";
            string root = string.IsNullOrEmpty(baseUrl) ? "https://libraries.minecraft.net/" : baseUrl;
            if (!root.EndsWith("/")) root += "/";
            return new[] { rel, root + rel };
        }

        private static string NativeClassifier(Dictionary<string, object> library)
        {
            if (!library.ContainsKey("natives")) return null;
            var natives = (Dictionary<string, object>)library["natives"];
            if (!natives.ContainsKey("windows")) return null;
            return Convert.ToString(natives["windows"]);
        }

        // ------------------------------------------------------------ rules / args

        private static bool Allowed(Dictionary<string, object> library)
        {
            if (!NativeForHost(library)) return false;
            if (!library.ContainsKey("rules")) return true;
            bool allowed = false;
            foreach (object entry in Objects(library["rules"]))
            {
                var rule = (Dictionary<string, object>)entry;
                bool match = RuleMatches(rule);
                if (!match) continue;
                allowed = Convert.ToString(rule["action"]) == "allow";
            }
            return allowed;
        }

        private static bool RuleMatches(Dictionary<string, object> rule)
        {
            // Feature rules are launcher capabilities (demo, quick play, custom
            // resolution). We enable none of them, so a feature rule is a miss -
            // otherwise the game would launch in demo mode or with a stray
            // --quickPlayPath pointing at an unresolved variable.
            if (rule.ContainsKey("features")) return false;
            if (!rule.ContainsKey("os")) return true;
            var os = (Dictionary<string, object>)rule["os"];
            string name = os.ContainsKey("name") ? Convert.ToString(os["name"]) : "";
            if (!string.IsNullOrEmpty(name) && name != "windows") return false;
            if (os.ContainsKey("arch"))
            {
                string arch = Convert.ToString(os["arch"]);
                bool arm64 = RuntimeInformation.ProcessArchitecture == Architecture.Arm64;
                if (arch == "x86" && Environment.Is64BitOperatingSystem) return false;
                if (arch == "arm64" && !arm64) return false;
            }
            return true;
        }

        /// <summary>
        /// Native jars ship one per architecture under rules that all say
        /// "windows". Only the host one may reach the classpath or the natives
        /// folder, otherwise a 64-bit JVM loads an arm64 dll and dies.
        /// </summary>
        private static bool NativeForHost(Dictionary<string, object> library)
        {
            string name = library.ContainsKey("name") ? Convert.ToString(library["name"]) : "";
            if (name.IndexOf(":natives-windows", StringComparison.OrdinalIgnoreCase) < 0) return true;
            bool arm64 = RuntimeInformation.ProcessArchitecture == Architecture.Arm64;
            bool x86 = !Environment.Is64BitOperatingSystem;
            if (arm64) return name.EndsWith("natives-windows-arm64", StringComparison.OrdinalIgnoreCase);
            if (x86) return name.EndsWith("natives-windows-x86", StringComparison.OrdinalIgnoreCase);
            return !name.EndsWith("-arm64", StringComparison.OrdinalIgnoreCase)
                && !name.EndsWith("-x86", StringComparison.OrdinalIgnoreCase);
        }

        private static List<string> CollectArguments(Dictionary<string, object> version, string group)
        {
            var result = new List<string>();
            if (version == null || !version.ContainsKey("arguments")) return result;
            var arguments = (Dictionary<string, object>)version["arguments"];
            if (!arguments.ContainsKey(group)) return result;
            foreach (object entry in Objects(arguments[group]))
            {
                if (entry is string)
                {
                    result.Add((string)entry);
                }
                else if (entry is Dictionary<string, object>)
                {
                    var conditional = (Dictionary<string, object>)entry;
                    if (Allowed(conditional) && conditional.ContainsKey("value"))
                    {
                        object value = conditional["value"];
                        if (value is string)
                        {
                            result.Add((string)value);
                        }
                        else
                        {
                            foreach (object item in Objects(value)) result.Add(Convert.ToString(item));
                        }
                    }
                }
            }
            return result;
        }

        private static string Substitute(string raw, Dictionary<string, string> vars)
        {
            if (raw == null) return "";
            string result = raw;
            foreach (var pair in vars)
            {
                result = result.Replace("${" + pair.Key + "}", pair.Value);
            }
            return result;
        }

        private static string Quote(string value)
        {
            if (value.IndexOf(' ') < 0) return value;
            return "\"" + value + "\"";
        }

        /// <summary>
        /// Last lines of the instance log. The game keeps latest.log open for
        /// writing, so a plain ReadAllLines throws; this opens with share mode.
        /// </summary>
        public static List<string> TailLog(Paths paths, int count)
        {
            var lines = new List<string>();
            string path = Path.Combine(paths.Game, "logs", "latest.log");
            if (!File.Exists(path))
            {
                return lines;
            }
            try
            {
                using (var stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
                using (var reader = new StreamReader(stream, Encoding.UTF8))
                {
                    string line;
                    while ((line = reader.ReadLine()) != null)
                    {
                        lines.Add(line);
                    }
                }
            }
            catch (Exception)
            {
                return lines;
            }
            if (lines.Count > count)
            {
                lines.RemoveRange(0, lines.Count - count);
            }
            return lines;
        }

        // ------------------------------------------------------------ http

        private static WebClient Client()
        {
            var client = new WebClient();
            client.Headers.Add("User-Agent", Program.AppName + "Loader/" + Program.Version + " (contact: local)");
            client.Encoding = Encoding.UTF8;
            return client;
        }

        private static void Download(string url, string target, string label, Reporter log, Dictionary<string, string> unused)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(target));
            string temp = target + ".part";
            for (int attempt = 0; attempt < 3; attempt++)
            {
                try
                {
                    using (var client = Client())
                    {
                        client.DownloadFile(url, temp);
                    }
                    if (File.Exists(target)) File.Delete(target);
                    File.Move(temp, target);
                    return;
                }
                catch (Exception ex)
                {
                    if (attempt == 2) throw new IOException(label + ": " + ex.Message);
                    Thread.Sleep(400 * (attempt + 1));
                }
                finally
                {
                    if (File.Exists(temp))
                    {
                        try { File.Delete(temp); } catch { }
                    }
                }
            }
        }

        private static string DownloadText(string url, string label)
        {
            using (var client = Client())
            {
                return client.DownloadString(url);
            }
        }

        // JavaScriptSerializer hands arrays back as object[], not List<object>.
        private static List<object> Objects(object value)
        {
            if (value == null) return new List<object>();
            var list = value as List<object>;
            if (list != null) return list;
            var array = value as object[];
            if (array != null) return new List<object>(array);
            var enumerable = value as System.Collections.IEnumerable;
            if (enumerable == null) return new List<object>();
            var result = new List<object>();
            foreach (object item in enumerable) result.Add(item);
            return result;
        }
        private static Dictionary<string, object> DownloadJson(string url, string label)
        {
            return (Dictionary<string, object>)Parse(DownloadText(url, label));
        }

        private static Dictionary<string, object> ReadJson(string file)
        {
            if (!File.Exists(file)) return null;
            return (Dictionary<string, object>)Parse(File.ReadAllText(file));
        }

        private static object Parse(string json)
        {
            return Json.DeserializeObject(json);
        }

        // ------------------------------------------------------------ misc

        private static string OfflineUuid(string nick)
        {
            byte[] data = Encoding.UTF8.GetBytes("OfflinePlayer:" + nick);
            byte[] hash;
            using (var md5 = MD5.Create())
            {
                hash = md5.ComputeHash(data);
            }
            hash[6] = (byte)((hash[6] & 0x0F) | 0x30);
            hash[8] = (byte)((hash[8] & 0x3F) | 0x80);
            string hex = BitConverter.ToString(hash).Replace("-", "").ToLowerInvariant();
            return hex.Substring(0, 8) + "-" + hex.Substring(8, 4) + "-" + hex.Substring(12, 4) + "-"
                + hex.Substring(16, 4) + "-" + hex.Substring(20, 12);
        }
    }
}
