using System;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Forms;

namespace Sayfill
{
    internal static class Program
    {
        [STAThread]
        private static void Main(string[] args)
        {
            bool created;
            Mutex mutex = new Mutex(true, "Sayfill.Windows.SingleInstance", out created);
            if (!created)
            {
                IntPtr existing = AppController.FindMainWindow();
                if (existing != IntPtr.Zero) AppController.SignalExistingInstance(existing);
                return;
            }
            try
            {
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);

                bool trayOnly = false;
                foreach (string arg in args)
                    if (string.Equals(arg, "--tray", StringComparison.OrdinalIgnoreCase)) trayOnly = true;

                AppController controller = new AppController();
                try
                {
                    controller.Initialize();
                }
                catch (Exception e)
                {
                    MessageBox.Show("Sayfill Keyboard could not start.\n\n" + e.Message, "Sayfill Keyboard", MessageBoxButtons.OK, MessageBoxIcon.Error);
                    return;
                }
                if (!trayOnly) controller.ShowMain(-1);
                Application.Run();
            }
            finally
            {
                try { mutex.ReleaseMutex(); } catch { }
                try { mutex.Dispose(); } catch { }
            }
        }
    }
}
