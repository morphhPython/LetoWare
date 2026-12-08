// LetoWare Loader - single file, .NET Framework 4.8, no external dependencies.
//
// Liquid-glass shell: the window is a layered surface with per-pixel alpha, so
// the desktop shows through a smoked, slowly drifting tint and every panel is a
// translucent sheet with its own bevel. All painting goes into one reusable
// 32bpp bitmap that is pushed via UpdateLayeredWindow; there is not a single
// child control, which is what keeps the buttons, slider and console identical
// to the in-game UI instead of looking like stock Windows widgets.
//
// Install layout (%APPDATA%\.minecraft):
//   LetoWare\game\     instance (mods, logs, saves, options.txt)
//   LetoWare\configs\  client configs, auth.txt, friends.txt
//   LetoWare\jre\      private Java 21 runtime
//   LetoWare\natives\  extracted natives
//   libraries\, assets\, versions\ are shared with the normal tree.
//
// Built with csc.exe (C# 5): no interpolation, no ?., no nameof.

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Drawing.Text;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

namespace LetoWare.Loader
{
    internal static class Program
    {
        internal const string AppName = "LetoWare";
        internal const string GameVersion = "1.21.11";
        private const string ClientResource = "letoware.jar";

        // Read from the embedded client instead of a hand-edited constant, so the
        // header, the mod file name and the Fabric profile can never disagree.
        internal static readonly string Version = ReadEmbeddedVersion();
        internal static readonly string ClientJarName = "letoware-" + Version + ".jar";

        [STAThread]
        private static void Main()
        {
            ServicePointManager.SecurityProtocol = (SecurityProtocolType)3072; // TLS 1.2
            Dpi.TryEnable();
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            // A winexe that dies during construction dies silently; this at least
            // leaves the reason on screen and in the loader log.
            AppDomain.CurrentDomain.UnhandledException += delegate(object sender, UnhandledExceptionEventArgs args)
            {
                Exception error = args.ExceptionObject as Exception;
                MessageBox.Show(error == null ? "unknown error" : error.ToString(), "LetoWare loader");
            };
            Application.Run(new LoaderForm());
        }

        private static string ReadEmbeddedVersion()
        {
            try
            {
                using (Stream stream = typeof(Program).Assembly.GetManifestResourceStream(ClientResource))
                {
                    if (stream == null) return "unknown";
                    using (ZipArchive archive = new ZipArchive(stream, ZipArchiveMode.Read))
                    {
                        ZipArchiveEntry entry = archive.GetEntry("fabric.mod.json");
                        if (entry == null) return "unknown";
                        using (StreamReader reader = new StreamReader(entry.Open(), Encoding.UTF8))
                        {
                            return ParseVersion(reader.ReadToEnd());
                        }
                    }
                }
            }
            catch
            {
                return "unknown";
            }
        }

        private static string ParseVersion(string json)
        {
            int key = json.IndexOf("\"version\"", StringComparison.Ordinal);
            if (key < 0) return "unknown";
            int colon = json.IndexOf(':', key);
            if (colon < 0) return "unknown";
            int start = json.IndexOf('"', colon + 1);
            if (start < 0) return "unknown";
            int end = json.IndexOf('"', start + 1);
            if (end < 0) return "unknown";
            return json.Substring(start + 1, end - start - 1);
        }
    }

    /// <summary>
    /// Per-monitor DPI awareness. Without it Windows bitmap-stretches the whole
    /// shell on scaled displays and every glyph goes soft; with it the canvas is
    /// allocated at device resolution and painted through a scale transform.
    /// </summary>
    internal static class Dpi
    {
        [DllImport("user32.dll")]
        private static extern bool SetProcessDPIAware();

        [DllImport("shcore.dll")]
        private static extern int SetProcessDpiAwareness(int value);

        public static void TryEnable()
        {
            try
            {
                if (SetProcessDpiAwareness(2) == 0)
                {
                    return;
                }
            }
            catch
            {
                // shcore is missing before Windows 8.1; fall through.
            }
            try
            {
                SetProcessDPIAware();
            }
            catch
            {
            }
        }

        public static float Scale()
        {
            try
            {
                using (Graphics g = Graphics.FromHwnd(IntPtr.Zero))
                {
                    return g.DpiX / 96f;
                }
            }
            catch
            {
                return 1f;
            }
        }
    }

    internal sealed class Paths
    {
        public readonly string Minecraft;
        public readonly string Root;
        public readonly string Game;
        public readonly string Libraries;
        public readonly string Assets;
        public readonly string Versions;
        public readonly string Mods;
        public readonly string Natives;
        public readonly string Jre;
        public readonly string Configs;
        public readonly string Config;

        public Paths(string minecraftRoot)
        {
            Minecraft = string.IsNullOrEmpty(minecraftRoot) ? DefaultMinecraft() : Normalize(minecraftRoot);
            Root = Path.Combine(Minecraft, "LetoWare");
            Game = Path.Combine(Root, "game");
            Libraries = Path.Combine(Minecraft, "libraries");
            Assets = Path.Combine(Minecraft, "assets");
            Versions = Path.Combine(Minecraft, "versions");
            Mods = Path.Combine(Game, "mods");
            Natives = Path.Combine(Root, "natives");
            Jre = Path.Combine(Root, "jre");
            Configs = Path.Combine(Root, "configs");
            Config = Path.Combine(Root, "settings.json");
        }

        public static string DefaultMinecraft()
        {
            return Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".minecraft");
        }

        /// <summary>
        /// Accepts either the .minecraft folder itself or any parent that holds
        /// one, so the user can point at a launcher install, a portable copy, or
        /// an empty folder they want a fresh instance created in.
        /// </summary>
        public static string Normalize(string picked)
        {
            if (string.IsNullOrWhiteSpace(picked))
            {
                return DefaultMinecraft();
            }
            string trimmed = picked.Trim().TrimEnd('\\', '/');
            if (trimmed.Length == 0)
            {
                return DefaultMinecraft();
            }
            if (string.Equals(Path.GetFileName(trimmed), ".minecraft", StringComparison.OrdinalIgnoreCase))
            {
                return trimmed;
            }
            return Path.Combine(trimmed, ".minecraft");
        }

