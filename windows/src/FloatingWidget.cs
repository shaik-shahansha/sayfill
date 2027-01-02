using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace Sayfill
{
    public class FloatingWidget : Form
    {
        private const int WS_EX_NOACTIVATE = 0x08000000;
        private const int WS_EX_TOOLWINDOW = 0x00000080;
        private const int WM_MOUSEACTIVATE = 0x0021;
        private const int MA_NOACTIVATE = 3;

        private const int WidgetWidth = 156;
        private const int WidgetHeight = 54;
        private const int ZoneNone = 0;
        private const int ZoneGear = 1;
        private const int ZoneMic = 2;
        private const int ZoneClose = 3;

        private readonly AppController controller;
        private readonly ToolTip tooltip;
        private readonly Rectangle gearRect = new Rectangle(6, 5, 42, 44);
        private readonly Rectangle micRect = new Rectangle(54, 4, 48, 46);
        private readonly Rectangle closeRect = new Rectangle(108, 5, 42, 44);
        private bool dragging;
        private bool moved;
        private Point downScreen;
        private Point downLocation;
        private int downZone;
        private int hoverZone;
        private DictationState state = DictationState.Idle;
        private readonly Timer pulseTimer;
        private int pulseStep;

        public FloatingWidget(AppController controller)
        {
            this.controller = controller;
            AutoScaleMode = AutoScaleMode.None;
            FormBorderStyle = FormBorderStyle.None;
            ShowInTaskbar = false;
            TopMost = true;
            StartPosition = FormStartPosition.Manual;
            ClientSize = new Size(WidgetWidth, WidgetHeight);
            MinimumSize = new Size(WidgetWidth, WidgetHeight);
            MaximumSize = new Size(WidgetWidth, WidgetHeight);
            BackColor = Color.White;
            DoubleBuffered = true;
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.OptimizedDoubleBuffer, true);
            Cursor = Cursors.Hand;

            UpdateRegion();
            tooltip = new ToolTip();
            tooltip.SetToolTip(this, "Sayfill — click the mic to dictate · gear opens Sayfill · × hides · drag to move · right-click for options");
            tooltip.ShowAlways = true;

            pulseTimer = new Timer();
            pulseTimer.Interval = 110;
            pulseTimer.Tick += delegate
            {
                pulseStep = (pulseStep + 18) % 360;
                Invalidate();
            };

            MouseDown += onMouseDown;
            MouseMove += onMouseMove;
            MouseUp += onMouseUp;
            MouseLeave += delegate
            {
                if (!dragging)
                {
                    hoverZone = ZoneNone;
                    Cursor = Cursors.Hand;
                    Invalidate();
                }
            };
            Paint += onPaint;
        }

        protected override bool ShowWithoutActivation { get { return true; } }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                cp.ExStyle |= WS_EX_NOACTIVATE | WS_EX_TOOLWINDOW;
                return cp;
            }
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == WM_MOUSEACTIVATE)
            {
                m.Result = (IntPtr)MA_NOACTIVATE;
                return;
            }
            base.WndProc(ref m);
        }

        public void SetState(DictationState newState)
        {
            if (state == newState) return;
            state = newState;
            if (state == DictationState.Listening)
            {
                if (!pulseTimer.Enabled) pulseTimer.Start();
            }
            else
            {
                pulseTimer.Stop();
                pulseStep = 0;
            }
            Invalidate();
        }

        public void ApplySavedPosition(Preferences prefs)
        {
            Point loc;
            if (prefs.WidgetX >= 0 && prefs.WidgetY >= 0)
            {
                loc = new Point(prefs.WidgetX, prefs.WidgetY);
                if (!IsOnAnyScreen(loc))
                {
                    Rectangle wa = Screen.PrimaryScreen.WorkingArea;
                    loc = new Point(wa.Right - Width - 28, wa.Bottom - Height - 64);
                }
            }
            else
            {
                Rectangle wa = Screen.PrimaryScreen.WorkingArea;
                loc = new Point(wa.Right - Width - 28, wa.Bottom - Height - 64);
            }
            Location = loc;
        }

        private static bool IsOnAnyScreen(Point p)
        {
            Point center = new Point(p.X + WidgetWidth / 2, p.Y + WidgetHeight / 2);
            foreach (Screen s in Screen.AllScreens)
                if (s.WorkingArea.Contains(center)) return true;
            return false;
        }

        public void SavePosition(Preferences prefs)
        {
            prefs.WidgetX = Left;
            prefs.WidgetY = Top;
        }

        private void UpdateRegion()
        {
            using (GraphicsPath path = pillPath())
            {
                Region old = Region;
                Region = new Region(path);
                if (old != null) old.Dispose();
            }
        }

        private static GraphicsPath pillPath()
        {
            GraphicsPath path = new GraphicsPath();
            int r = WidgetHeight - 1;
            int w = WidgetWidth - 1;
            int h = WidgetHeight - 1;
            path.AddArc(0, 0, r, r, 180, 90);
            path.AddArc(w - r, 0, r, r, 270, 90);
            path.AddArc(w - r, h - r, r, r, 0, 90);
            path.AddArc(0, h - r, r, r, 90, 90);
            path.CloseFigure();
            return path;
        }

        private int hitTest(Point p)
        {
            if (micRect.Contains(p)) return ZoneMic;
            if (gearRect.Contains(p)) return ZoneGear;
            if (closeRect.Contains(p)) return ZoneClose;
            return ZoneNone;
        }

        private void onMouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Right)
            {
                ContextMenuStrip menu = controller.BuildContextMenu();
                menu.Show(Cursor.Position);
                return;
            }
            if (e.Button == MouseButtons.Left)
            {
                dragging = true;
                moved = false;
                downScreen = Cursor.Position;
                downLocation = Location;
                downZone = hitTest(e.Location);
            }
        }

        private void onMouseMove(object sender, MouseEventArgs e)
        {
            if (dragging)
            {
                Point now = Cursor.Position;
                int dx = now.X - downScreen.X;
                int dy = now.Y - downScreen.Y;
                if (!moved && (Math.Abs(dx) > 4 || Math.Abs(dy) > 4)) moved = true;
                if (moved)
                {
                    Point target = new Point(downLocation.X + dx, downLocation.Y + dy);
                    Rectangle wa = Screen.FromPoint(now).WorkingArea;
                    if (target.X < wa.Left) target.X = wa.Left;
                    if (target.Y < wa.Top) target.Y = wa.Top;
                    if (target.X + Width > wa.Right) target.X = wa.Right - Width;
                    if (target.Y + Height > wa.Bottom) target.Y = wa.Bottom - Height;
                    Location = target;
                    return;
                }
            }
            int hit = hitTest(e.Location);
            if (hit != hoverZone)
            {
                hoverZone = hit;
                Cursor = hit == ZoneNone ? Cursors.SizeAll : Cursors.Hand;
                Invalidate();
            }
        }

        private void onMouseUp(object sender, MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left || !dragging) return;
            dragging = false;
            if (moved)
            {
                controller.SaveWidgetPosition();
            }
            else
            {
                if (downZone == ZoneGear) controller.ShowMain(0);
                else if (downZone == ZoneMic) controller.OnFloatingClicked();
                else if (downZone == ZoneClose) controller.HideFloatingForSession();
            }
            hoverZone = hitTest(e.Location);
            Cursor = hoverZone == ZoneNone ? Cursors.SizeAll : Cursors.Hand;
            Invalidate();
        }

        private void onPaint(object sender, PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.Clear(Color.White);

            using (GraphicsPath path = pillPath())
            using (SolidBrush fill = new SolidBrush(Color.FromArgb(252, 253, 252)))
            using (Pen border = new Pen(Color.FromArgb(205, 222, 214), 1f))
            {
                g.FillPath(fill, path);
                g.DrawPath(border, path);
            }

            float midY = WidgetHeight / 2f;

            // Settings gear (opens the companion app)
            if (hoverZone == ZoneGear)
                drawHoverCircle(g, new PointF(27f, midY), 16.5f, Palette.Mint);
            drawGear(g, new PointF(27f, midY), hoverZone == ZoneGear ? Palette.Brand : Palette.Muted);

            // Compact close button (hides the floating bar; reopen from tray)
            if (hoverZone == ZoneClose)
                drawHoverCircle(g, new PointF(129f, midY), 16.5f, Color.FromArgb(253, 237, 235));
            drawClose(g, new PointF(129f, midY), hoverZone == ZoneClose ? Palette.Red : Palette.Muted);

            // Center microphone button
            RectangleF circle = new RectangleF(78f - 19f, midY - 19f, 38f, 38f);
            Color fillColor = Color.White;
            Color borderColor = Palette.Brand;
            Color glyphColor = Palette.Brand;
            if (state == DictationState.Loading)
            {
                borderColor = Palette.BrandLight;
                glyphColor = Palette.BrandLight;
            }
            else if (state == DictationState.Listening)
            {
                fillColor = Palette.Coral;
                borderColor = Palette.Coral;
                glyphColor = Color.White;
            }
            else if (state == DictationState.Processing)
            {
                fillColor = Palette.Amber;
                borderColor = Palette.Amber;
                glyphColor = Color.White;
            }
            else if (state == DictationState.Error)
            {
                fillColor = Palette.Red;
                borderColor = Palette.Red;
                glyphColor = Color.White;
            }
            else if (hoverZone == ZoneMic)
            {
                fillColor = Palette.Mint;
            }

            if (state == DictationState.Listening)
            {
                using (Pen pulse = new Pen(Color.FromArgb(135, 232, 106, 74), 1.6f))
                {
                    pulse.DashStyle = DashStyle.Dash;
                    g.DrawArc(pulse, circle.X - 3f, circle.Y - 3f, circle.Width + 6f, circle.Height + 6f, pulseStep, 110);
                }
            }

            using (SolidBrush fill = new SolidBrush(fillColor))
                g.FillEllipse(fill, circle);
            using (Pen borderPen = new Pen(borderColor, 1.5f))
                g.DrawEllipse(borderPen, circle);
            IconFactory.DrawMicGlyph(g, new RectangleF(78f - 11f, midY - 10f, 22f, 22f), glyphColor);
        }

        private static void drawHoverCircle(Graphics g, PointF center, float radius, Color color)
        {
            using (SolidBrush b = new SolidBrush(color))
                g.FillEllipse(b, center.X - radius, center.Y - radius, radius * 2f, radius * 2f);
        }

        private static void drawGear(Graphics g, PointF c, Color color)
        {
            using (Pen pen = new Pen(color, 1.65f) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            {
                for (int i = 0; i < 8; i++)
                {
                    double a = i * Math.PI / 4.0;
                    float dx = (float)Math.Cos(a);
                    float dy = (float)Math.Sin(a);
                    g.DrawLine(pen, c.X + dx * 5.9f, c.Y + dy * 5.9f, c.X + dx * 8.4f, c.Y + dy * 8.4f);
                }
                g.DrawEllipse(pen, c.X - 4.9f, c.Y - 4.9f, 9.8f, 9.8f);
                g.DrawEllipse(pen, c.X - 1.7f, c.Y - 1.7f, 3.4f, 3.4f);
            }
        }

        private static void drawClose(Graphics g, PointF c, Color color)
        {
            using (Pen pen = new Pen(color, 1.7f) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            {
                g.DrawLine(pen, c.X - 4.2f, c.Y - 4.2f, c.X + 4.2f, c.Y + 4.2f);
                g.DrawLine(pen, c.X + 4.2f, c.Y - 4.2f, c.X - 4.2f, c.Y + 4.2f);
            }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                pulseTimer.Stop();
                pulseTimer.Dispose();
                tooltip.Dispose();
            }
            base.Dispose(disposing);
        }
    }

    public class CaptionForm : Form
    {
        private const int WS_EX_NOACTIVATE = 0x08000000;
        private const int WS_EX_TOOLWINDOW = 0x00000080;
        private const int WS_EX_TRANSPARENT = 0x00000020;
        private const int WM_MOUSEACTIVATE = 0x0021;
        private const int MA_NOACTIVATE = 3;

        private readonly Label label;
        private readonly Timer hideTimer;
        private readonly Label brand;

        public CaptionForm()
        {
            AutoScaleMode = AutoScaleMode.None;
            FormBorderStyle = FormBorderStyle.None;
            ShowInTaskbar = false;
            TopMost = true;
            StartPosition = FormStartPosition.Manual;
            Size = new Size(380, 92);
            BackColor = Palette.CaptionBg;
            DoubleBuffered = true;
            Padding = new Padding(16, 10, 16, 10);

            brand = new Label();
            brand.Text = "SAYFILL";
            brand.Font = Ui.Font(7.5f, true);
            brand.ForeColor = Color.FromArgb(160, 230, 205);
            brand.AutoSize = true;
            brand.BackColor = Color.Transparent;
            brand.Location = new Point(18, 10);
            Controls.Add(brand);

            label = new Label();
            label.Font = Ui.Font(10.5f, false);
            label.ForeColor = Color.White;
            label.BackColor = Color.Transparent;
            label.AutoSize = false;
            label.AutoEllipsis = true;
            label.Location = new Point(18, 30);
            label.Size = new Size(344, 48);
            Controls.Add(label);

            hideTimer = new Timer();
            hideTimer.Tick += delegate
            {
                hideTimer.Stop();
                Hide();
            };
            UpdateRegion();
        }

        protected override bool ShowWithoutActivation { get { return true; } }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                cp.ExStyle |= WS_EX_NOACTIVATE | WS_EX_TOOLWINDOW | WS_EX_TRANSPARENT;
                return cp;
            }
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == WM_MOUSEACTIVATE)
            {
                m.Result = (IntPtr)MA_NOACTIVATE;
                return;
            }
            base.WndProc(ref m);
        }

        private void UpdateRegion()
        {
            using (GraphicsPath path = new GraphicsPath())
            {
                int r = 18;
                int d = r * 2;
                path.AddArc(0, 0, d, d, 180, 90);
                path.AddArc(Width - d - 1, 0, d, d, 270, 90);
                path.AddArc(Width - d - 1, Height - d - 1, d, d, 0, 90);
                path.AddArc(0, Height - d - 1, d, d, 90, 90);
                path.CloseFigure();
                Region old = Region;
                Region = new Region(path);
                if (old != null) old.Dispose();
            }
        }

        public void ShowMessage(string text, int autoHideMs)
        {
            if (string.IsNullOrEmpty(text)) return;
            label.Text = text.Length > 150 ? text.Substring(0, 147) + "…" : text;
            hideTimer.Stop();
            if (!Visible) Show();
            if (autoHideMs > 0)
            {
                hideTimer.Interval = autoHideMs;
                hideTimer.Start();
            }
        }

        public void ShowPartial(string text)
        {
            if (string.IsNullOrEmpty(text))
            {
                ShowMessage("Listening… speak now", 12000);
                return;
            }
            string trimmed = text.Trim();
            if (trimmed.Length > 140) trimmed = trimmed.Substring(0, 137) + "…";
            label.Text = trimmed;
            hideTimer.Stop();
            if (!Visible) Show();
        }

        public void AutoHideAfter(int ms)
        {
            hideTimer.Stop();
            hideTimer.Interval = ms;
            if (Visible) hideTimer.Start();
        }

        public void HideNow()
        {
            hideTimer.Stop();
            Hide();
        }

        public void PositionNear(Rectangle anchor)
        {
            Rectangle wa = Screen.FromRectangle(anchor).WorkingArea;
            int x = anchor.Left + anchor.Width / 2 - Width / 2;
            int y = anchor.Top - Height - 10;
            if (y < wa.Top + 8) y = anchor.Bottom + 10;
            if (x < wa.Left + 8) x = wa.Left + 8;
            if (x + Width > wa.Right - 8) x = wa.Right - Width - 8;
            if (y + Height > wa.Bottom - 8) y = wa.Bottom - Height - 8;
            Location = new Point(x, y);
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                hideTimer.Stop();
                hideTimer.Dispose();
            }
            base.Dispose(disposing);
        }
    }
}
