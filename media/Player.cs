using System;
using System.Drawing;
using System.IO;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

sealed class Player : Form {
    const string AppId = "dev.aetherui.media";
    const string Page = "https://" + AppId + "/index.html";
    readonly WebView2 web = new WebView2();
    readonly IntPtr host;
    readonly string id;
    readonly Timer follow = new Timer { Interval = 33 };
    Rectangle area;
    bool quitting;
    [DllImport("user32.dll")] static extern bool ClientToScreen(IntPtr window, ref Point point);
    [DllImport("user32.dll")] static extern bool IsWindow(IntPtr window);
    [DllImport("user32.dll")] static extern bool IsIconic(IntPtr window);
    [DllImport("user32.dll")] static extern bool GetClientRect(IntPtr window, out Rect bounds);
    [DllImport("user32.dll")] static extern uint GetDpiForWindow(IntPtr window);
    [StructLayout(LayoutKind.Sequential)]
    struct Rect { public int l, t, r, b; }
    class GameOwner : IWin32Window {
        public IntPtr Handle { get; private set; }
        public GameOwner(IntPtr h) { Handle = h; }
    }
    protected override bool ShowWithoutActivation { get { return true; } }

    static void Report(string status) {
        try { Console.Out.WriteLine(status); Console.Out.Flush(); } catch (IOException) {}
    }

    Player(IntPtr handle, string video, Rectangle initial) {
        id = video;
        host = handle;
        area = initial;
        FormBorderStyle = FormBorderStyle.None;
        StartPosition = FormStartPosition.Manual;
        ShowInTaskbar = false;
        AutoScaleMode = AutoScaleMode.None;
        BackColor = Color.FromArgb(8, 9, 20);
        Text = "Aether Media";
        web.Dock = DockStyle.Fill;
        web.DefaultBackgroundColor = BackColor;
        Controls.Add(web);
        follow.Tick += delegate { Reposition(); };
        FormClosing += delegate { quitting = true; follow.Stop(); };
        FormClosed += delegate { Application.ExitThread(); };
        Shown += async delegate {
            follow.Start();
            ReadCommands();
            try {
                string profile = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "AetherUI", "Media", "WebView2");
                var env = await CoreWebView2Environment.CreateAsync(null, profile, null);
                if (quitting) return;
                await web.EnsureCoreWebView2Async(env);
                if (quitting) return;
                var core = web.CoreWebView2;
                core.Settings.AreDevToolsEnabled = false;
                core.Settings.AreDefaultContextMenusEnabled = false;
                core.Settings.IsZoomControlEnabled = false;
                core.Settings.AreHostObjectsAllowed = false;
                core.SetVirtualHostNameToFolderMapping(AppId, Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "site"),
                    CoreWebView2HostResourceAccessKind.Deny);
                core.NavigationStarting += (s,e) => {
                    if (e.Uri != Page + "#" + id) e.Cancel = true;
                };
                core.NewWindowRequested += (s,e) => {
                    e.Handled = true;
                    Uri link;
                    if (e.IsUserInitiated && Uri.TryCreate(e.Uri, UriKind.Absolute, out link) &&
                        link.Scheme == "https" && (link.Host == "youtube.com" || link.Host.EndsWith(".youtube.com")))
                        Report("BROWSER");
                };
                core.PermissionRequested += (s,e) => { e.State = CoreWebView2PermissionState.Deny; };
                core.WebMessageReceived += (s,e) => {
                    if (!e.Source.StartsWith(Page, StringComparison.Ordinal)) return;
                    string status = e.TryGetWebMessageAsString();
                    if (Regex.IsMatch(status, @"^(READY|PLAYING|PAUSED|ENDED|TIMEOUT|NETWORK|ERROR [0-9]+)$"))
                        Report(status);
                };
                core.NavigationCompleted += (s,e) => {
                    if (!e.IsSuccess) Report("NETWORK");
                };
                core.ProcessFailed += (s,e) => Report("FAILED");
                core.Navigate(Page + "#" + id);
            } catch (Exception ex) {
                if (!quitting) Report("RUNTIME " + ex.GetType().Name);
            }
        };
    }

    void Reposition() {
        if (quitting) return;
        Rect client;
        Point origin = new Point(area.X, area.Y);
        if (!IsWindow(host) || !GetClientRect(host, out client) || !ClientToScreen(host, ref origin)) {
            Close();
            return;
        }
        int min = (int)Math.Ceiling(200 * GetDpiForWindow(host) / 96.0);
        if (area.Width < min || area.Height < min) {
            Report("SIZE");
            Close();
            return;
        }
        if (IsIconic(host) || area.Left < 0 || area.Top < 0 || area.Right > client.r || area.Bottom > client.b) {
            if (Visible) Hide();
            return;
        }
        Rectangle target = new Rectangle(origin, area.Size);
        if (Bounds != target) Bounds = target;
        if (!Visible) Show(new GameOwner(host));
    }

    async void ReadCommands() {
        try {
            while (!quitting) {
                string line = await Task.Run(() => Console.ReadLine());
                if (line == null || line == "CLOSE" || quitting) break;
                Rectangle value;
                if (Parse(line, out value)) {
                    area = value;
                    Reposition();
                }
            }
        } catch (IOException) {}
        if (!quitting) Close();
    }

    static bool Parse(string line, out Rectangle bounds) {
        bounds = Rectangle.Empty;
        if (line == null || !Regex.IsMatch(line, @"^[0-9]{1,5} [0-9]{1,5} [0-9]{1,5} [0-9]{1,5}$")) return false;
        var fields = Array.ConvertAll(line.Split(' '), int.Parse);
        bounds = new Rectangle(fields[0], fields[1], fields[2], fields[3]);
        return true;
    }

    [STAThread] static void Main(string[] args) {
        long handle;
        Rectangle first;
        if (args.Length != 2 || !long.TryParse(args[0], out handle) || !Regex.IsMatch(args[1], @"^[a-zA-Z0-9_-]{11}$") ||
            !Parse(Console.ReadLine(), out first)) return;
        Application.EnableVisualStyles();
        Application.SetCompatibleTextRenderingDefault(false);
        using (var player = new Player(new IntPtr(handle), args[1], first)) {
            player.Reposition();
            if (player.Visible) Application.Run();
        }
    }
}
