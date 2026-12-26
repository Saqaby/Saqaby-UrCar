package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * What the inner pages of «العصري» are made of (the owner: they too are to be shown another way, not in other colours):
 * a dock along the foot with the way back at the driver's end, round buttons, belts that slide sideways, and the
 * player as a large disc. The classic pages have none of it.
 */
final class Round {
    private Round() {}

    /** A hundredth of the height (of a 16:9 part of it on a narrower screen). */
    static float u(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.min(m.heightPixels / 100f, m.widthPixels / 170f);
    }
    static boolean right(Context c) { return Prefs.side(c).equals("right"); }

    /** A page: the ground, its stage (all but the foot) and the dock; the way back is the dock's first, at the driver's end. */
    static final class Page extends FrameLayout {
        final FrameLayout stage;
        final LinearLayout dock;
        final float u;
        Page(Context c, Ui.Theme th, Runnable back) {
            super(c);
            u = Round.u(c);
            setBackgroundColor(th.bg);
            setLayoutDirection(LAYOUT_DIRECTION_RTL);
            stage = new FrameLayout(c);
            LayoutParams l = new LayoutParams(-1, -1);
            l.bottomMargin = Math.round(17.4f * u);
            addView(stage, l);
            dock = new LinearLayout(c);
            dock.setLayoutDirection(right(c) ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
            dock.setGravity(Gravity.CENTER_VERTICAL);
            dock.setPadding(Math.round(1.3f * u), 0, Math.round(1.3f * u), 0);
            LayoutParams d = new LayoutParams(-1, Math.round(14.4f * u), Gravity.BOTTOM);
            d.leftMargin = d.rightMargin = d.bottomMargin = Math.round(1.6f * u);
            addView(dock, d);
            dress(th, back);
        }
        /** The dock emptied and coloured, with the way back in it. */
        void dress(Ui.Theme th, Runnable back) {
            dock.removeAllViews();
            dock.setBackground(Ui.box(th.slot > 0 ? th.panel2 : th.panel, 0, 20 * u));
            dock.addView(Round.ball(getContext(), Ui.Icon.BACK, th.sandInk, th.sand, 11.6f * u, "رجوع", back), gap(0));
        }
        LinearLayout.LayoutParams gap(float g) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Math.round(11.6f * u), Math.round(11.6f * u));
            l.setMarginStart(Math.round(g * u));
            return l;
        }
        void ball(int icon, Ui.Theme th, String name, Runnable r) { dock.addView(Round.ball(getContext(), icon, th.fg, Ui.mix(th.panel2, th.fg, .08f), 11.6f * u, name, r), gap(1.4f)); }
        /** A button with its word beside its sign. */
        LinearLayout word(int icon, String text, Ui.Theme th, boolean strong, Runnable r) {
            LinearLayout b = new LinearLayout(getContext());
            b.setLayoutDirection(LAYOUT_DIRECTION_RTL);
            b.setGravity(Gravity.CENTER);
            b.setPadding(Math.round(3 * u), 0, Math.round(3.4f * u), 0);
            b.setBackground(Ui.box(strong ? th.sand : Ui.mix(th.panel2, th.fg, .08f), 0, 20 * u));
            b.addView(new Ui.Icon(getContext(), icon, strong ? th.sandInk : th.fg), new LinearLayout.LayoutParams(Math.round(5 * u), Math.round(5 * u)));
            TextView t = Ui.text(getContext(), 3.3f * u, Ui.medium(getContext()), strong ? th.sandInk : th.fg);
            t.setText(text);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.setMarginStart(Math.round(1.4f * u));
            b.addView(t, tl);
            b.setOnClickListener(v -> r.run());
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, Math.round(11.6f * u));
            if (right(getContext())) l.rightMargin = Math.round(1.4f * u); else l.leftMargin = Math.round(1.4f * u);   // the button's own words run the other way: its start is not the dock's
            dock.addView(b, l);
            return b;
        }
        /** Words in the room the buttons leave: one line in the accent, one under it. */
        TextView[] say(Ui.Theme th) {
            LinearLayout b = new LinearLayout(getContext());
            b.setOrientation(LinearLayout.VERTICAL);
            b.setLayoutDirection(LAYOUT_DIRECTION_RTL);
            b.setGravity(Gravity.CENTER_VERTICAL);
            TextView a = Ui.text(getContext(), 4 * u, Ui.medium(getContext()), th.fg), s = Ui.text(getContext(), 2.7f * u, Ui.regular(getContext()), th.muted);
            for (TextView t : new TextView[]{a, s}) { t.setEllipsize(TextUtils.TruncateAt.END); b.addView(t, new LinearLayout.LayoutParams(-1, -2)); }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            l.leftMargin = l.rightMargin = Math.round(3 * u);
            dock.addView(b, l);
            return new TextView[]{a, s};
        }
    }

    static FrameLayout ball(Context c, int icon, int ink, int fill, float size, String name, Runnable r) {
        FrameLayout b = new FrameLayout(c);
        b.setBackground(Ui.box(fill, 0, size));
        int s = Math.round(size * .5f);
        b.addView(new Ui.Icon(c, icon, ink), new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        b.setContentDescription(name);
        b.setOnClickListener(v -> r.run());
        return b;
    }
    static TextView pill(Context c, Ui.Theme th, String text, boolean on, Runnable r) {
        float u = u(c);
        TextView t = Ui.text(c, 3.1f * u, Ui.medium(c), on ? th.sandInk : th.fg);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Math.round(3.4f * u), 0, Math.round(3.4f * u), 0);
        t.setBackground(Ui.box(on ? th.sand : th.panel, 0, 10 * u));
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, Math.round(8.6f * u));
        l.setMarginEnd(Math.round(1.2f * u));
        t.setLayoutParams(l);
        return t;
    }
    /** A colour of its own for the i-th thing of a list in «الزاهي», the accent in the others. */
    static int hue(Ui.Theme th, int i) { return Ui.vivid() ? Ui.tile(i % 6, th) : th.sand; }
    static int hueInk(Ui.Theme th) { return Ui.vivid() ? Ui.TILE_INK : th.sandInk; }

    /** Things in rows filled column by column from the right: it slides sideways under the finger. */
    static final class Belt extends HorizontalScrollView {
        final Cells cells;
        Belt(Context c, int rows, float cellW, float gap) {
            super(c);
            setLayoutDirection(LAYOUT_DIRECTION_RTL);
            setHorizontalScrollBarEnabled(false);
            setFillViewport(true);
            setClipToPadding(false);
            setFadingEdgeLength(Math.round(8 * u(c)));
            setHorizontalFadingEdgeEnabled(true);
            cells = new Cells(c, rows, Math.round(cellW), Math.round(gap));
            addView(cells, new LayoutParams(-2, -1));
        }
        /** Its column brought to the right edge, so that whole columns are seen. */
        void from(int i) {
            post(() -> { if (i >= 0 && i < cells.getChildCount()) scrollTo(cells.getChildAt(i).getRight() - getWidth(), 0); });
        }
        /** The i-th thing brought into the middle. */
        void show(int i) {
            post(() -> { if (i >= 0 && i < cells.getChildCount()) { View v = cells.getChildAt(i); scrollTo(v.getLeft() + v.getWidth() / 2 - getWidth() / 2, 0); } });
        }
    }
    static final class Cells extends ViewGroup {
        private final int rows, cw, gap;
        Cells(Context c, int rows, int cw, int gap) { super(c); this.rows = rows; this.cw = cw; this.gap = gap; }
        @Override protected void onMeasure(int ws, int hs) {
            int h = MeasureSpec.getSize(hs), n = getChildCount(), cols = (n + rows - 1) / rows, ch = (h - (rows - 1) * gap) / rows;
            for (int i = 0; i < n; i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            setMeasuredDimension(Math.max(cols * (cw + gap) - gap, MeasureSpec.getMode(ws) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(ws) : 0), h);
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                int x = r - l - (i / rows + 1) * (cw + gap) + gap, y = i % rows * (v.getMeasuredHeight() + gap);
                v.layout(x, y, x + cw, y + v.getMeasuredHeight());
            }
        }
    }

    /** A row that wraps to the next line when it runs out of room. */
    static final class Flow extends LinearLayout {
        Flow(android.content.Context c) { super(c); }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                measureChild(ch, MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = ch.getMeasuredWidth() + 14;
                if (x > 0 && x + cw - 14 > w) { x = 0; y += rowH + 12; rowH = 0; }
                x += cw; rowH = Math.max(rowH, ch.getMeasuredHeight());
            }
            setMeasuredDimension(w, y + rowH);
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw + 14 > w + 14) { x = 0; y += rowH + 12; rowH = 0; }
                ch.layout(w - x - cw, y, w - x, y + chh);   // right to left
                x += cw + 14; rowH = Math.max(rowH, chh);
            }
        }
    }
    /** Round things in staggered rows, as a honeycomb (the apps). */
    static final class Honey extends ViewGroup {
        private final int cw, ch;
        Honey(Context c, int cw, int ch) { super(c); this.cw = cw; this.ch = ch; }
        private int run(int w, boolean lay) {
            int cols = Math.max(2, w / cw), i = 0, y = 0, n = getChildCount();
            float step = w / (float) cols;
            for (int row = 0; i < n; row++, y += ch) {
                int in = row % 2 == 0 ? cols : cols - 1;
                for (int k = 0; k < in && i < n; k++, i++) {
                    View v = getChildAt(i);
                    int x = Math.round(w - (k + 1) * step - (row % 2 == 0 ? 0 : step / 2) + (step - cw) / 2);
                    if (lay) v.layout(x, y, x + cw, y + ch);
                    else v.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
                }
            }
            return y;
        }
        @Override protected void onMeasure(int ws, int hs) { int w = MeasureSpec.getSize(ws); setMeasuredDimension(w, run(w, false)); }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { run(r - l, true); }
    }

    // ---------------------------------------------------------------- the player
    /**
     * The library's player as a disc: its rim the time (blocks that light as it goes; a finger along the rim moves in
     * it), what plays in the middle with the pause, ±15 s beside it, and under it the stop and the podcasts' speed.
     * While nothing plays, the same disc goes on with the last one heard.
     */
    static final class Disc extends FrameLayout {
        private final Ui.Theme th;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final TextView title, sub, time, speed;
        private final FrameLayout main;
        private final Ui.Icon sign;
        private final View back, fwd, stop;
        private final int d;
        private float at = -1, drag = -1;
        private final String empty;
        Runnable changed = () -> { };

        Disc(Context c, Ui.Theme page, int slot, int d, String empty) {
            super(c);
            this.d = d; this.empty = empty;
            th = page.on(Ui.vivid() ? slot : Ui.SPEED);
            setWillNotDraw(false);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            title = Ui.text(c, d * .068f, Ui.display(c), th.fg);
            title.setSingleLine(false); title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END);
            title.setGravity(Gravity.CENTER);
            title.setLineSpacing(0, .9f);
            sub = Ui.text(c, d * .046f, Ui.regular(c), th.muted);
            sub.setEllipsize(TextUtils.TruncateAt.END); sub.setGravity(Gravity.CENTER);
            time = Ui.text(c, d * .05f, Ui.medium(c), th.sand);
            time.setTextDirection(TEXT_DIRECTION_LTR); time.setGravity(Gravity.CENTER);
            // the name in the middle of the disc with room for two whole lines (at the top they were cut: the owner)
            put(sub, .5f, .245f, .52f, .09f);
            put(title, .5f, .405f, .7f, .23f);
            float b = d * .2f, s = d * .14f;
            main = ball(c, Ui.Icon.PLAY, th.sandInk, th.sand, b, "تشغيل", () -> tap(l -> l.toggle(), true));
            sign = (Ui.Icon) main.getChildAt(0);
            int soft = Ui.mix(th.panel2, th.fg, .08f);
            back = ball(c, Ui.Icon.BACK15, th.fg, soft, s, "رجوع ١٥ ثانية", () -> tap(l -> l.skip(-15000), false));
            fwd = ball(c, Ui.Icon.FWD15, th.fg, soft, s, "تقديم ١٥ ثانية", () -> tap(l -> l.skip(15000), false));
            stop = ball(c, Ui.Icon.STOP, th.fg, soft, d * .105f, "إيقاف", () -> tap(l -> l.stop(), false));
            speed = Ui.text(c, d * .048f, Ui.medium(c), th.fg);
            speed.setGravity(Gravity.CENTER);
            speed.setBackground(Ui.box(soft, 0, s));
            speed.setContentDescription("سرعة التشغيل");
            speed.setOnClickListener(v -> tap(l -> l.nextSpeed(), false));
            put(main, .5f, .695f, .2f, .2f);
            put(back, .3f, .695f, .14f, .14f);
            put(fwd, .7f, .695f, .14f, .14f);
            put(time, .5f, .555f, .6f, .085f);
            put(stop, .43f, .857f, .105f, .105f);
            put(speed, .57f, .857f, .105f, .105f);
            update();
        }
        private void put(View v, float cx, float cy, float w, float h) {
            LayoutParams l = new LayoutParams(Math.round(w * d), Math.round(h * d), Gravity.TOP | Gravity.LEFT);
            l.leftMargin = Math.round((cx - w / 2) * d); l.topMargin = Math.round((cy - h / 2) * d);
            addView(v, l);
        }
        private static Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }
        private void tap(java.util.function.Consumer<Listen> what, boolean goOn) {
            Listen l = listen();
            if (l == null) return;
            if (l.on()) what.accept(l); else if (goOn && l.last() != null) PanelService.live.listenOn();
            update(); changed.run();
        }
        private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

        void update() {
            Listen l = listen();
            boolean on = l != null && l.on();
            String[] last = l == null || on ? null : l.last();
            int v = on ? VISIBLE : INVISIBLE;
            back.setVisibility(v); fwd.setVisibility(v); stop.setVisibility(v);
            speed.setVisibility(on && l.episode() ? VISIBLE : GONE);
            ((LayoutParams) stop.getLayoutParams()).leftMargin = Math.round((on && l.episode() ? .43f : .5f) * d - .0525f * d);
            main.setVisibility(on || last != null ? VISIBLE : GONE);
            int k = on && !l.paused() ? Ui.Icon.PAUSE : Ui.Icon.PLAY;
            if (sign.kind != k) sign.set(k, th.sandInk);
            main.setContentDescription(k == Ui.Icon.PAUSE ? "إيقاف مؤقت" : "تابع");
            if (on) {
                set(title, l.episode() ? Ui.ar(l.surah) : "سورة " + l.surah);
                set(sub, l.reciter);
                if (l.episode()) { float sp = l.speed(); set(speed, (sp == 1f ? "١" : sp == 1.5f ? "١٫٥" : "٢") + "×"); }
                int dur = l.duration();
                at = dur > 0 ? l.position() / (float) dur : 0;
                if (drag < 0) set(time, dur > 0 ? PlayerBar.time(l.position()) + " / " + PlayerBar.time(dur) : l.fetching ? "يُنزَّل…" : "يُحمَّل…");
            } else if (last != null) {
                boolean ep = !l.lastEpisode().isEmpty();
                set(title, ep ? PodcastActivity.label(last[0]) : "سورة " + last[0]);
                set(sub, last[1]);
                set(time, "تابع من " + last[2]);
                at = 0;
            } else { set(title, empty); set(sub, ""); set(time, ""); at = -1; }
            LayoutParams tl = (LayoutParams) title.getLayoutParams();   // the hint alone: in the very middle
            int top = Math.round((on || last != null ? .405f : .5f) * d - .115f * d);
            if (tl.topMargin != top) { tl.topMargin = top; title.setLayoutParams(tl); }
            invalidate();
        }

        /** Along the rim: to that part of what plays. The corners of the square take nothing. */
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return e.getActionMasked() == MotionEvent.ACTION_DOWN && rim(e); }
        private boolean rim(MotionEvent e) {
            double r = Math.hypot(e.getX() - d / 2f, e.getY() - d / 2f);
            Listen l = listen();
            return r > d * .39f && r < d * .52f && l != null && l.on() && l.duration() > 0;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            Listen l = listen();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (!rim(e)) return false;
                    getParent().requestDisallowInterceptTouchEvent(true);
                case MotionEvent.ACTION_MOVE: {
                    float a = (float) ((Math.toDegrees(Math.atan2(e.getX() - d / 2f, d / 2f - e.getY())) + 360) % 360) / 360;
                    if (drag > .75f && a < .25f) a = 1; else if (drag >= 0 && drag < .25f && a > .75f) a = 0;   // not over the top from one end to the other
                    drag = a;
                    if (l != null) set(time, PlayerBar.time(Math.round(a * l.duration())) + " / " + PlayerBar.time(l.duration()));
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (l != null && l.on() && drag >= 0) l.seekTo(Math.round(drag * l.duration()));
                case MotionEvent.ACTION_CANCEL:
                    drag = -1; update();
                    return true;
            }
            return false;
        }

        @Override protected void onDraw(Canvas c) {
            float r = d / 2f;
            int[] b = Ui.block(th);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff000000);   // whole, whatever the last drawing left
            p.setShader(new LinearGradient(0, 0, d, d, b[0], b[1], Shader.TileMode.CLAMP));
            c.drawCircle(r, r, r, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(th.fg); p.setAlpha(14); p.setStrokeWidth(d * .035f);
            for (int i = 1; i < 4; i++) c.drawCircle(r, r, r * (.2f + i * .17f), p);   // the record's grooves
            p.setAlpha(255);
            float ar = r * .89f, now = drag >= 0 ? drag : at;
            arc.set(r - ar, r - ar, r + ar, r + ar);
            p.setStrokeWidth(r * .1f);
            int n = 60;
            for (int i = 0; i < n; i++) {
                float t = i / (n - 1f);
                p.setColor(now > 0 && i < now * n ? Ui.heat(th, t) : th.line);
                c.drawArc(arc, -90 + i * 360f / n + .9f, 360f / n - 1.8f, false, p);
            }
        }
    }
}
