package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * The prayer's card opened to the whole screen: what is left to the next adhan (or to the iqama, after one) in numerals
 * read at a glance, and the day's five times. Each design its own way: «العصري» a disc like the home's wheel, its blocks
 * lit as the wait goes, beside five rounded bars; the classic a gold line under the count and five niches in a row.
 * A tap anywhere or «رجوع» closes it.
 */
final class Prayers extends FrameLayout {
    private final boolean light, youth = Ui.youth(), right;
    private final Ui.Theme th;
    private final float u;
    private final View face;
    private TextView[] say;
    private Scene.Prayer now;

    Prayers(Context c, boolean light, Runnable close) {
        super(c);
        this.light = light;
        right = Round.right(c);
        th = new Ui.Theme(light).on(Ui.PRAYER);
        u = Round.u(c);
        setClickable(true);
        setOnClickListener(v -> close.run());
        face = new Face(c);
        if (youth) {
            Round.Page page = new Round.Page(c, th, close);
            page.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, Ui.block(th)));   // its shape is the disc
            page.stage.addView(face, new LayoutParams(-1, -1));
            say = page.say(th);
            addView(page, new LayoutParams(-1, -1));
        } else {
            Ui.ground(this, th);
            addView(face, new LayoutParams(-1, -1));
            TextView back = Ui.text(c, 3.4f * u, Ui.medium(c), th.fg);
            back.setText("رجوع");
            int x = Math.round(4 * u), y = Math.round(2 * u);
            back.setPadding(x, y, x, y);
            back.setBackground(Ui.box(th.panel, th.line, 2 * u));
            back.setOnClickListener(v -> close.run());
            LayoutParams l = new LayoutParams(-2, -2, Gravity.TOP | (right ? Gravity.RIGHT : Gravity.LEFT));   // at the driver's end
            l.leftMargin = l.rightMargin = Math.round(4 * u);
            l.topMargin = Math.round(3.4f * u);
            addView(back, l);
        }
        fill();
    }

    private void fill() {
        PanelService s = PanelService.live;
        now = s == null ? null : s.prayerNow();
        if (now == null) return;
        if (say != null) {
            set(say[0], now.then.isEmpty() ? now.date : now.then);
            set(say[1], now.then.isEmpty() ? now.line : now.date + "، " + now.line);
        }
        face.invalidate();
    }
    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private final Runnable tick = new Runnable() { @Override public void run() { fill(); postDelayed(this, 1000 - System.currentTimeMillis() % 1000); } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tick); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

    private final class Face extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface big = Ui.display(getContext()), mid = Ui.medium(getContext()), reg = Ui.regular(getContext());
        Face(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) { if (now == null) return; if (youth) disc(c); else niches(c); }

        /** One line, its middle at y, no wider than room. */
        private void text(Canvas c, String s, float x, float y, float size, float room, int color, Typeface f, Paint.Align al) {
            t.setTypeface(f); t.setColor(color); t.setTextAlign(al); t.setTextSize(size);
            float w = t.measureText(s);
            if (w > room) t.setTextSize(size * room / w);
            android.graphics.Rect b = new android.graphics.Rect();
            t.getTextBounds("٨", 0, 1, b);
            c.drawText(s, x, y - (b.top + b.bottom) / 2f, t);
        }

        // ---------------------------------------------------------------- «العصري»
        private void disc(Canvas c) {
            float w = getWidth(), h = getHeight(), gap = 1.8f * u, in = 3 * u, r = Math.min(h / 2 - in * .7f, w * .25f), y = h / 2, x = right ? w - in - r : in + r;
            Ui.Theme s = light ? new Ui.Theme(true).on(Ui.SPEED) : new Ui.Theme(true);   // by night light, as the home's wheel, and dimmed late as it is
            int[] b = light ? Ui.block(s) : new int[]{Ui.mix(0xffffffff, s.sand, .05f), Ui.mix(0xffffffff, s.sand, .16f)};
            if (!light) for (int i = 0; i < 2; i++) b[i] = Ui.mix(b[i], 0xff000000, .2f * now.late);
            q.setStyle(Paint.Style.FILL); q.setColor(0xff000000);
            q.setShader(new LinearGradient(0, y - r, 0, y + r, b[0], b[1], Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, q);
            q.setShader(null);
            float ar = r * .87f;
            RectF arc = new RectF(x - ar, y - ar, x + ar, y + ar);
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(r * .11f); q.setStrokeCap(Paint.Cap.BUTT);
            int n = 60;
            for (int i = 0; i < n; i++) {   // the whole round, from the top
                boolean lit = i < Math.round(n * now.way);
                q.setColor(lit ? light ? Ui.heat(s, i / (n - 1f)) : Ui.vivid() ? Ui.mix(s.sand, 0xffe0246e, i / (n - 1f)) : s.sand : light ? s.line : Ui.alpha(s.sand, .18f));
                c.drawArc(arc, -90 + i * 6 + 1, 4, false, q);
            }
            q.setStyle(Paint.Style.FILL);
            text(c, now.over, x, y - r * .43f, r * .15f, r * 1.2f, s.sand, mid, Paint.Align.CENTER);
            text(c, now.big, x, y + r * .02f, r * .66f, r * 1.36f, s.fg, big, Paint.Align.CENTER);
            text(c, now.under, x, y + r * .47f, r * .13f, r * 1.1f, light ? s.muted : s.fg, mid, Paint.Align.CENTER);
            // ---- the day's five, each a bar as round as the home's buttons
            float a = right ? in : x + r + in * 1.4f, e = right ? x - r - in * 1.4f : w - in, top = y - r, tall = (2 * r - 4 * gap) / 5;
            for (int i = 0; i < 5; i++) {
                boolean hot = i == now.hot;
                float yy = top + i * (tall + gap), my = yy + tall / 2;
                q.setColor(hot ? th.sand : th.panel2);
                if (!hot && i < now.past) q.setAlpha(120);
                c.drawRoundRect(new RectF(a, yy, e, yy + tall), tall / 2, tall / 2, q);
                q.setAlpha(255);
                int name = hot ? th.sandInk : i < now.past ? th.muted : th.fg;
                text(c, now.names[i], e - tall * .5f, my, 5.4f * u, (e - a) * .48f, name, hot ? big : mid, Paint.Align.RIGHT);
                text(c, now.times[i], a + tall * .5f, my, 7 * u, (e - a) * .42f, name, big, Paint.Align.LEFT);
            }
        }

        // ---------------------------------------------------------------- the classic
        private void niches(Canvas c) {
            float w = getWidth(), h = getHeight(), v = h / 100, x = w / 2;
            q.setShader(null); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(.22f * v); q.setColor(th.sand); q.setAlpha(26);
            float s = 17 * v;
            int row = 0;
            for (float yy = 0; yy < h + s; yy += s / 2, row++) for (float xx = row % 2 * s / 2; xx < w + s; xx += s) c.drawPath(Full.star(xx, yy, s * .3f), q);
            q.setAlpha(255); q.setStyle(Paint.Style.FILL);
            text(c, now.over, x, 11 * v, 6 * v, w * .56f, th.sand, mid, Paint.Align.CENTER);
            text(c, now.big, x, 30 * v, (Character.isDigit(now.big.charAt(0)) ? 29 : 19) * v, w * .7f, th.fg, big, Paint.Align.CENTER);
            text(c, now.then.isEmpty() ? now.under : now.under + "، و" + now.then, x, 48 * v, 4.2f * v, w * .8f, th.muted, reg, Paint.Align.CENTER);
            // ---- the wait: a thin line from the right, a star where it has come to
            float half = w * .3f, ly = 56 * v, at = x + half - 2 * half * now.way;
            q.setColor(th.line); c.drawRoundRect(new RectF(x - half, ly - .35f * v, x + half, ly + .35f * v), v, v, q);
            q.setColor(th.sand); c.drawRoundRect(new RectF(at, ly - .35f * v, x + half, ly + .35f * v), v, v, q);
            c.drawPath(Full.star(at, ly, 2.3f * v), q);
            // ---- the day's five, each in a niche
            float gap = 2 * v, in = 4 * v, nw = (w - 2 * in - 4 * gap) / 5, top = 62 * v, foot = 91 * v;
            for (int i = 0; i < 5; i++) {
                boolean hot = i == now.hot;
                float r = w - in - i * (nw + gap), l = r - nw, mx = (l + r) / 2;   // from the right, as it is read
                Path p = niche(l, top, r, foot, v);
                q.setStyle(Paint.Style.FILL); q.setColor(hot ? th.sand : th.panel);
                c.drawPath(p, q);
                q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(.3f * v); q.setColor(hot ? th.sand : th.line);
                c.drawPath(p, q);
                q.setStrokeWidth(.2f * v); q.setColor(hot ? th.sandInk : th.sand); q.setAlpha(hot ? 130 : 90);
                c.drawPath(niche(l + 1.1f * v, top + 1.5f * v, r - 1.1f * v, foot - 1.1f * v, v), q);
                q.setAlpha(255); q.setStyle(Paint.Style.FILL);
                int ink = hot ? th.sandInk : i < now.past ? th.muted : th.fg;
                text(c, now.names[i], mx, 75 * v, 4.8f * v, nw * .8f, hot ? ink : i < now.past ? th.muted : th.sand, mid, Paint.Align.CENTER);
                text(c, now.times[i], mx, 83.4f * v, 6.2f * v, nw * .8f, ink, big, Paint.Align.CENTER);
            }
            text(c, now.date + "، " + now.line, x, 95.6f * v, 3.2f * v, w * .9f, th.muted, reg, Paint.Align.CENTER);
        }
        /** A mihrab's outline: straight sides, the head two curves that meet in a point. */
        private Path niche(float l, float top, float r, float foot, float v) {
            Path p = new Path();
            float m = (l + r) / 2, sh = top + 9 * v, k = 1.4f * v;
            p.moveTo(l + k, foot);
            p.quadTo(l, foot, l, foot - k);
            p.lineTo(l, sh);
            p.cubicTo(l, top + 3.6f * v, m - (m - l) * .42f, top + 3 * v, m, top);
            p.cubicTo(m + (r - m) * .42f, top + 3 * v, r, top + 3.6f * v, r, sh);
            p.lineTo(r, foot - k);
            p.quadTo(r, foot, r - k, foot);
            p.close();
            return p;
        }
    }
}