        public void Ensure()
        {
            string[] dirs = { Minecraft, Root, Game, Libraries, Assets, Versions, Mods, Natives, Configs,
                              Path.Combine(Game, "logs"), Path.Combine(Game, "screenshots") };
            for (int i = 0; i < dirs.Length; i++)
            {
                Directory.CreateDirectory(dirs[i]);
            }
        }
    }

    internal sealed class Settings
    {
        public string Nick = "Player";
        public int RamMb = 4096;
        public bool KeepOpen = true;
        // Empty means the stock %APPDATA%\.minecraft tree; anything else is the
        // folder the user picked in the loader.
        public string Minecraft = "";
        // Pinned after the first resolve so an upstream loader bump cannot break
        // an install that already downloaded its profile.
        public string FabricLoader = "";

        public static Settings Load(string path)
        {
            try
            {
                if (File.Exists(path))
                {
                    var json = new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(File.ReadAllText(path));
                    var s = new Settings();
                    object v;
                    if (json.TryGetValue("nick", out v) && v != null) s.Nick = Convert.ToString(v);
                    if (json.TryGetValue("ram", out v) && v != null) s.RamMb = Convert.ToInt32(v);
                    if (json.TryGetValue("keepOpen", out v) && v != null) s.KeepOpen = Convert.ToBoolean(v);
                    if (json.TryGetValue("minecraft", out v) && v != null) s.Minecraft = Convert.ToString(v);
                    if (json.TryGetValue("fabricLoader", out v) && v != null) s.FabricLoader = Convert.ToString(v);
                    return s;
                }
            }
            catch
            {
                // A corrupt config must never block a launch; defaults are fine.
            }
            return new Settings();
        }

        public void Save(string path)
        {
            var map = new Dictionary<string, object>();
            map["nick"] = Nick;
            map["ram"] = RamMb;
            map["keepOpen"] = KeepOpen;
            map["minecraft"] = Minecraft;
            map["fabricLoader"] = FabricLoader;
            Directory.CreateDirectory(Path.GetDirectoryName(path));
            File.WriteAllText(path, new JavaScriptSerializer().Serialize(map));
        }
    }

    /// <summary>
    /// Loader state lives outside the game tree: picking a different Minecraft
    /// folder must not strand the settings that remember that choice.
    /// </summary>
    internal static class Boot
    {
        public static string Dir
        {
            get
            {
                return Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "LetoWare");
            }
        }

        public static string SettingsPath
        {
            get { return Path.Combine(Dir, "settings.json"); }
        }
    }

    /// <summary>Thread safe log/progress sink for the install pipeline.</summary>
    internal sealed class Reporter
    {
        private readonly LoaderForm form;
        public Reporter(LoaderForm form) { this.form = form; }
        public void Log(string line) { form.AppendLog(line); }
        public void Step(string line) { form.SetStatus(line); }
        public void Progress(int done, int total) { form.SetProgress(done, total); }
    }

    internal sealed class LoaderForm : Form
    {
        private const int W = 800;
        private const int H = 512;

        // ---------------------------------------------------------------- win32

        private const int WS_EX_LAYERED = 0x00080000;
        private const int CS_DROPSHADOW = 0x00020000;
        private const int ULW_ALPHA = 0x00000002;
        private const byte AC_SRC_OVER = 0x00;
        private const byte AC_SRC_ALPHA = 0x01;

        [StructLayout(LayoutKind.Sequential)]
        private struct POINT { public int X; public int Y; public POINT(int x, int y) { X = x; Y = y; } }

        [StructLayout(LayoutKind.Sequential)]
        private struct SIZE { public int Width; public int Height; public SIZE(int w, int h) { Width = w; Height = h; } }

        [StructLayout(LayoutKind.Sequential, Pack = 1)]
        private struct BLENDFUNCTION
        {
            public byte BlendOp;
            public byte BlendFlags;
            public byte SourceConstantAlpha;
            public byte AlphaFormat;
        }

        [DllImport("user32.dll", SetLastError = true)]
        private static extern bool UpdateLayeredWindow(IntPtr hwnd, IntPtr hdcDst, ref POINT pptDst, ref SIZE psize,
            IntPtr hdcSrc, ref POINT pptSrc, int crKey, ref BLENDFUNCTION pblend, int dwFlags);

        [DllImport("user32.dll")]
        private static extern IntPtr GetDC(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern int ReleaseDC(IntPtr hWnd, IntPtr hDC);

        [DllImport("gdi32.dll")]
        private static extern IntPtr CreateCompatibleDC(IntPtr hdc);

        [DllImport("gdi32.dll")]
        private static extern bool DeleteDC(IntPtr hdc);

        [DllImport("gdi32.dll")]
        private static extern IntPtr SelectObject(IntPtr hdc, IntPtr obj);

        [DllImport("gdi32.dll")]
        private static extern bool DeleteObject(IntPtr obj);

        // Windows 10/11 acrylic. When it takes, the desktop behind the shell is
        // blurred by the compositor and our own paint can stay light; when it
        // does not (older builds, remote sessions, VMs) the shell paints itself
        // nearly solid so nothing behind it bleeds through the text.
        private const int WCA_ACCENT_POLICY = 19;

        [StructLayout(LayoutKind.Sequential)]
        private struct AccentPolicy
        {
            public int AccentState;
            public int AccentFlags;
            public int GradientColor;
            public int AnimationId;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct WindowCompositionAttributeData
        {
            public int Attribute;
            public IntPtr Data;
            public int SizeOfData;
        }

        [DllImport("user32.dll")]
        private static extern int SetWindowCompositionAttribute(IntPtr hwnd, ref WindowCompositionAttributeData data);

        private bool acrylic;

        private void EnableAcrylic(IntPtr hwnd)
        {
            try
            {
                var policy = new AccentPolicy();
                policy.AccentState = 4; // ACCENT_ENABLE_ACRYLICBLURBEHIND
                policy.AccentFlags = 2;
                policy.GradientColor = unchecked((int)0xAC101A14); // AABBGGRR
                int size = Marshal.SizeOf(typeof(AccentPolicy));
                IntPtr memory = Marshal.AllocHGlobal(size);
                try
                {
                    Marshal.StructureToPtr(policy, memory, false);
                    var data = new WindowCompositionAttributeData();
                    data.Attribute = WCA_ACCENT_POLICY;
                    data.Data = memory;
                    data.SizeOfData = size;
                    acrylic = SetWindowCompositionAttribute(hwnd, ref data) != 0;
                }
                finally
                {
                    Marshal.FreeHGlobal(memory);
                }
            }
            catch
            {
                acrylic = false;
            }

            if (acrylic)
            {
                shellAlpha = 218;
                sheetTopAlpha = 198;
                sheetBottomAlpha = 188;
                wellAlpha = 186;
            }
        }

        // ---------------------------------------------------------------- palette

        private static readonly Color Accent = Color.FromArgb(96, 224, 146);
        private static readonly Color AccentDeep = Color.FromArgb(26, 116, 74);
        private static readonly Color TextMain = Color.FromArgb(236, 245, 238);
        private static readonly Color TextDim = Color.FromArgb(156, 176, 162);
        private static readonly Color TextFaint = Color.FromArgb(104, 124, 110);
        private static readonly Color Ink = Color.FromArgb(6, 11, 8);
        private Color GlassEdge = Color.FromArgb(72, 150, 220, 176);
        private static readonly Color GlassFill = Color.FromArgb(126, 15, 24, 18);

        private static readonly Font FTitle = new Font("Segoe UI Semibold", 15f, FontStyle.Bold);
        private static readonly Font FSmall = new Font("Segoe UI", 7.5f, FontStyle.Bold);
        private static readonly Font FBody = new Font("Segoe UI", 9f);
        private static readonly Font FBodyDim = new Font("Segoe UI", 8.5f);
        private static readonly Font FInput = new Font("Segoe UI", 11f);
        private static readonly Font FButton = new Font("Segoe UI Semibold", 11.5f, FontStyle.Bold);
        private static readonly Font FSmallButton = new Font("Segoe UI Semibold", 8.75f, FontStyle.Bold);
        private static readonly Font FMono = new Font("Consolas", 8.25f);
        private static readonly Font FMonoSmall = new Font("Consolas", 7.5f);

        // ---------------------------------------------------------------- state

        private Paths paths;
        private readonly Settings settings;
        private readonly List<string> log = new List<string>();
        private readonly float dpi;

        private readonly Bitmap canvas;
        private readonly Timer tick = new Timer();

        private const int CardX = 24;
        private const int CardY = 78;
        private const int CardW = 320;
        private const int CardH = 410;

        // Left panel rects live in card-local space: the same rectangle paints
        // after TranslateTransform and hit-tests through InCard(). Painting and
        // clicking cannot drift apart this way.
        private readonly Rectangle launchRect = new Rectangle(20, 222, 280, 56);
        private readonly Rectangle folderRect = new Rectangle(20, 288, 280, 36);
        private readonly Rectangle closeRect = new Rectangle(W - 46, 16, 28, 28);
        private readonly Rectangle minRect = new Rectangle(W - 80, 16, 28, 28);
        private readonly Rectangle sliderRect = new Rectangle(20, 164, 280, 22);
        private readonly Rectangle checkRect = new Rectangle(20, 196, 18, 18);
        private readonly Rectangle checkRow = new Rectangle(20, 194, 280, 22);
        private readonly Rectangle nickRect = new Rectangle(20, 34, 280, 38);
        private readonly Rectangle mcRect = new Rectangle(20, 100, 280, 34);
        private readonly Rectangle changeRect = new Rectangle(212, 104, 88, 26);

        private string nick;
        private bool nickFocused;
        private float caretTimer;

        private float hoverLaunch;
        private float hoverFolder;
        private float hoverClose;
        private float hoverMin;
        private float hoverSlider;
        private float hoverCheck;
        private float hoverChange;
        private float pressLaunch;

        private bool draggingRam;
        private bool draggingWindow;
        private Point dragOffset;
        private bool busy;

        private string status = "ready";
        private int progress;
        private double ramFraction;
        private float time;

        // Alpha budget. With acrylic the compositor blurs the desktop for us, so
        // every sheet can stay light. Without it the sheets must carry their own
        // weight or desktop text reads straight through the labels.
        private int shellAlpha = 244;
        private int sheetTopAlpha = 232;
        private int sheetBottomAlpha = 224;
        private int wellAlpha = 228;

        public LoaderForm()
        {
            settings = Settings.Load(Boot.SettingsPath);
            paths = new Paths(settings.Minecraft);
            paths.Ensure();
            ramFraction = RamToFraction(settings.RamMb);
            nick = string.IsNullOrWhiteSpace(settings.Nick) ? "Player" : settings.Nick;

            dpi = Dpi.Scale();
            if (dpi < 1f) dpi = 1f;
            canvas = new Bitmap((int)Math.Round(W * dpi), (int)Math.Round(H * dpi), PixelFormat.Format32bppArgb);

            Text = Program.AppName + " " + Program.Version;
            ClientSize = new Size(canvas.Width, canvas.Height);
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Color.Black;
            ShowInTaskbar = true;
            KeyPreview = true;
            DoubleBuffered = true;

            AppendLog("loader ready  -  " + Program.AppName + " " + Program.Version);
            AppendLog("instance  " + paths.Game);
            AppendLog("configs   " + paths.Configs);

            tick.Interval = 33;
            tick.Tick += delegate
            {
                time += 0.033f;
                Animate();
                Render();
            };
            tick.Start();
            Shown += delegate
            {
                EnableAcrylic(Handle);
                AppendLog(acrylic ? "glass: acrylic + dpi " + dpi.ToString("0.0") + "x"
                                  : "glass: solid fallback + dpi " + dpi.ToString("0.0") + "x");
                Render();
            };
        }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                cp.ExStyle |= WS_EX_LAYERED;
                cp.ClassStyle |= CS_DROPSHADOW;
                return cp;
            }
        }

        // ---------------------------------------------------------------- animation

        private void Animate()
        {
            bool moving = false;
            moving |= Ease(ref hoverLaunch, CursorInside(InCard(launchRect)) ? 1f : 0f);
            moving |= Ease(ref hoverFolder, CursorInside(InCard(folderRect)) ? 1f : 0f);
            moving |= Ease(ref hoverClose, CursorInside(closeRect) ? 1f : 0f);
            moving |= Ease(ref hoverMin, CursorInside(minRect) ? 1f : 0f);
            moving |= Ease(ref hoverSlider, CursorInside(InCard(sliderRect)) ? 1f : 0f);
            moving |= Ease(ref hoverCheck, CursorInside(InCard(checkRow)) ? 1f : 0f);
            moving |= Ease(ref hoverChange, CursorInside(InCard(changeRect)) ? 1f : 0f);
            moving |= Ease(ref pressLaunch, draggingWindow ? 0f : 0f);

            caretTimer += 0.033f;
            if (nickFocused && caretTimer > 1.2f)
            {
                caretTimer = 0f;
                moving = true;
            }
            // The drifting tint keeps a slow repaint going; hover easing needs it too.
            if (!moving)
            {
                time += 0f;
            }
        }

        private static bool Ease(ref float value, float target)
        {
            float delta = target - value;
            if (Math.Abs(delta) < 0.01f)
            {
                if (value == target)
                {
                    return false;
                }
                value = target;
                return true;
            }
            value += delta * 0.22f;
            return true;
        }

        private bool CursorInside(Rectangle rect)
        {
            Point p = ToLogical(PointToClient(Cursor.Position));
            return rect.Contains(p);
        }

        /// <summary>Mouse events arrive in device pixels; every rect is logical units.</summary>
        private Point ToLogical(Point p)
        {
            if (dpi <= 1.0001f)
            {
                return p;
            }
            return new Point((int)(p.X / dpi), (int)(p.Y / dpi));
        }

        private static Rectangle InCard(Rectangle local)
        {
            return new Rectangle(CardX + local.X, CardY + local.Y, local.Width, local.Height);
        }

        // ---------------------------------------------------------------- rendering

        private void Render()
        {
            using (Graphics g = Graphics.FromImage(canvas))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
                g.CompositingQuality = CompositingQuality.HighQuality;
                g.Clear(Color.Transparent);
                g.ScaleTransform(dpi, dpi);

                DrawGlass(g);
                DrawHeader(g);
                DrawLeftCard(g);
                DrawRightCard(g);
                DrawFrame(g);
            }
            Push();
        }

        private void Push()
        {
            IntPtr screenDc = GetDC(IntPtr.Zero);
            IntPtr memDc = CreateCompatibleDC(screenDc);
            IntPtr hBitmap = IntPtr.Zero;
            IntPtr oldBitmap = IntPtr.Zero;
            try
            {
                hBitmap = canvas.GetHbitmap(Color.FromArgb(0));
                oldBitmap = SelectObject(memDc, hBitmap);

                SIZE size = new SIZE(canvas.Width, canvas.Height);
                POINT src = new POINT(0, 0);
                POINT dst = new POINT(Left, Top);
                BLENDFUNCTION blend = new BLENDFUNCTION();
                blend.BlendOp = AC_SRC_OVER;
                blend.SourceConstantAlpha = 255;
                blend.AlphaFormat = AC_SRC_ALPHA;

                UpdateLayeredWindow(Handle, screenDc, ref dst, ref size, memDc, ref src, 0, ref blend, ULW_ALPHA);
            }
            finally
            {
                if (hBitmap != IntPtr.Zero)
                {
                    SelectObject(memDc, oldBitmap);
                    DeleteObject(hBitmap);
                }
                DeleteDC(memDc);
                ReleaseDC(IntPtr.Zero, screenDc);
            }
        }

        /// <summary>Smoked glass base with three slow colour blooms drifting behind the sheets.</summary>
        private void DrawGlass(Graphics g)
        {
            using (GraphicsPath shell = RoundPath(new Rectangle(0, 0, W, H), 18))
            {
                using (var brush = new SolidBrush(Color.FromArgb(shellAlpha, 8, 13, 10)))
                {
                    g.FillPath(brush, shell);
                }

                Region old = g.Clip;
                g.SetClip(shell);

                Bloom(g, W * 0.24f + (float)Math.Sin(time * 0.35) * 46f,
                         H * 0.30f + (float)Math.Cos(time * 0.28) * 34f, 330,
                         Color.FromArgb(78, 40, 190, 120));
                Bloom(g, W * 0.78f + (float)Math.Cos(time * 0.24) * 52f,
                         H * 0.24f + (float)Math.Sin(time * 0.31) * 40f, 300,
                         Color.FromArgb(56, 30, 140, 150));
                Bloom(g, W * 0.55f + (float)Math.Sin(time * 0.18 + 1.4f) * 70f,
                         H * 0.92f + (float)Math.Cos(time * 0.22) * 26f, 360,
                         Color.FromArgb(40, 16, 96, 70));

                g.Clip = old;
            }

            // Top edge highlight instead of a wide sheen: a full-width gradient
            // lifts the header off its own title on dark wallpapers.
            using (var pen = new Pen(Color.FromArgb(38, 255, 255, 255), 1.2f))
            using (GraphicsPath shell = RoundPath(new Rectangle(1, 1, W - 2, H - 2), 17))
            {
                g.DrawPath(pen, shell);
            }
        }

        private void Bloom(Graphics g, float cx, float cy, int diameter, Color color)
        {
            var rect = new RectangleF(cx - diameter / 2f, cy - diameter / 2f, diameter, diameter);
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(rect);
                using (var brush = new PathGradientBrush(path))
                {
                    brush.CenterColor = color;
                    brush.SurroundColors = new[] { Color.FromArgb(0, color) };
                    brush.FocusScales = new PointF(0.25f, 0.25f);
                    g.FillPath(brush, path);
                }
            }
        }

        private void DrawFrame(Graphics g)
        {
            using (GraphicsPath shell = RoundPath(new Rectangle(0, 0, W, H), 18))
            {
                using (var pen = new Pen(Color.FromArgb(64, 160, 226, 184)))
                {
                    g.DrawPath(pen, shell);
                }
                using (var pen = new Pen(Color.FromArgb(26, 255, 255, 255)))
                {
                    using (GraphicsPath inner = RoundPath(new Rectangle(1, 1, W - 2, H - 2), 17))
                    {
                        g.DrawPath(pen, inner);
                    }
                }
            }
        }

        private void DrawHeader(Graphics g)
        {
            Rectangle mark = new Rectangle(24, 16, 34, 34);
            using (var brush = new LinearGradientBrush(mark, Color.FromArgb(150, 240, 190), AccentDeep, 45f))
            {
                FillRound(g, mark, 11, brush);
            }
            using (var pen = new Pen(Color.FromArgb(70, 255, 255, 255)))
            {
                DrawRound(g, new Rectangle(mark.X + 1, mark.Y + 1, mark.Width - 2, mark.Height - 2), 10, pen);
            }
            DrawCentered(g, "L", mark, 16f, Ink);

            Draw(g, "LETOWARE", 70, 11, FTitle, TextMain);
            Draw(g, "MINECRAFT " + Program.GameVersion + "     FABRIC     V" + Program.Version,
                 71, 35, FSmall, TextFaint);

            GlyphButton(g, minRect, hoverMin, false);
            GlyphButton(g, closeRect, hoverClose, true);
            using (var pen = new Pen(Color.FromArgb(210, 190, 208, 196), 1.4f))
            {
                int cy = minRect.Y + minRect.Height / 2;
                g.DrawLine(pen, minRect.X + 9, cy, minRect.X + 19, cy);
            }
            using (var pen = new Pen(Color.FromArgb(210, 255, 130, 120), 1.5f))
            {
                g.DrawLine(pen, closeRect.X + 10, closeRect.Y + 10, closeRect.X + 18, closeRect.Y + 18);
                g.DrawLine(pen, closeRect.X + 18, closeRect.Y + 10, closeRect.X + 10, closeRect.Y + 18);
            }

            using (var pen = new Pen(Color.FromArgb(34, 180, 230, 196)))
            {
                g.DrawLine(pen, 24, 62, W - 24, 62);
            }
        }

        private void GlyphButton(Graphics g, Rectangle rect, float hover, bool danger)
        {
            if (hover <= 0.01f)
            {
                return;
            }
            Color fill = danger
                ? Color.FromArgb((int)(70 * hover), 96, 34, 32)
                : Color.FromArgb((int)(56 * hover), 60, 110, 78);
            using (var brush = new SolidBrush(fill))
            {
                FillRound(g, rect, 8, brush);
            }
        }

        /// <summary>Picked Minecraft folder with a change button clipped inside the well.</summary>
        private void DrawMinecraftRow(Graphics g)
        {
            Rectangle row = mcRect;
            using (var path = RoundPath(row, 9))
            {
                using (var brush = new SolidBrush(Color.FromArgb(wellAlpha, 6, 12, 8)))
                {
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(Color.FromArgb(48, 150, 210, 172)))
                {
                    g.DrawPath(pen, path);
                }
            }

            int textWidth = row.Width - changeRect.Width - 26;
            Draw(g, Trim(g, paths.Minecraft, FMonoSmall, textWidth),
                 row.X + 10, row.Y + 12, FMonoSmall, TextDim);

            using (var path = RoundPath(changeRect, 8))
            {
                using (var brush = new SolidBrush(Color.FromArgb((int)(80 + 70 * hoverChange), 34, 62, 46)))
                {
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(Color.FromArgb((int)(70 + 130 * hoverChange), AccentDeep)))
                {
                    g.DrawPath(pen, path);
                }
            }
            DrawCentered(g, "CHANGE", changeRect, 8f, hoverChange > 0.5f ? TextMain : TextDim);
        }

        /// <summary>
        /// Folder picker. Accepts .minecraft itself or a parent that holds one;
        /// the settings file lives in %APPDATA%\LetoWare so the choice survives
        /// pointing at a different root.
        /// </summary>
        private void PickMinecraftFolder()
        {
            using (var dialog = new FolderBrowserDialog())
            {
                dialog.Description = "Pick your Minecraft folder (.minecraft) or a folder to install into";
                dialog.SelectedPath = paths.Minecraft;
                dialog.ShowNewFolderButton = true;
                if (dialog.ShowDialog(this) != DialogResult.OK)
                {
                    return;
                }

                string picked = Paths.Normalize(dialog.SelectedPath);
                try
                {
                    var next = new Paths(picked);
                    next.Ensure();
                    paths = next;
                }
                catch (Exception ex)
                {
                    AppendLog("cannot use that folder: " + ex.Message);
                    return;
                }

                settings.Minecraft = paths.Minecraft;
                SaveSettings();
                progress = 0;
                status = "ready";
                AppendLog("minecraft folder  " + paths.Minecraft);
                AppendLog("instance  " + paths.Game);
                Render();
            }
        }

        private void DrawLeftCard(Graphics g)
        {
            Rectangle card = new Rectangle(CardX, CardY, CardW, CardH);
            Sheet(g, card);

            GraphicsState state = g.Save();
            g.TranslateTransform(card.X, card.Y);

            Draw(g, "NICKNAME", 20, 16, FSmall, TextFaint);

            Rectangle frame = nickRect;
            Well(g, frame, nickFocused);

            string shown = nick.Length == 0 ? "Player" : nick;
            Draw(g, shown, frame.X + 12, frame.Y + 10, FInput, nick.Length == 0 ? TextFaint : TextMain);
            if (nickFocused)
            {
                // caret blinks at ~1 Hz; measured off the rendered text so it
                // always sits flush against the last glyph
                float cw = Measure(g, shown, FInput);
                if ((int)(caretTimer * 2f) % 2 == 0)
                {
                    using (var pen = new Pen(Accent, 1.6f))
                    {
                        g.DrawLine(pen, frame.X + 13 + cw, frame.Y + 9, frame.X + 13 + cw, frame.Y + 28);
                    }
                }
            }

            Draw(g, "MINECRAFT FOLDER", 20, 80, FSmall, TextFaint);
            DrawMinecraftRow(g);

            Draw(g, "MEMORY", 20, 144, FSmall, TextFaint);
            DrawRight(g, RamMb() + " MB", 20, 142, 280, FBody, TextDim);

            DrawSlider(g);
            DrawCheck(g);
            DrawLaunch(g);
            DrawFolder(g);

            Pills(g, 332);

            using (var font = new Font("Segoe UI", 7.5f))
            using (var brush = new SolidBrush(TextFaint))
            {
                g.DrawString(
                    "First run fetches Java, Minecraft " + Program.GameVersion +
                    " and Fabric, then installs the client.",
                    font, brush, new RectangleF(20, 356, 280, 34));
            }

            g.Restore(state);
        }

        /// <summary>Small spec chips under the folder button, so the panel ends on information.</summary>
        private void Pills(Graphics g, int y)
        {
            string[] labels = { "FABRIC", "JAVA 21", "1.21.11" };
            int x = 20;
            using (var font = new Font("Segoe UI Semibold", 7.5f, FontStyle.Bold))
            {
                for (int i = 0; i < labels.Length; i++)
                {
                    float width = g.MeasureString(labels[i], font).Width + 18;
                    var pill = new Rectangle(x, y, (int)width, 22);
                    using (var path = RoundPath(pill, 11))
                    {
                        using (var brush = new SolidBrush(Color.FromArgb(120, 18, 40, 28)))
                        {
                            g.FillPath(brush, path);
                        }
                        using (var pen = new Pen(Color.FromArgb(70, 120, 200, 156)))
                        {
                            g.DrawPath(pen, path);
                        }
                    }
                    using (var brush = new SolidBrush(TextDim))
                    using (var format = new StringFormat
                    {
                        Alignment = StringAlignment.Center,
                        LineAlignment = StringAlignment.Center
                    })
                    {
                        g.DrawString(labels[i], font, brush, pill, format);
                    }
                    x += pill.Width + 8;
                }
            }
        }

        private void DrawRightCard(Graphics g)
        {
            Rectangle card = new Rectangle(360, 78, 416, 410);
            Sheet(g, card);

            GraphicsState state = g.Save();
            g.TranslateTransform(card.X, card.Y);

            Draw(g, status, 20, 14, FBody, TextMain);
            DrawRight(g, progress + "%", 20, 12, 376, FBody, progress >= 100 ? Accent : TextDim);

            Rectangle track = new Rectangle(20, 38, 376, 8);
            using (var brush = new SolidBrush(Color.FromArgb(120, 4, 9, 6)))
            {
                FillRound(g, track, 4, brush);
            }
            if (progress > 0)
            {
                int width = Math.Max(10, track.Width * progress / 100);
                Rectangle fill = new Rectangle(track.X, track.Y, width, track.Height);
                using (var brush = new LinearGradientBrush(fill, AccentDeep, Accent, 0f))
                {
                    FillRound(g, fill, 4, brush);
                }
                using (var brush = new SolidBrush(Color.FromArgb(70, 90, 224, 146)))
                {
                    FillRound(g, new Rectangle(track.X, track.Y - 2, width, track.Height + 4), 5, brush);
                }
            }

            Draw(g, "CONSOLE", 20, 58, FSmall, TextFaint);
            DrawRight(g, log.Count + " lines", 20, 56, 376, FSmall, TextFaint);

            Rectangle console = new Rectangle(16, 74, 384, 262);
            using (var brush = new SolidBrush(Color.FromArgb(wellAlpha, 5, 10, 7)))
            {
                FillRound(g, console, 10, brush);
            }
            using (var pen = new Pen(Color.FromArgb(52, 150, 210, 172)))
            {
                DrawRound(g, console, 10, pen);
            }
            using (var brush = new LinearGradientBrush(new Rectangle(console.X, console.Y, console.Width, 26),
                    Color.FromArgb(70, 0, 0, 0), Color.FromArgb(0, 0, 0, 0), 90f))
            {
                FillRound(g, new Rectangle(console.X + 1, console.Y + 1, console.Width - 2, 26), 9, brush);
            }

            DrawConsole(g, new Rectangle(console.X + 12, console.Y + 12, console.Width - 24, console.Height - 24));

            using (var pen = new Pen(Color.FromArgb(30, 180, 230, 196)))
            {
                g.DrawLine(pen, 20, 346, 396, 346);
            }
            Draw(g, "instance  " + ShortPath(g, paths.Game, 330), 20, 352, FMonoSmall, TextFaint);
            Draw(g, "configs   " + ShortPath(g, paths.Configs, 330), 20, 366, FMonoSmall, TextFaint);
            Draw(g, "mods      " + ShortPath(g, paths.Mods, 330), 20, 380, FMonoSmall, TextFaint);

            g.Restore(state);
        }

        /// <summary>Middle-ellipsised path sized for the mono font so nothing clips at the panel edge.</summary>
        private string ShortPath(Graphics g, string path, int maxWidth)
        {
            return Trim(g, path, FMonoSmall, maxWidth);
        }

        private static string Trim(Graphics g, string text, Font font, int maxWidth)
        {
            if (Measure(g, text, font) <= maxWidth)
            {
                return text;
            }
            const string Tail = "...";
            for (int keep = text.Length - 4; keep > 4; keep--)
            {
                string candidate = text.Substring(0, keep) + Tail;
                if (Measure(g, candidate, font) <= maxWidth)
                {
                    return candidate;
                }
            }
            return Tail;
        }

        private void DrawConsole(Graphics g, Rectangle area)
        {
            int lineHeight = 14;
            int maxLines = Math.Max(1, area.Height / lineHeight);
            int start = Math.Max(0, log.Count - maxLines);
            for (int i = start; i < log.Count; i++)
            {
                bool last = i == log.Count - 1;
                string line = Trim(g, log[i], FMono, area.Width - 10);
                float y = area.Y + (i - start) * lineHeight;
                if (last)
                {
                    using (var brush = new SolidBrush(Accent))
                    {
                        g.FillPolygon(brush, new[]
                        {
                            new PointF(area.X + 1, y + 4),
                            new PointF(area.X + 5, y + 7),
                            new PointF(area.X + 1, y + 10)
                        });
                    }
                }
                using (var brush = new SolidBrush(last ? TextMain : TextDim))
                {
                    g.DrawString(line, FMono, brush, area.X + 10, y);
                }
            }
        }

        /// <summary>A frosted panel: translucent fill, lit top edge, soft bottom shade.</summary>
        private void Sheet(Graphics g, Rectangle rect)
        {
            using (var path = RoundPath(rect, 14))
            {
                using (var brush = new SolidBrush(Color.FromArgb(46, 0, 0, 0)))
                using (var shadow = RoundPath(new Rectangle(rect.X + 2, rect.Y + 5, rect.Width, rect.Height), 14))
                {
                    g.FillPath(brush, shadow);
                }
                using (var brush = new LinearGradientBrush(rect,
                        Color.FromArgb(sheetTopAlpha, 22, 34, 26),
                        Color.FromArgb(sheetBottomAlpha, 12, 20, 15), 90f))
                {
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(GlassEdge))
                {
                    g.DrawPath(pen, path);
                }
                using (var pen = new Pen(Color.FromArgb(46, 255, 255, 255)))
                {
                    using (var inner = RoundPath(new Rectangle(rect.X + 1, rect.Y + 1, rect.Width - 2, rect.Height - 2), 13))
                    {
                        g.DrawPath(pen, inner);
                    }
                }
                using (var brush = new LinearGradientBrush(new Rectangle(rect.X, rect.Y, rect.Width, 48),
                        Color.FromArgb(40, 255, 255, 255), Color.FromArgb(0, 255, 255, 255), 90f))
                {
                    GraphicsState st = g.Save();
                    g.SetClip(path);
                    g.FillRectangle(brush, rect.X, rect.Y, rect.Width, 48);
                    g.Restore(st);
                }
            }
            using (var brush = new LinearGradientBrush(new Rectangle(rect.X + 14, rect.Y + 12, 3, 26),
                    Accent, Color.FromArgb(0, Accent), 90f))
            {
                FillRound(g, new Rectangle(rect.X + 14, rect.Y + 12, 3, 26), 2, brush);
            }
        }

        private void Well(Graphics g, Rectangle rect, bool focused)
        {
            using (var path = RoundPath(rect, 9))
            {
                using (var brush = new SolidBrush(Color.FromArgb(wellAlpha, 6, 12, 8)))
                {
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(focused ? Color.FromArgb(210, Accent) : Color.FromArgb(48, 150, 210, 172),
                        focused ? 1.5f : 1f))
                {
                    g.DrawPath(pen, path);
                }
                if (focused)
                {
                    using (var pen = new Pen(Color.FromArgb(40, Accent), 3f))
                    {
                        g.DrawPath(pen, path);
                    }
                }
            }
        }

        private void DrawSlider(Graphics g)
        {
            Rectangle track = new Rectangle(sliderRect.X, sliderRect.Y + 9, sliderRect.Width, 5);
            using (var brush = new SolidBrush(Color.FromArgb(140, 4, 10, 7)))
            {
                FillRound(g, track, 3, brush);
            }

            int knobX = track.X + (int)(track.Width * ramFraction);
            Rectangle fill = new Rectangle(track.X, track.Y, Math.Max(4, knobX - track.X), track.Height);
            using (var brush = new LinearGradientBrush(new Rectangle(track.X, track.Y, Math.Max(10, fill.Width), track.Height),
                    AccentDeep, Accent, 0f))
            {
                FillRound(g, fill, 3, brush);
            }
            using (var brush = new SolidBrush(Color.FromArgb((int)(70 + 40 * hoverSlider), 96, 224, 146)))
            {
                FillRound(g, new Rectangle(fill.X, fill.Y - 2, fill.Width, fill.Height + 4), 4, brush);
            }

            Rectangle knob = new Rectangle(knobX - 9, sliderRect.Y + 1, 18, 20);
            using (var brush = new SolidBrush(Color.FromArgb(80, Accent)))
            {
                FillRound(g, new Rectangle(knob.X - 2, knob.Y - 2, knob.Width + 4, knob.Height + 4), 10, brush);
            }
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(knob);
                using (var brush = new PathGradientBrush(path))
                {
                    brush.CenterColor = Color.FromArgb(255, 250, 255, 252);
                    brush.SurroundColors = new[] { Color.FromArgb(255, 150, 226, 178) };
                    brush.FocusScales = new PointF(0.35f, 0.3f);
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(Color.FromArgb(200, Accent), 1.2f))
                {
                    g.DrawPath(pen, path);
                }
            }
        }

        private void DrawCheck(Graphics g)
        {
            using (var brush = new SolidBrush(Color.FromArgb(wellAlpha, 6, 12, 8)))
            {
                FillRound(g, checkRect, 5, brush);
            }
            using (var pen = new Pen(Color.FromArgb((int)(80 + 120 * hoverCheck), AccentDeep)))
            {
                DrawRound(g, checkRect, 5, pen);
            }
            if (settings.KeepOpen)
            {
                using (var pen = new Pen(Accent, 2f))
                {
                    g.DrawLines(pen, new[]
                    {
                        new PointF(checkRect.X + 4, checkRect.Y + 9.5f),
                        new PointF(checkRect.X + 7.5f, checkRect.Y + 13),
                        new PointF(checkRect.X + 14, checkRect.Y + 5)
                    });
                }
            }
            Draw(g, "keep the loader open after launch", checkRect.X + 28, checkRect.Y - 2, FBodyDim, TextDim);
        }

        private void DrawLaunch(Graphics g)
        {
            float hover = hoverLaunch;
            Rectangle rect = new Rectangle(launchRect.X, launchRect.Y - (int)(hover * 2), launchRect.Width, launchRect.Height);

            // outer glow
            using (var path = RoundPath(new Rectangle(rect.X - 3, rect.Y - 3, rect.Width + 6, rect.Height + 6), 14))
            using (var brush = new SolidBrush(Color.FromArgb((int)(26 + 54 * hover), Accent)))
            {
                g.FillPath(brush, path);
            }

            using (var path = RoundPath(rect, 12))
            {
                using (var brush = new LinearGradientBrush(rect,
                        Color.FromArgb(255, 126, 238, 164), Color.FromArgb(255, 30, 124, 80), 90f))
                {
                    g.FillPath(brush, path);
                }
                using (var brush = new LinearGradientBrush(new Rectangle(rect.X, rect.Y, rect.Width, rect.Height / 2),
                        Color.FromArgb(120, 255, 255, 255), Color.FromArgb(0, 255, 255, 255), 90f))
                {
                    GraphicsState st = g.Save();
                    g.SetClip(path);
                    g.FillRectangle(brush, rect.X, rect.Y, rect.Width, rect.Height / 2);
                    g.Restore(st);
                }
                using (var pen = new Pen(Color.FromArgb(150, 220, 255, 236), 1.2f))
                {
                    g.DrawPath(pen, path);
                }
            }

            DrawCentered(g, busy ? "PREPARING..." : "LOAD LETOWARE", rect, 11.5f, Ink);

            if (!busy)
            {
                float x = rect.X + 34;
                float y = rect.Y + rect.Height / 2f;
                using (var brush = new SolidBrush(Ink))
                {
                    g.FillPolygon(brush, new[]
                    {
                        new PointF(x, y - 6), new PointF(x + 9, y), new PointF(x, y + 6)
                    });
                }
            }
        }

        private void DrawFolder(Graphics g)
        {
            Rectangle rect = folderRect;
            using (var path = RoundPath(rect, 10))
            {
                using (var brush = new SolidBrush(Color.FromArgb((int)(70 + 60 * hoverFolder), 40, 70, 52)))
                {
                    g.FillPath(brush, path);
                }
                using (var pen = new Pen(Color.FromArgb((int)(60 + 120 * hoverFolder), AccentDeep)))
                {
                    g.DrawPath(pen, path);
                }
            }
            DrawCentered(g, "OPEN LETOWARE FOLDER", rect, 8.75f, hoverFolder > 0.5f ? TextMain : TextDim);
        }

        // ---------------------------------------------------------------- input

        protected override void OnMouseMove(MouseEventArgs e)
        {
            base.OnMouseMove(e);
            if (draggingWindow)
            {
                Point screen = PointToScreen(e.Location);
                Location = new Point(screen.X - dragOffset.X, screen.Y - dragOffset.Y);
                Render();
                return;
            }
            if (draggingRam)
            {
                SetRamFromX(ToLogical(e.Location).X);
                Render();
            }
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            base.OnMouseDown(e);
            if (e.Button != MouseButtons.Left)
            {
                return;
            }
            Point p = ToLogical(e.Location);
            if (closeRect.Contains(p))
            {
                Application.Exit();
                return;
            }
            if (minRect.Contains(p))
            {
                WindowState = FormWindowState.Minimized;
                return;
            }
            if (p.Y < 62)
            {
                draggingWindow = true;
                dragOffset = e.Location;
                return;
            }
            if (!busy && InCard(changeRect).Contains(p))
            {
                PickMinecraftFolder();
                return;
            }
            if (!busy && InCard(sliderRect).Contains(p))
            {
                draggingRam = true;
                SetRamFromX(p.X);
                Render();
                return;
            }
            if (!busy && InCard(checkRow).Contains(p))
            {
                settings.KeepOpen = !settings.KeepOpen;
                SaveSettings();
                Render();
                return;
            }
            if (!busy && InCard(launchRect).Contains(p))
            {
                Launch();
                return;
            }
            if (!busy && InCard(folderRect).Contains(p))
            {
                Process.Start("explorer.exe", paths.Root);
                return;
            }
            bool focusNow = InCard(nickRect).Contains(p);
            if (focusNow != nickFocused)
            {
                nickFocused = focusNow;
                caretTimer = 0f;
                Render();
            }
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            base.OnMouseUp(e);
            draggingRam = false;
            draggingWindow = false;
        }

        protected override void OnKeyPress(KeyPressEventArgs e)
        {
            base.OnKeyPress(e);
            if (!nickFocused || busy)
            {
                return;
            }
            char ch = e.KeyChar;
            if (ch == '\r' || ch == '\n' || ch == '\b' || ch == (char)27)
            {
                e.Handled = true;
                return;
            }
            bool valid = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                         || (ch >= '0' && ch <= '9') || ch == '_';
            if (valid && nick.Length < 16)
            {
                nick += ch;
                e.Handled = true;
                Render();
            }
        }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            base.OnKeyDown(e);
            if (e.KeyCode == Keys.Enter && !busy)
            {
                Launch();
                return;
            }
            if (e.KeyCode == Keys.Escape)
            {
                nickFocused = false;
                Render();
                return;
            }
            if (nickFocused && !busy && e.KeyCode == Keys.Back && nick.Length > 0)
            {
                nick = nick.Substring(0, nick.Length - 1);
                e.Handled = true;
                Render();
            }
        }

        // ---------------------------------------------------------------- ui api

        public void AppendLog(string line)
        {
            if (InvokeRequired) { BeginInvoke(new Action<string>(AppendLog), line); return; }
            log.Add(line);
            if (log.Count > 400)
            {
                log.RemoveRange(0, 200);
            }
        }

        public void SetStatus(string text)
        {
            if (InvokeRequired) { BeginInvoke(new Action<string>(SetStatus), text); return; }
            status = text;
        }

        public void SetProgress(int done, int total)
        {
            if (InvokeRequired) { BeginInvoke(new Action<int, int>(SetProgress), done, total); return; }
            progress = total <= 0 ? 0 : Math.Max(0, Math.Min(100, done * 100 / total));
        }

        private void SetBusy(bool value)
        {
            if (InvokeRequired) { BeginInvoke(new Action<bool>(SetBusy), value); return; }
            busy = value;
            if (value)
            {
                nickFocused = false;
            }
        }

        private void SaveSettings()
        {
            settings.Nick = nick.Length == 0 ? "Player" : nick;
            settings.RamMb = RamMb();
            settings.Save(Boot.SettingsPath);
        }

        // ---------------------------------------------------------------- actions

        private void Launch()
        {
            SaveSettings();
            SetBusy(true);
            SetStatus("starting");
            SetProgress(0, 100);
            var reporter = new Reporter(this);
            Task.Factory.StartNew(delegate
            {
                try
                {
                    reporter.Step("checking java");
                    reporter.Log("nick " + settings.Nick + ", " + settings.RamMb + " MB");
                    Launcher.Install(paths, settings, reporter);
                    reporter.Step("launching " + Program.GameVersion);
                    Process game = Launcher.Launch(paths, settings, reporter);
                    if (game != null)
                    {
                        reporter.Log("game pid " + game.Id + " - waiting for the window");
                        reporter.Step("starting minecraft");

                        // A JVM that dies during class load (bad mixin, missing
                        // native) exits in a couple of seconds. Watching for that
                        // is the difference between "crashed, here is why" and a
                        // loader frozen at 100% while no window ever appears.
                        bool died = false;
                        for (int i = 0; i < 48; i++)
                        {
                            if (game.HasExited)
                            {
                                died = true;
                                break;
                            }
                            System.Threading.Thread.Sleep(250);
                        }

                        if (died)
                        {
                            reporter.Step("game exited - see console");
                            reporter.Log("exit code " + game.ExitCode);
                            List<string> tail = Launcher.TailLog(paths, 16);
                            if (tail.Count == 0)
                            {
                                reporter.Log("no latest.log yet in " + Path.Combine(paths.Game, "logs"));
                            }
                            for (int i = 0; i < tail.Count; i++)
                            {
                                reporter.Log(tail[i]);
                            }
                            reporter.Progress(0, 100);
                            return;
                        }

                        reporter.Step("running - have fun");
                        reporter.Log("minecraft is up; this window keeps the log");
                        reporter.Progress(100, 100);
                        if (!settings.KeepOpen)
                        {
                            BeginInvoke(new Action(delegate { Application.Exit(); }));
                        }
                        else
                        {
                            // Getting out of the way is part of launching it.
                            BeginInvoke(new Action(delegate
                            {
                                WindowState = FormWindowState.Minimized;
                            }));
                        }
                    }
                }
                catch (Exception ex)
                {
                    reporter.Step("failed");
                    reporter.Log("ERROR: " + ex.Message);
                }
                finally
                {
                    SetBusy(false);
                }
            });
        }

        // ---------------------------------------------------------------- ram slider

        private const int RamMin = 2048;
        private const int RamMax = 16384;

        private static double RamToFraction(int mb)
        {
            double clamped = Math.Max(RamMin, Math.Min(RamMax, mb));
            return (clamped - RamMin) / (double)(RamMax - RamMin);
        }

        private static int FractionToRam(double fraction)
        {
            double value = RamMin + Math.Max(0.0, Math.Min(1.0, fraction)) * (RamMax - RamMin);
            return (int)(Math.Round(value / 512.0) * 512);
        }

        private int RamMb()
        {
            return FractionToRam(ramFraction);
        }

        private void SetRamFromX(int x)
        {
            double fraction = (x - (CardX + sliderRect.X)) / (double)sliderRect.Width;
            ramFraction = Math.Max(0.0, Math.Min(1.0, fraction));
        }

        // ---------------------------------------------------------------- drawing helpers

        private static void Draw(Graphics g, string text, int x, int y, Font font, Color color)
        {
            using (var brush = new SolidBrush(color))
            {
                g.DrawString(text, font, brush, x, y);
            }
        }

        private static void DrawRight(Graphics g, string text, int x, int y, int width, Font font, Color color)
        {
            using (var brush = new SolidBrush(color))
            using (var format = new StringFormat { Alignment = StringAlignment.Far })
            {
                g.DrawString(text, font, brush, new RectangleF(x, y, width, font.Height + 4), format);
            }
        }

        private static void DrawCentered(Graphics g, string text, Rectangle rect, float size, Color color)
        {
            using (var font = new Font("Segoe UI Semibold", size, FontStyle.Bold))
            using (var brush = new SolidBrush(color))
            using (var format = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center })
            {
                g.DrawString(text, font, brush, rect, format);
            }
        }

        private static float Measure(Graphics g, string text, Font font)
        {
            return g.MeasureString(text, font).Width;
        }

        private static void FillRound(Graphics g, Rectangle rect, int radius, Brush brush)
        {
            using (GraphicsPath path = RoundPath(rect, radius))
            {
                g.FillPath(brush, path);
            }
        }

        private static void DrawRound(Graphics g, Rectangle rect, int radius, Pen pen)
        {
            using (GraphicsPath path = RoundPath(rect, radius))
            {
                g.DrawPath(pen, path);
            }
        }

        private static GraphicsPath RoundPath(Rectangle rect, int radius)
        {
            var path = new GraphicsPath();
            int d = Math.Max(1, radius * 2);
            if (d > rect.Width) d = rect.Width;
            if (d > rect.Height) d = rect.Height;
            path.AddArc(rect.X, rect.Y, d, d, 180, 90);
            path.AddArc(rect.Right - d, rect.Y, d, d, 270, 90);
            path.AddArc(rect.Right - d, rect.Bottom - d, d, d, 0, 90);
            path.AddArc(rect.X, rect.Bottom - d, d, d, 90, 90);
            path.CloseFigure();
            return path;
        }
    }
}
