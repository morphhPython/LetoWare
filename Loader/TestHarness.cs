// Build-time smoke test for the install + launch pipeline. Not part of the
// shipped exe: the release compile names LoaderForm's Program.Main explicitly.
using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace LetoWare.Loader
{
    internal static class Harness
    {
        [STAThread]
        private static void Main()
        {
            Application.EnableVisualStyles();
            var form = new LoaderForm();
            var paths = (Paths)typeof(LoaderForm)
                .GetField("paths", BindingFlags.NonPublic | BindingFlags.Instance)
                .GetValue(form);
            var settings = (Settings)typeof(LoaderForm)
                .GetField("settings", BindingFlags.NonPublic | BindingFlags.Instance)
                .GetValue(form);
            var reporter = new Reporter(form);
            settings.Nick = "OllieTest";
            settings.RamMb = 2048;

            Launcher.Install(paths, settings, reporter);
            Console.WriteLine("INSTALL OK");

            Process game = Launcher.Launch(paths, settings, reporter);
            Console.WriteLine("LAUNCH pid=" + game.Id);
            // 1.21.11 needs well over a minute to bake its atlas on this box; the
            // old 90 s window killed the JVM mid-load and looked like a crash.
            Thread.Sleep(300000);
            if (!game.HasExited)
            {
                Console.WriteLine("GAME ALIVE after 90s");
            }
            else
            {
                Console.WriteLine("GAME EXITED code=" + game.ExitCode);
            }

            // The game holds latest.log open for writing; read it with a share
            // mode instead of File.ReadAllLines, which locks the file.
            string log = Path.Combine(paths.Game, "logs", "latest.log");
            if (File.Exists(log))
            {
                Console.WriteLine("--- latest.log tail");
                try
                {
                    using (var stream = new FileStream(log, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
                    using (var reader = new StreamReader(stream, Encoding.UTF8))
                    {
                        string all = reader.ReadToEnd();
                        string[] lines = all.Replace("\r\n", "\n").Split('\n');
                        for (int i = Math.Max(0, lines.Length - 60); i < lines.Length; i++)
                        {
                            Console.WriteLine(lines[i]);
                        }
                    }
                }
                catch (Exception ex)
                {
                    Console.WriteLine("log read failed: " + ex.Message);
                }
            }

            if (!game.HasExited)
            {
                game.Kill();
            }
        }
    }
}
