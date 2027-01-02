using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace Sayfill
{
    public static class Palette
    {
        public static readonly Color Brand = Color.FromArgb(8, 108, 85);
        public static readonly Color BrandDark = Color.FromArgb(6, 86, 68);
        public static readonly Color BrandLight = Color.FromArgb(43, 182, 147);
        public static readonly Color Mint = Color.FromArgb(231, 242, 236);
        public static readonly Color Soft = Color.FromArgb(243, 247, 243);
        public static readonly Color Bg = Color.FromArgb(245, 248, 246);
        public static readonly Color Ink = Color.FromArgb(18, 53, 43);
        public static readonly Color Muted = Color.FromArgb(94, 114, 105);
        public static readonly Color Line = Color.FromArgb(215, 227, 220);
        public static readonly Color Red = Color.FromArgb(179, 38, 30);
        public static readonly Color Coral = Color.FromArgb(232, 106, 74);
        public static readonly Color Amber = Color.FromArgb(201, 138, 20);
        public static readonly Color CaptionBg = Color.FromArgb(16, 60, 51);
    }

    public class CardPanel : Panel
    {
        public CardPanel()
        {
            BackColor = Color.White;
            Padding = new Padding(18);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (Pen pen = new Pen(Palette.Line))
                e.Graphics.DrawRectangle(pen, 0, 0, Width - 1, Height - 1);
        }
    }

    public static class Ui
    {
        public const string AppName = "Sayfill Keyboard";
        public const string FontName = "Segoe UI";

        public static Font Font(float size, bool bold)
        {
            return new Font(FontName, size, bold ? FontStyle.Bold : FontStyle.Regular, GraphicsUnit.Point);
        }

        public static Label Label(string text, float size, bool bold, Color color)
        {
            Label l = new Label();
            l.Text = text;
            l.AutoSize = true;
            l.Font = Font(size, bold);
            l.ForeColor = color;
            l.BackColor = Color.Transparent;
            return l;
        }

        public static Label WrapLabel(string text, float size, bool bold, Color color, int width)
        {
            Label l = Label(text, size, bold, color);
            l.AutoSize = true;
            l.MaximumSize = new Size(width, 0);
            return l;
        }

        public static Button Button(string text, bool primary, int height)
        {
            Button b = new Button();
            b.Text = text;
            b.Height = height;
            b.FlatStyle = FlatStyle.Flat;
            b.Font = Font(9.5f, true);
            b.Cursor = Cursors.Hand;
            b.UseVisualStyleBackColor = false;
            if (primary)
            {
                b.BackColor = Palette.Brand;
                b.ForeColor = Color.White;
                b.FlatAppearance.BorderSize = 0;
                b.FlatAppearance.MouseOverBackColor = Palette.BrandDark;
                b.FlatAppearance.MouseDownBackColor = Palette.BrandDark;
            }
            else
            {
                b.BackColor = Palette.Mint;
                b.ForeColor = Palette.Brand;
                b.FlatAppearance.BorderSize = 1;
                b.FlatAppearance.BorderColor = Palette.Line;
                b.FlatAppearance.MouseOverBackColor = Color.FromArgb(218, 236, 227);
                b.FlatAppearance.MouseDownBackColor = Color.FromArgb(205, 228, 217);
            }
            return b;
        }

        public static CheckBox CheckBox(string text, bool value)
        {
            CheckBox c = new CheckBox();
            c.Text = text;
            c.Checked = value;
            c.AutoSize = true;
            c.Font = Font(9.5f, false);
            c.ForeColor = Palette.Ink;
            c.BackColor = Color.Transparent;
            c.Cursor = Cursors.Hand;
            return c;
        }

        public static TextBox TextBox(bool multiline, string cue)
        {
            TextBox t = new TextBox();
            t.Font = Font(10f, false);
            t.ForeColor = Palette.Ink;
            t.BackColor = Color.White;
            t.BorderStyle = BorderStyle.FixedSingle;
            t.Multiline = multiline;
            if (multiline)
            {
                t.ScrollBars = ScrollBars.Vertical;
                t.AcceptsReturn = true;
            }
            if (!string.IsNullOrEmpty(cue))
            {
                IntPtr h = t.Handle;
                SendMessage(h, 0x1501, new IntPtr(1), cue); // EM_SETCUEBANNER
            }
            return t;
        }

        public static void StyleCombo(ComboBox combo)
        {
            combo.FlatStyle = FlatStyle.Flat;
            combo.Font = Font(9.5f, false);
            combo.ForeColor = Palette.Ink;
            combo.BackColor = Color.White;
            combo.DropDownStyle = ComboBoxStyle.DropDownList;
        }

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern IntPtr SendMessage(IntPtr hWnd, int msg, IntPtr wParam, string lParam);
    }

    public static class IconFactory
    {
        [DllImport("user32.dll")]
        private static extern bool DestroyIcon(IntPtr hIcon);

        public static void DrawMicGlyph(Graphics g, RectangleF box, Color color)
        {
            float scale = Math.Min(box.Width, box.Height) / 48f;
            float ox = box.X + (box.Width - 48f * scale) / 2f;
            float oy = box.Y + (box.Height - 48f * scale) / 2f;
            float cx = ox + 24f * scale;
            using (SolidBrush brush = new SolidBrush(color))
            {
                g.FillRoundedRect(brush, cx - 3.8f * scale, oy + 5.5f * scale, 7.6f * scale, 15.5f * scale, 3.8f * scale);
            }
            using (Pen pen = new Pen(color, 2.7f * scale) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            {
                g.DrawArc(pen, cx - 11f * scale, oy + 9.5f * scale, 22f * scale, 22f * scale, 20, 140);
                g.DrawLine(pen, cx, oy + 31.5f * scale, cx, oy + 37.5f * scale);
                g.DrawLine(pen, cx - 6f * scale, oy + 38.5f * scale, cx + 6f * scale, oy + 38.5f * scale);
            }
        }

        public static Bitmap DrawMicBitmap(int size, Color background, Color foreground, bool ring)
        {
            Bitmap bmp = new Bitmap(size, size);
            using (Graphics g = Graphics.FromImage(bmp))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.Clear(Color.Transparent);
                using (SolidBrush bg = new SolidBrush(background))
                    g.FillEllipse(bg, 1, 1, size - 3, size - 3);
                if (ring)
                {
                    using (Pen ringPen = new Pen(Color.FromArgb(70, 255, 255, 255), Math.Max(1.5f, size * 0.035f)))
                        g.DrawEllipse(ringPen, 2, 2, size - 5, size - 5);
                }
                float glyph = size * 0.60f;
                DrawMicGlyph(g, new RectangleF((size - glyph) / 2f, (size - glyph) / 2f + size * 0.02f, glyph, glyph), foreground);
            }
            return bmp;
        }

        public static Icon CreateIcon(int size)
        {
            using (Bitmap bmp = DrawMicBitmap(size, Palette.Brand, Color.White, false))
            {
                IntPtr h = bmp.GetHicon();
                try
                {
                    using (Icon tmp = Icon.FromHandle(h))
                        return (Icon)tmp.Clone();
                }
                finally
                {
                    DestroyIcon(h);
                }
            }
        }

        public static void FillRoundedRect(this Graphics g, Brush brush, float x, float y, float w, float h, float radius)
        {
            using (GraphicsPath path = new GraphicsPath())
            {
                float d = radius * 2f;
                path.AddArc(x, y, d, d, 180, 90);
                path.AddArc(x + w - d, y, d, d, 270, 90);
                path.AddArc(x + w - d, y + h - d, d, d, 0, 90);
                path.AddArc(x, y + h - d, d, d, 90, 90);
                path.CloseFigure();
                g.FillPath(brush, path);
            }
        }
    }
}
