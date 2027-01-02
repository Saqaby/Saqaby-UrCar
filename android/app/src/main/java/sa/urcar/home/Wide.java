package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * The cards of «العصري» opened to the whole screen, each built another way than the classic's (Full, ClockFull):
 * «gauge», the speed under an arc as wide as the screen, the compass a ribbon sliding along the top; «clock», the hour
 * in giant numerals, the seconds lighting a frame round the screen, the day's prayers along an arc with the moment on
 * it; «quote», the words beside a large disc that says what they are and where they are from.
 */
final class Wide extends FrameLayout {
    private final String kind;
    private final boolean light;
    private final Runnable close, openNav;
    private final float u;
    private Ui.Theme th;
    private Round.Page page;
    private Face face;
    private TextView[] say;
    private Turn arrow;
    private TextView far;
    private LinearLayout turn;
    private TextView qText, qTitle, qSrc;
    private int ahead;
    private boolean over;
    // what the faces show
    private float speed, shown, bearing = -1, turned, qibla = -1, home = -1;
    private boolean known;
    private int limit;

    Wide(Context c, String kind, boolean light, Runnable close, Runnable openNav) {
        super(c);
        this.kind = kind; this.light = light; this.close = close; this.openNav = openNav;
        u = Round.u(c);
        setClickable(true);
        setOnClickListener(v -> close.run());
        build(kind.equals("gauge") ? Ui.SPEED : kind.equals("clock") ? Ui.CLOCK : Ui.QUOTE);
        fill();
    }
    private void build(int slot) {
        removeAllViews();
        Context c = getContext();
        th = new Ui.Theme(light).on(slot);
        page = new Round.Page(c, th, close);
        if (kind.equals("quote")) page.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, Ui.block(th)));   // its shape is the disc
        else Ui.ground(page, th);
        addView(page, new LayoutParams(-1, -1));
        if (kind.equals("quote")) { quote(c); return; }
        face = new Face(c);
        page.addView(face, 0, new LayoutParams(-1, -1));
        if (kind.equals("clock")) {   // no dock: the frame of seconds runs all round; the way back alone in the driver's corner
            View back = page.dock.getChildAt(0);
            page.dock.removeAllViews();
            page.removeView(page.dock);
            int s = Math.round(11.6f * u);
            LayoutParams l = new LayoutParams(s, s, Gravity.BOTTOM | (Round.right(c) ? Gravity.RIGHT : Gravity.LEFT));
            l.leftMargin = l.rightMargin = l.bottomMargin = Math.round(6 * u);
            page.addView(back, l);
            return;
        }
        turn = new LinearLayout(c);   // the turn, large, beside the speed (the limit's sign is on its other side)
        turn.setOrientation(LinearLayout.VERTICAL);
        turn.setGravity(Gravity.CENTER);
        turn.setVisibility(GONE);
        turn.setOnClickListener(v -> NotiListener.openNav(getContext()));
        arrow = new Turn(c);
        turn.addView(arrow, new LinearLayout.LayoutParams(Math.round(22 * u), Math.round(22 * u)));
        far = Ui.text(c, 7.4f * u, Ui.display(c), th.fg);
        far.setGravity(Gravity.CENTER);
        turn.addView(far, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Math.round(1.4f * u); }});
        LayoutParams wl = new LayoutParams(Math.round(34 * u), Math.round(36 * u), Gravity.TOP | Gravity.LEFT);
        wl.leftMargin = Math.round(getResources().getDisplayMetrics().widthPixels / 2f - 63 * u);
        wl.topMargin = Math.round(46 * u);
        page.addView(turn, wl);
        say = page.say(th);
        ((View) say[0].getParent()).setOnClickListener(v -> { if (NotiListener.navigating()) NotiListener.openNav(getContext()); });
        page.word(Ui.Icon.MAP, "الملاحة", th, true, openNav);
    }

    // ---------------------------------------------------------------- the words of the hour
    private void quote(Context c) {
        View disc = new QuoteDisc(c);
        int d = Math.round(74 * u);
        boolean left = !Round.right(c);
        LayoutParams dl = new LayoutParams(d, d, Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
        dl.leftMargin = dl.rightMargin = Math.round(-20 * u);
        page.stage.setClipChildren(false);
        page.stage.addView(disc, dl);
        LinearLayout in = new LinearLayout(c);   // on the disc: what it is, and its source
        in.setOrientation(LinearLayout.VERTICAL);
        in.setGravity(Gravity.CENTER);
        qTitle = Ui.text(c, 5 * u, Ui.display(c), 0);
        qTitle.setSingleLine(false); qTitle.setGravity(Gravity.CENTER);
        qSrc = Ui.text(c, 2.9f * u, Ui.regular(c), 0);
        qSrc.setSingleLine(false); qSrc.setMaxLines(4); qSrc.setGravity(Gravity.CENTER);
        in.addView(qTitle, new LinearLayout.LayoutParams(-1, -2));
        in.addView(qSrc, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Math.round(1.6f * u); }});
        Ui.Theme s = discTheme();
        qTitle.setTextColor(s.sand); qSrc.setTextColor(s.fg);
        LayoutParams il = new LayoutParams(Math.round(38 * u), -2, Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
        il.leftMargin = il.rightMargin = Math.round(5 * u);
        il.topMargin = Math.round(9 * u);
        page.stage.addView(in, il);
        qText = Ui.text(c, 6.4f * u, Ui.calm(c), th.fg);
        qText.setSingleLine(false);
        qText.setLineSpacing(0, 1.35f);
        qText.setTextDirection(TEXT_DIRECTION_RTL);
        qText.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        LayoutParams tl = new LayoutParams(-1, -1);
        int near = Math.round(60 * u), far = Math.round(7 * u);
        tl.leftMargin = left ? near : far; tl.rightMargin = left ? far : near;
        tl.topMargin = Math.round(4 * u);
        page.stage.addView(qText, tl);
        page.dock.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        page.word(Ui.Icon.NEXTUP, "التالي", th, true, () -> { ahead++; fill(); });
    }
    private Ui.Theme discTheme() { return new Ui.Theme(light).on(Ui.vivid() ? Ui.PRAYER : Ui.SPEED); }
    private final class QuoteDisc extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        QuoteDisc(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            Ui.Theme s = discTheme();
            int[] b = Ui.block(s);
            float r = getWidth() / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff000000);   // whole, whatever the last drawing left
            p.setShader(new android.graphics.LinearGradient(0, 0, 0, 2 * r, b[0], b[1], android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(r, r, r, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setColor(s.fg); p.setAlpha(18); p.setStrokeWidth(r * .06f);
            for (int i = 1; i < 4; i++) c.drawCircle(r, r, r * (.36f + i * .18f), p);
            p.setAlpha(255); p.setStyle(Paint.Style.FILL); p.setColor(s.sand);
            // «, large, over the words
            p.setTypeface(Ui.display(getContext())); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(r * .62f);
            float x = (Round.right(getContext()) ? 2 * r - 44 * u : 44 * u);
            c.drawText("«", x, r * .7f, p);
        }
    }

    // ---------------------------------------------------------------- what they show
    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private void fill() {
        PanelService s = PanelService.live;
        if (kind.equals("clock")) { face.invalidate(); return; }
        if (s == null) return;
        if (kind.equals("quote")) {
            String[] q = s.quoteNow(ahead);
            set(qTitle, q[0]); set(qText, q[1]); set(qSrc, q[2]);
            int n = q[1].length();
            boolean said = Quotes.salaf(q);   // a saying of the salaf in ruq'a (the owner); the verse and the hadith in their own hand
            qText.setTypeface(said ? Ui.ruqaa(getContext()) : Ui.calm(getContext()));
            qText.setIncludeFontPadding(said);
            qText.setLineSpacing(0, said ? 1.05f : 1.35f);
            qText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, u * (said ? (n > 150 ? 6.4f : n > 90 ? 7.8f : 9.2f) : n > 260 ? 4.3f : n > 180 ? 5.1f : n > 110 ? 6.2f : 7.8f));
            return;
        }
        float[] d = s.driveNow();
        speed = Math.max(0, d[0]); known = d[0] >= 0; limit = Math.round(d[3]);
        bearing = d[1] >= 0 ? d[1] : bearing; qibla = d[2]; home = s.homeBearing();
        boolean now = limit > 0 && speed > limit - (over ? 3 : 0);   // back only when clearly under
        if (now != over) { over = now; build(now ? Ui.OVER : Ui.SPEED); }
        boolean nav = NotiListener.navigating();
        if (nav) {
            String step = NotiListener.navStep, eta = NotiListener.navEta;
            set(say[0], step.isEmpty() ? "الملاحة تعمل" : step);
            set(say[1], eta);
            arrow.set(NotiListener.navIcon, th.sand);
            set(far, NotiListener.navDist);
            turn.setVisibility(VISIBLE);
        } else {
            turn.setVisibility(GONE);
            String t = PanelService.join(s.tripNow(), s.homeNow());
            set(say[0], t.isEmpty() ? "الرحلة تبدأ مع السير" : t);
            set(say[1], qiblaWords());
        }
        say[1].setVisibility(say[1].length() == 0 ? GONE : VISIBLE);
        face.invalidate();
    }
    private String qiblaWords() {
        if (bearing < 0) return "القبلة " + Ui.ar(Math.round(qibla)) + "° من الشمال";
        int rel = Math.round(((qibla - bearing) % 360 + 360) % 360);
        return rel <= 15 || rel >= 345 ? "القبلة أمام السيارة" : rel >= 165 && rel <= 195 ? "القبلة خلف السيارة"
                : rel < 180 ? "القبلة يمين السيارة بـ" + Ui.ar(rel) + "°" : "القبلة يسار السيارة بـ" + Ui.ar(360 - rel) + "°";
    }
    private final Runnable tick = new Runnable() { @Override public void run() { fill(); postDelayed(this, kind.equals("clock") ? 1000 - System.currentTimeMillis() % 1000 : 250); } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tick); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

    // ---------------------------------------------------------------- the faces
    private final class Face extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        Face(Context c) { super(c); t.setTextAlign(Paint.Align.CENTER); }
        @Override protected void onDraw(Canvas c) { if (kind.equals("clock")) clock(c); else gauge(c); }
        private void text(Canvas c, String s, float x, float y, float size, int color, android.graphics.Typeface f) {
            t.setTypeface(f); t.setTextSize(size); t.setColor(color); t.setStyle(Paint.Style.FILL);
            c.drawText(s, x, y, t);
        }

        private void gauge(Canvas c) {
            Context x0 = getContext();
            shown += (speed - shown) * .3f;
            float want = bearing < 0 ? 0 : bearing, diff = ((want - turned) % 360 + 540) % 360 - 180;
            turned = (turned + diff * .25f + 360) % 360;
            if (Math.abs(speed - shown) > .3f || Math.abs(diff) > .4f) postInvalidateDelayed(40);
            float w = getWidth(), h = getHeight();
            // ---- the compass: a ribbon along the top, what lies ahead in its middle
            float rh = 12.5f * u, ry = 1.6f * u, per = w / 200f;   // 200° of the round across the screen
            q.setStyle(Paint.Style.FILL); q.setColor(0x2e000000);
            c.drawRoundRect(new RectF(1.6f * u, ry, w - 1.6f * u, ry + rh), rh / 2, rh / 2, q);
            c.save();
            Path clip = new Path();
            clip.addRoundRect(new RectF(1.6f * u, ry, w - 1.6f * u, ry + rh), rh / 2, rh / 2, Path.Direction.CW);
            c.clipPath(clip);
            String[] names = {"شمال", "ش ق", "شرق", "ج ق", "جنوب", "ج غ", "غرب", "ش غ"};
            for (int a = 0; a < 360; a += 5) {
                float px = x(a, per, w);
                if (px < -60 * u || px > w + 60 * u) continue;
                if (a % 45 == 0) text(c, names[a / 45], px, ry + rh * .64f, (a % 90 == 0 ? 5 : 3.4f) * u, a == 0 ? th.sand : a % 90 == 0 ? th.fg : th.muted, a % 90 == 0 ? Ui.display(x0) : Ui.medium(x0));
                else if (a % 45 != 5 && a % 45 != 40 || a % 90 > 45 && a % 90 < 45) {
                    q.setColor(th.muted); q.setAlpha(150);
                    c.drawRoundRect(new RectF(px - .2f * u, ry + rh * .38f, px + .2f * u, ry + rh * .62f), u, u, q);
                    q.setAlpha(255);
                }
            }
            if (home >= 0) sign(c, x(Drive.apart(home, qibla, 11), per, w), ry + rh / 2, 0xff2fe3a4);
            if (qibla >= 0) Drive.kaaba(c, x(qibla, per, w), ry + rh / 2, 2.9f * u);
            c.restore();
            q.setColor(th.fg);
            Path m = new Path();   // the car's mark under the middle
            m.moveTo(w / 2, ry + rh - .6f * u); m.lineTo(w / 2 + 2.2f * u, ry + rh + 2.8f * u); m.lineTo(w / 2 - 2.2f * u, ry + rh + 2.8f * u); m.close();
            c.drawPath(m, q);
            // ---- the speed: blocks along an arc as wide as the screen
            float base = 82 * u, rx = w / 2 - 9 * u, rr = 58 * u;
            int n = 56;
            for (int i = 0; i < n; i++) {
                float f = i / (n - 1f);
                double a = Math.PI * (1 - f);
                float ex = w / 2 + (float) Math.cos(a) * rx, ey = base - (float) Math.sin(a) * rr;
                // the normal of the ellipse there: the block stands across the arc
                float deg = (float) Math.toDegrees(Math.atan2(Math.cos(a) / rx, Math.sin(a) / rr));
                boolean lit = shown > 0 && f * 220 < shown;
                c.save();
                c.translate(ex, ey); c.rotate(deg);
                q.setColor(lit ? Ui.heat(th, f) : th.line);
                float bw = 1.05f * u, bh = (lit ? 5.4f : 3.6f) * u;
                c.drawRoundRect(new RectF(-bw, -bh, bw, bh), .8f * u, .8f * u, q);
                c.restore();
            }
            for (int v = 20; v < 220; v += 40) {
                double a = Math.PI * (1 - v / 220.0);
                text(c, Ui.ar(v), w / 2 + (float) Math.cos(a) * (rx - 11 * u), base - (float) Math.sin(a) * (rr - 9.4f * u) + 1.4f * u, 3.8f * u, th.muted, Ui.medium(x0));
            }
            String s = known ? Ui.ar(Math.round(speed)) : "—";
            text(c, s, w / 2, 71 * u, 40 * u, th.fg, Ui.display(x0));
            text(c, "كم/س", w / 2, 79.5f * u, 4.4f * u, th.muted, Ui.medium(x0));
            if (limit > 0) { t.setTypeface(Ui.display(x0)); Drive.Sign.draw(c, t, w / 2 + 44 * u, 67 * u, 8.4f * u, limit); }
        }
        private float x(float deg, float per, float w) { return w / 2 + (((deg - turned) % 360 + 540) % 360 - 180) * per; }
        private void sign(Canvas c, float x, float y, int color) {
            q.setStyle(Paint.Style.FILL); q.setColor(Ui.TILE_INK); c.drawCircle(x, y, 4.6f * u, q);
            Drive.house(c, x, y, 2.6f * u, color);
        }

        private void clock(Canvas c) {
            Context x0 = getContext();
            float w = getWidth(), h = getHeight();
            long now = System.currentTimeMillis();
            Calendar k = Calendar.getInstance();
            k.setTimeInMillis(now);
            int sec = k.get(Calendar.SECOND);
            // ---- the seconds: sixty blocks round the screen, clockwise from the middle of the top
            Path frame = new Path();
            float in = 2.6f * u, r = 8 * u;
            frame.moveTo(w / 2, in); frame.lineTo(w - in - r, in);
            frame.arcTo(new RectF(w - in - 2 * r, in, w - in, in + 2 * r), -90, 90);
            frame.lineTo(w - in, h - in - r); frame.arcTo(new RectF(w - in - 2 * r, h - in - 2 * r, w - in, h - in), 0, 90);
            frame.lineTo(in + r, h - in); frame.arcTo(new RectF(in, h - in - 2 * r, in + 2 * r, h - in), 90, 90);
            frame.lineTo(in, in + r); frame.arcTo(new RectF(in, in, in + 2 * r, in + 2 * r), 180, 90);
            frame.lineTo(w / 2, in);
            android.graphics.PathMeasure pm = new android.graphics.PathMeasure(frame, false);
            float step = pm.getLength() / 60;
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(1.9f * u); q.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i < 60; i++) {
                Path b = new Path();
                pm.getSegment(i * step + step * .14f, (i + 1) * step - step * .14f, b, true);
                q.setColor(i <= sec ? Ui.heat(th, i / 59f) : th.line);
                c.drawPath(b, q);
            }
            // ---- the hour
            String[] hm = Ui.clock12(k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE)).split(" ");
            t.setTypeface(Ui.display(x0)); t.setTextSize(43 * u);
            float half = t.measureText(hm[0]) / 2;
            text(c, hm[0], w / 2, 41 * u, 43 * u, th.fg, Ui.display(x0));
            text(c, hm[1], w / 2 - half - 7 * u, 41 * u, 9 * u, th.sand, Ui.display(x0));
            String g = Day.gregText(now);
            int comma = g.indexOf('،');
            text(c, Day.weekday(now) + "  ·  " + Day.hijriText(now), w / 2, 53.5f * u, 5.6f * u, th.sand, Ui.medium(x0));
            text(c, comma > 0 ? g.substring(comma + 1).trim() : g, w / 2, 60 * u, 3.6f * u, th.muted, Ui.regular(x0));
            // ---- the day: the five prayers along an arc from the right, the moment a sun (a moon by night) on it
            PanelService s = PanelService.live;
            if (s == null) return;
            Object[] d = s.dayPath();
            String[] name = (String[]) d[0], at = (String[]) d[1];
            float pos = (Float) d[2], rx = w * .31f, ry = 13 * u, cy = 83 * u;
            q.setStrokeWidth(.8f * u); q.setStrokeCap(Paint.Cap.ROUND);
            Path past = new Path(), all = new Path();
            for (int i = 0; i <= 60; i++) {
                float f = -.5f + i / 60f * 5;
                float[] e = on(f, w, cy, rx, ry);
                if (i == 0) { all.moveTo(e[0], e[1]); past.moveTo(e[0], e[1]); } else { all.lineTo(e[0], e[1]); if (f <= pos) past.lineTo(e[0], e[1]); }
            }
            q.setColor(th.line); c.drawPath(all, q);
            q.setColor(th.sand); c.drawPath(past, q);
            q.setStyle(Paint.Style.FILL);
            int next = pos >= 4 ? -1 : (int) Math.floor(pos) + 1;
            for (int i = 0; i < 5; i++) {
                float[] e = on(i, w, cy, rx, ry);
                boolean hot = i == next;
                q.setColor(i <= pos || hot ? th.sand : th.muted);
                c.drawCircle(e[0], e[1], (hot ? 1.9f : 1.3f) * u, q);
                text(c, name[i], e[0], e[1] + 6 * u, 3.1f * u, hot ? th.sand : th.muted, Ui.medium(x0));
                text(c, at[i], e[0], e[1] + 10.6f * u, 4.2f * u, hot ? th.sand : th.fg, Ui.display(x0));
            }
            float[] e = on(pos, w, cy, rx, ry);
            q.setColor(th.fg); c.drawCircle(e[0], e[1], 2.9f * u, q);
            q.setColor(th.foot); c.drawCircle(e[0], e[1], 2.2f * u, q);
            q.setColor(th.sand); c.drawCircle(e[0], e[1], 1.5f * u, q);
        }
        private float[] on(float i, float w, float cy, float rx, float ry) {
            float f = (i - 2) / 2;   // -1 at the dawn, 1 at the night prayer
            return new float[]{w / 2 - f * rx, cy - ry * (1 - f * f * .8f)};
        }
    }
}
