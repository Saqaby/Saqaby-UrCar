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
 * read at a glance, and the day's five times. Each design its own way: «العصري» a fine glowing ring that closes as the
 * wait goes, beside five pillars as tall as the sun stands at each; the classic a gold line under the count and five niches in a row.
 * A tap anywhere or «رجوع» closes it.
 */
final class Prayers extends FrameLayout {
    private final boolean light, youth = Ui.youth(), right;
    private final Ui.Theme th;
    private final float u;
    private final View face;
    private float grow = 1;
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
            setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, Ui.block(th)));
            addView(face, new LayoutParams(-1, -1));
            int z = Math.round(11.6f * u);   // the way back in the corner the ring leaves, at the driver's end
            LayoutParams l = new LayoutParams(z, z, Gravity.BOTTOM | (right ? Gravity.RIGHT : Gravity.LEFT));
            l.leftMargin = l.rightMargin = l.bottomMargin = Math.round(3 * u);
            addView(Round.ball(c, Ui.Icon.BACK, th.sandInk, th.sand, z, "رجوع", close), l);
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1);   // once, as it opens
            a.setDuration(650);
            a.setInterpolator(new android.view.animation.DecelerateInterpolator(2));
            a.addUpdateListener(v -> { grow = (float) v.getAnimatedValue(); face.invalidate(); });
            a.start();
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
        face.invalidate();
    }
    private final Runnable tick = new Runnable() { @Override public void run() { fill(); postDelayed(this, 1000 - System.currentTimeMillis() % 1000); } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tick); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

    private final class Face extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface big = Ui.display(getContext()), mid = Ui.medium(getContext()), reg = Ui.regular(getContext());
        Face(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) { if (now == null) return; if (youth) ring(c); else niches(c); }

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
        /** The pillars' heights, of the tallest: the sun at its noon, low at the two ends of the day. */
        private final float[] high = {.6f, 1, .84f, .66f, .54f};
        private void ring(Canvas c) {
            float w = getWidth(), h = getHeight(), in = 3 * u, r = Math.min(h * .4f, w * .235f), m = h / 2 - r, y = h / 2, x = right ? w - m - r : m + r;
            boolean vivid = Ui.vivid();
            int from = vivid ? th.sand : Ui.mix(th.sand, light ? 0xff000000 : 0xffffffff, light ? .12f : .5f), to = vivid ? 0xffff6f9f : light ? Ui.mix(th.sand, 0xffffffff, .4f) : th.sand;
            // ---- its light on the ground, then its face
            q.setStyle(Paint.Style.FILL); q.setColor(0xff000000);
            q.setShader(new android.graphics.RadialGradient(x, y, r * 1.6f, new int[]{Ui.alpha(th.sand, light ? .3f : .34f), Ui.alpha(th.sand, light ? .2f : .2f), Ui.alpha(th.sand, 0)}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 1.6f, q);
            int face0 = light && !vivid ? 0xffffffff : Ui.mix(th.top, light ? 0xffffffff : 0xff000000, light ? .1f : .2f), face1 = light && !vivid ? Ui.mix(0xffffffff, th.sand, .08f) : Ui.mix(th.foot, 0xff000000, light ? .12f : .42f);
            q.setShader(new LinearGradient(0, y - r, 0, y + r, face0, face1, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, q);
            q.setShader(null);
            // ---- the wait, from the top round
            float ar = r * .9f, wide = r * .055f, sweep = 360 * Math.max(.004f, Math.min(1, now.way)) * grow;
            RectF arc = new RectF(x - ar, y - ar, x + ar, y + ar);
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(wide); q.setColor(Ui.alpha(th.sand, .16f));
            c.drawCircle(x, y, ar, q);
            c.save();
            c.rotate(-90, x, y);
            q.setStrokeCap(Paint.Cap.ROUND); q.setColor(0xff000000);
            q.setShader(new android.graphics.SweepGradient(x, y, new int[]{from, to, to, from}, new float[]{0, Math.max(.02f, sweep / 360 * .96f), .97f, 1}));   // the round cap before the top in the first colour
            c.drawArc(arc, 0, sweep, false, q);
            q.setShader(null); q.setStrokeCap(Paint.Cap.BUTT); q.setStyle(Paint.Style.FILL);
            c.restore();
            double a = Math.toRadians(sweep - 90);
            float bx = x + (float) Math.cos(a) * ar, by = y + (float) Math.sin(a) * ar, b = r * .078f;
            q.setColor(Ui.alpha(to, .28f)); c.drawCircle(bx, by, b * 1.75f, q);
            q.setColor(light && !vivid ? th.sand : 0xffffffff); c.drawCircle(bx, by, b, q);
            q.setColor(light && !vivid ? 0xffffffff : to); c.drawCircle(bx, by, b * .45f, q);
            text(c, now.over, x, y - r * .42f, r * .145f, r * 1.2f, th.sand, mid, Paint.Align.CENTER);
            text(c, now.big, x, y + r * .02f, r * .7f, r * 1.42f, th.fg, big, Paint.Align.CENTER);
            text(c, now.under, x, y + r * .44f, r * .12f, r * 1.1f, th.muted, mid, Paint.Align.CENTER);
            // ---- the day's five: from the right, as it is read; the one spoken of wider and in the accent
            float l = right ? in : x + r + 5 * u, e = right ? x - r - 5 * u : w - in, gap = 1.6f * u, more = 1.4f;
            float foot = h - 13.5f * u, tall = foot - (now.then.isEmpty() ? 5 : 15) * u, one = (e - l - 4 * gap) / (now.hot < 0 ? 5 : 4 + more), at = e;
            if (!now.then.isEmpty()) text(c, now.then, e - .6f * u, 8 * u, 4.4f * u, e - l, th.fg, mid, Paint.Align.RIGHT);
            for (int i = 0; i < 5; i++) {
                boolean hot = i == now.hot, over = !hot && i < now.past;
                float pw = hot ? one * more : one, ph = tall * high[i] * (.55f + .45f * grow), cx = at - pw / 2, top = foot - ph, round = one * .42f;
                RectF box = new RectF(at - pw, top, at, foot);
                q.setColor(0xff000000);
                q.setShader(hot ? new LinearGradient(0, top, 0, foot, from, vivid ? Ui.mix(th.sand, to, .55f) : th.sand, Shader.TileMode.CLAMP)
                        : new LinearGradient(0, top, 0, foot, Ui.alpha(vivid ? 0xffffffff : th.sand, over ? .1f : light ? .24f : .3f), Ui.alpha(vivid ? 0xffffffff : th.sand, over ? .05f : .09f), Shader.TileMode.CLAMP));
                c.drawRoundRect(box, round, round, q);
                q.setShader(null);
                int ink = hot ? th.sandInk : over ? th.muted : th.fg;
                float s = Math.min(one * .3f, 5 * u);
                sign(c, i, cx, top + round * .5f + s * 1.35f, hot ? s * 1.2f : s, hot ? th.sandInk : over ? th.muted : th.sand);
                text(c, now.names[i], cx, foot - 13.6f * u, (hot ? 4.4f : 3.7f) * u, pw * .84f, hot || over ? ink : th.muted, mid, Paint.Align.CENTER);
                text(c, now.times[i].substring(0, now.times[i].indexOf(' ')), cx, foot - 6.8f * u, (hot ? 7.2f : 5.4f) * u, pw * .84f, ink, big, Paint.Align.CENTER);
                at -= pw + gap;
            }
            text(c, now.date + "، " + now.line, (l + e) / 2, h - 6.4f * u, 3.1f * u, e - l, th.muted, reg, Paint.Align.CENTER);
        }
        /** The sky at each: the dawn's half sun, the noon's whole one, the afternoon's half lit, the sunset's going under, the moon. */
        private void sign(Canvas c, int i, float x, float y, float s, int color) {
            q.setColor(color); q.setStrokeWidth(s * .15f); q.setStrokeCap(Paint.Cap.ROUND);
            float r = s * .46f;
            q.setStyle(Paint.Style.FILL);
            if (i == 4) {
                Path a = new Path(), b = new Path();
                a.addCircle(x, y, s * .8f, Path.Direction.CW); b.addCircle(x + s * .42f, y - s * .26f, s * .68f, Path.Direction.CW);
                a.op(b, Path.Op.DIFFERENCE);
                c.drawPath(a, q);
            } else {
                boolean low = i == 0 || i == 3;
                float cy = low ? y + s * .3f : y;
                if (i == 1) c.drawCircle(x, cy, r, q);
                if (i == 2) c.drawArc(new RectF(x - r, cy - r, x + r, cy + r), 90, 180, true, q);
                if (i == 3) c.drawArc(new RectF(x - r, cy - r, x + r, cy + r), 180, 180, true, q);
                q.setStyle(Paint.Style.STROKE);
                if (i == 2) c.drawCircle(x, cy, r - s * .07f, q);
                if (i == 0) c.drawArc(new RectF(x - r, cy - r, x + r, cy + r), 180, 180, false, q);
                for (int k = 0; k < 8; k++) {
                    if (low && k > 0 && k < 4) continue;   // under the horizon
                    if (low && k % 4 == 0) continue;
                    double a = Math.PI / 4 * k;
                    float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                    c.drawLine(x + dx * s * .74f, cy + dy * s * .74f, x + dx * s, cy + dy * s, q);
                }
                if (low) c.drawLine(x - s, cy + s * .24f, x + s, cy + s * .24f, q);
            }
            q.setStyle(Paint.Style.FILL); q.setStrokeCap(Paint.Cap.BUTT);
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
