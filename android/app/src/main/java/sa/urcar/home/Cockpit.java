package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The home screen of «العصري»: the same contents in another structure (the owner asked for a new build, not new
 * colours). One large wheel in the middle: the speed, with the compass as its turning rim. Round it four wings cut to
 * the wheel's curve: the clock and the prayer on the driver's side, the sounds and the word of the hour (or the
 * navigation's next step) on the other. Across the foot a dock of round buttons.
 *
 * Panel and Drive are still built and still filled by PanelService every second: their texts and buttons are taken out
 * of their cards and placed here, so nothing about what is shown is written twice.
 */
final class Cockpit extends FrameLayout {
    private final Panel p;
    private final Drive d;
    private final float u;                // a hundredth of the height
    private final int w, h;
    private final float cx, cy, hub, bite; // the wheel's centre and radius, and the cut round it
    private final float edge, wingH;
    private final Wing[] wings = new Wing[4];   // clock, prayer, sounds, word
    private final Hub wheel;
    private final LinearLayout dock;

    Cockpit(Context c, Panel p, Drive d, int w, int h, boolean driverRight, Panel.Actions act, Runnable openGauge, Runnable openQuote) {
        super(c);
        this.p = p; this.d = d; this.w = w; this.h = h;
        u = h / 100f;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        edge = 1.6f * u;
        float dockH = 14.6f * u, area = h - 2 * edge - dockH - 1.6f * u, gap = 1.4f * u;
        cx = w / 2f; cy = edge + area / 2;
        hub = Math.min(area / 2 * .875f, w * .2f);
        bite = hub + 1.5f * u;
        wingH = (area - gap) / 2;
        for (int i = 0; i < 4; i++) {
            boolean left = (i < 2) != driverRight, top = i % 2 == 0;
            Wing wg = new Wing(c, new int[]{Ui.CLOCK, Ui.PRAYER, Ui.SOUND, Ui.QUOTE}[i], left, top);
            wings[i] = wg;
            float ww = w / 2f - edge - gap / 2;
            LayoutParams l = new LayoutParams(Math.round(ww), Math.round(wingH));
            l.leftMargin = Math.round(left ? edge : w / 2f + gap / 2);
            l.topMargin = Math.round(top ? edge : edge + wingH + gap);
            addView(wg, l);
        }
        wheel = new Hub(c);
        int side = Math.round(hub * 2);
        LayoutParams wl = new LayoutParams(side, side);
        wl.leftMargin = Math.round(cx - hub); wl.topMargin = Math.round(cy - hub);
        addView(wheel, wl);
        d.dial.mirror = wheel; d.compass.mirror = wheel;
        wheel.setOnClickListener(v -> openGauge.run());

        dock = new LinearLayout(c);
        LayoutParams dl = new LayoutParams(Math.round(w - 2 * edge), Math.round(dockH), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dl.bottomMargin = Math.round(edge);
        addView(dock, dl);

        clock(wings[0], act);
        prayer(wings[1]);
        sounds(wings[2]);
        word(wings[3], openQuote);
        wheelTexts();
        dock(driverRight);
        p.paintRadio(false);   // the library's name was made just now, after Panel had given its colours: by night nothing else would colour it
        p.look = d.look = this::paint;
        paint();
    }
    private int px(float v) { return Math.round(v * u); }
    private static <V extends View> V take(V v) { if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v); return v; }
    private static void size(TextView t, float px) { t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px); }
    private LinearLayout row() {
        LinearLayout r = new LinearLayout(getContext());
        r.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }
    private static LinearLayout.LayoutParams wrap(int start) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(start);
        return l;
    }
    private View space() { View v = new View(getContext()); v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1)); return v; }

    // ---------------------------------------------------------------- the four wings
    private void clock(Wing g, Panel.Actions act) {
        LinearLayout a = row(), b = row(), c = row(), e = row();
        size(p.clock, px(14)); size(p.secs, px(4.4f)); size(p.ap, px(4));
        a.addView(take(p.clock), wrap(0));
        LinearLayout sa = new LinearLayout(getContext());   // the seconds over «ص/م», beside the hour
        sa.setOrientation(LinearLayout.VERTICAL);
        sa.addView(take(p.secs), new LinearLayout.LayoutParams(-2, -2));
        sa.addView(take(p.ap), new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(-1.4f); }});
        a.addView(sa, wrap(px(1.4f)));
        size(p.hijri, px(3.8f)); size(p.temp, px(5)); size(p.greg, px(2.9f)); size(p.place, px(3));
        b.addView(take(p.hijri), wrap(0)); b.addView(space());
        b.addView(take(p.wxIcon), new LinearLayout.LayoutParams(px(5), px(5))); b.addView(take(p.temp), wrap(px(.8f)));
        c.addView(take(p.greg), wrap(0)); c.addView(space());
        c.addView(take(p.pinIcon), new LinearLayout.LayoutParams(px(3), px(3))); c.addView(take(p.place), wrap(px(.6f)));
        e.addView(take(p.ramRow), wrap(0)); e.addView(take(p.ram), wrap(0));
        size(p.ram, px(2.8f));
        g.put(a, 1, 15.5f); g.put(b, 17, 6.6f); g.put(c, 23.6f, 5.4f); g.put(e, 29.8f, 7);
        g.setOnClickListener(v -> act.clock());
    }
    private void prayer(Wing g) {
        LinearLayout tabs = take(p.tabs);
        tabs.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        g.put(tabs, 1.6f, 6.4f);
        FrameLayout pages = new FrameLayout(getContext());
        Wing.Rows r = g.rows();
        LinearLayout a = row(), b = row(), days = row();
        size(p.nm, px(7.6f)); size(p.tm, px(4.4f)); size(p.cd, px(4.2f)); size(p.bar, px(3.8f));
        a.addView(take(p.nm), wrap(0)); a.addView(space()); a.addView(take(p.tm), wrap(0));
        b.addView(take(p.cd), wrap(0));
        for (int i = 0; i < 5; i++) {
            size(p.dayNames[i], px(2.7f)); size(p.dayTimes[i], px(3.4f));
            days.addView(take(p.dayCells[i]), new LinearLayout.LayoutParams(0, -2, 1));
        }
        r.put(a, 6.8f, 11.4f); r.put(b, 16.8f, 6.4f);
        r.put(take(p.bar), 19, 5.8f);   // the adhan or the iqama is near: a lit line clear of the name over it; the wait's own line gives it its room
        r.put(take(p.way), 24, 1.3f); r.put(days, 26.2f, 11.2f);
        p.prayerPage = r;
        LinearLayout music = take(p.musicPage);
        pages.addView(r, new LayoutParams(-1, -1));
        FrameLayout.LayoutParams ml = new LayoutParams(Math.round(g.room(8.2f * u, 37 * u)), -1);
        ml.gravity = g.left ? Gravity.LEFT : Gravity.RIGHT;
        ml.leftMargin = ml.rightMargin = px(2.6f);
        ml.topMargin = px(8.2f);
        music.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        pages.addView(music, ml);
        g.addView(pages, 0, new LayoutParams(-1, -1));
        g.setOnTouchListener(p.swipe());
        p.showPage(Prefs.page(getContext()).equals("m") ? "m" : "p");
    }
    private void sounds(Wing g) {
        // three bars, each as long as the curve leaves it: the radio, the khatma, the library
        TextView lt = p.libText = Ui.text(getContext(), px(3.6f), Ui.medium(getContext()), 0);
        lt.setText("المكتبة الصوتية");
        p.libBtn.setGravity(Gravity.CENTER_VERTICAL);
        p.libBtn.addView(lt, wrap(px(1.8f)));
        size(p.rT, px(3.6f)); size(p.kT, px(3.6f)); size(p.rF, px(2.7f)); size(p.kF, px(2.7f));
        LinearLayout[] b = {p.radioBtn, p.kBtn, p.libBtn};
        Ui.Icon[] ic = {p.rIcon, p.kIcon, p.libIcon};
        for (int i = 0; i < 3; i++) {
            take(b[i]).setLayoutDirection(LAYOUT_DIRECTION_RTL);
            b[i].setPadding(px(3), 0, px(3), 0);
            ic[i].setLayoutParams(new LinearLayout.LayoutParams(px(5.4f), px(5.4f)));
            g.put(b[i], 2.2f + i * 11.9f, 10.8f);
        }
    }
    private void word(Wing g, Runnable openQuote) {
        Context c = getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        // what matters now comes first: the alert, the guessed way; under them the next step, or the word of the hour
        d.alert.setSingleLine(false); d.alert.setMaxLines(2); size(d.alert, px(3));
        d.alert.setLineSpacing(0, .84f);
        d.alertBox.setPadding(px(2.4f), px(1.4f), px(2.4f), px(1.4f));
        d.alertBox.setMinimumHeight(px(7.4f));
        size(d.suggestText, px(3.6f));
        box.addView(take(d.alertBox), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.8f); }});
        box.addView(take(d.suggestBox), new LinearLayout.LayoutParams(-1, px(8)) {{ bottomMargin = px(1.8f); }});
        box.addView(take(d.navBox), new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout q = d.wordBox = new LinearLayout(c);
        q.setOrientation(LinearLayout.VERTICAL);
        size(d.qTitle, px(2.9f));
        q.addView(take(d.qTitle), new LinearLayout.LayoutParams(-2, -2));
        d.qText.setLineSpacing(0, 1.02f);
        q.addView(take(d.qText), new LinearLayout.LayoutParams(-1, 0, 1));
        box.addView(q, new LinearLayout.LayoutParams(-1, 0, 1));
        g.put(box, 2, 29.6f);
        LinearLayout foot = row();
        size(d.qSrc, px(2.45f));
        d.qSrc.setSingleLine(false); d.qSrc.setMaxLines(2); d.qSrc.setLineSpacing(0, .82f);   // the source whole, on two lines if need be
        d.qSrc.setEllipsize(android.text.TextUtils.TruncateAt.END);
        foot.addView(take(d.qSrc), new LinearLayout.LayoutParams(0, -2, 1));
        size(d.remind, px(2.6f));
        foot.addView(take(d.remind), wrap(px(1)));
        g.put(foot, 31, 7.4f);
        d.wingLook = () -> {   // the next step, or a line over the words: the wing down to its foot is theirs, without the title and the source
            boolean line = d.alertBox.getVisibility() == VISIBLE || d.suggestBox.getVisibility() == VISIBLE, all = line || d.navBox.getVisibility() == VISIBLE;
            foot.setVisibility(all ? GONE : VISIBLE);
            d.qTitle.setVisibility(line ? GONE : VISIBLE);
            LayoutParams l = (LayoutParams) box.getLayoutParams();
            int tall = px(all ? 35.4f : 29.6f);
            if (l.height != tall) { l.height = tall; box.setLayoutParams(l); }
        };
        g.setOnClickListener(v -> openQuote.run());
    }
    private void wheelTexts() {
        size(d.heading, px(3.6f)); size(d.trip, px(2.5f));
        d.trip.setSingleLine(false); d.trip.setMaxLines(2);
        LayoutParams a = new LayoutParams(Math.round(hub), -2), b = new LayoutParams(Math.round(hub * .92f), -2);
        a.leftMargin = Math.round(cx - hub / 2); a.topMargin = Math.round(cy - hub * .56f);
        b.leftMargin = Math.round(cx - hub * .46f); b.topMargin = Math.round(cy + hub * .45f);
        addView(take(d.heading), a);
        addView(take(d.trip), b);
    }

    // ---------------------------------------------------------------- the dock
    private void dock(boolean driverRight) {
        dock.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(px(1.4f), 0, px(1.4f), 0);
        View[] apps = p.keys, go = {d.navCell, d.placesCell, d.destViews[3], d.destViews[2], d.destViews[1], d.destViews[0]};
        View[] first = driverRight ? go : apps, second = driverRight ? apps : go;
        for (View v : first) round(v);
        View line = new View(getContext());
        line.setTag("line");
        dock.addView(line, new LinearLayout.LayoutParams(2, px(7)));
        for (View v : second) round(v);
        // the mosque's distance under its sign: a round button has no room beside it
        LinearLayout m = d.destViews[2];
        m.setOrientation(LinearLayout.VERTICAL);
        size(d.mosqueKm, px(2.5f));
        d.mosqueKm.setLayoutParams(new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(-.8f); }});
    }
    private void round(View v) {
        FrameLayout f = new FrameLayout(getContext());
        int s = px(12);
        f.addView(take(v), new LayoutParams(s, s, Gravity.CENTER));
        dock.addView(f, new LinearLayout.LayoutParams(0, -1, 1));
        if (v == d.placesCell) d.placesHold = f;   // no places yet: its room goes with it
        if (v == d.placesCell) f.setVisibility(v.getVisibility());
        ViewGroup g = (ViewGroup) v;
        if (g.getChildAt(0) instanceof Ui.Icon) g.getChildAt(0).setLayoutParams(new LinearLayout.LayoutParams(px(6), px(6)));
    }

    /** By night the wheel is light (the owner's wish); by day, and over the limit, it is the block's own colour. */
    private static boolean light(Ui.Theme s) { return !s.day && s.slot != Ui.OVER; }
    /**
     * Its ground: the night's accent brought to one middling lightness. Not nearer to white: the owner's screen, from the
     * driver's seat, shows near-white as a dull violet (155), while the green navigation button beside it shows bright.
     */
    private static int ground() {
        int c = Ui.vivid() ? 0xff8cc3e4 : new Ui.Theme(false).sand;
        for (int i = 0; i < 60 && luma(c) < 160; i++) c = Ui.mix(c, 0xffffffff, .03f);
        for (int i = 0; i < 60 && luma(c) > 178; i++) c = Ui.mix(c, 0xff000000, .02f);
        return c;
    }
    private static float luma(int c) { return .299f * Color.red(c) + .587f * Color.green(c) + .114f * Color.blue(c); }
    void paint() {
        Ui.Theme th = new Ui.Theme(p.isDay());
        setBackgroundColor(th.bg);
        for (Wing g : wings) g.look(th.on(g.slot));
        dock.setBackground(Ui.box(th.panel, 0, px(20)));
        dock.findViewWithTag("line").setBackgroundColor(th.line);
        if (light(d.ts)) { Ui.Theme k = new Ui.Theme(true); d.trip.setTextColor(k.fg); d.heading.setTextColor(k.fg); }   // dark letters on the light wheel
        wheel.invalidate();
    }

    // ---------------------------------------------------------------- the shapes
    /** A panel with the wheel's curve cut out of its inner corner; its rows reach as far as the curve lets them. */
    private final class Wing extends FrameLayout {
        final int slot;
        final boolean left, top;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path();
        Wing(Context c, int slot, boolean left, boolean top) {
            super(c);
            this.slot = slot; this.left = left; this.top = top;
            setWillNotDraw(false);
            ring.setStyle(Paint.Style.STROKE);
        }
        /** The wheel's centre in this wing's own coordinates. */
        private float ox() { return left ? cx - edge : cx - (w / 2f + .7f * u); }
        private float oy() { return top ? cy - edge : cy - (edge + wingH + 1.4f * u); }
        /** The free width between two heights (px): from the outer edge to the curve at its nearest. */
        float room(float y1, float y2) {
            float near = top ? oy() - y2 : y1 - oy();
            float r = bite + 1.6f * u, cut = near < r ? (float) Math.sqrt(r * r - near * near) : 0;
            return Math.min(w / 2f - edge - .7f * u - 5.2f * u, w / 2f - edge - cut - 2.6f * u);
        }
        LayoutParams at(float y, float hh) {
            LayoutParams l = new LayoutParams(Math.round(room(y * u, (y + hh) * u)), Math.round(hh * u), Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT));
            l.topMargin = Math.round(y * u);
            l.leftMargin = l.rightMargin = Math.round(2.6f * u);
            return l;
        }
        void put(View v, float y, float hh) { addView(v, at(y, hh)); }
        /** A page of rows on this wing, as a LinearLayout because Panel turns its pages so. */
        final class Rows extends LinearLayout {
            private final FrameLayout in = new FrameLayout(getContext());
            Rows() { super(Wing.this.getContext()); addView(in, new LinearLayout.LayoutParams(-1, -1)); }
            void put(View v, float y, float hh) { in.addView(v, at(y, hh)); }
        }
        Rows rows() { return new Rows(); }
        void look(Ui.Theme t) {
            int[] b = Ui.block(t);
            fill.setShader(new LinearGradient(left ? 0 : w / 2f, 0, left ? w / 2f : 0, wingH, b[0], b[1], Shader.TileMode.CLAMP));
            ring.setColor(t.fg); ring.setAlpha(15);
            invalidate();
        }
        @Override protected void onSizeChanged(int ww, int hh, int a, int b) {
            shape.reset();
            shape.addRoundRect(new RectF(0, 0, ww, hh), 4.4f * u, 4.4f * u, Path.Direction.CW);
            Path hole = new Path();
            hole.addCircle(ox(), oy(), bite, Path.Direction.CW);
            shape.op(hole, Path.Op.DIFFERENCE);
        }
        @Override protected void onDraw(Canvas c) {
            c.drawPath(shape, fill);
            c.save();
            c.clipPath(shape);
            ring.setStrokeWidth(4 * u);   // the wheel's rings running out across the wings
            for (int i = 1; i < 5; i++) c.drawCircle(ox(), oy(), bite + (i * 11 - 4) * u, ring);
            c.restore();
        }
    }

    /** The wheel: the compass its rim (north, the qibla and the home turn round the car's mark at the top), the speed inside. */
    private final class Hub extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        Hub(Context c) { super(c); t.setTextAlign(Paint.Align.CENTER); }
        /** Only the circle answers: the corners of its square lie over the wings and their buttons. */
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            float r = getWidth() / 2f;
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN && Math.hypot(e.getX() - r, e.getY() - r) > r) return false;
            return super.onTouchEvent(e);
        }
        @Override protected void onDraw(Canvas c) {
            boolean light = light(d.ts);
            Ui.Theme s = light ? new Ui.Theme(true) : d.ts;   // the light wheel: the day's dark ink
            int[] b = light ? new int[]{ground(), Ui.mix(ground(), 0xff000000, .06f)} : Ui.block(s);
            float r = getWidth() / 2f, x = r, y = r;
            q.setStyle(Paint.Style.FILL);
            q.setShader(new LinearGradient(0, 0, 0, 2 * r, b[0], b[1], Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, q);
            q.setShader(null);
            q.setColor(Color.argb(light ? 24 : 46, 0, 0, 0));   // the rim darker, the face inside it
            Path rim = new Path();
            rim.addCircle(x, y, r, Path.Direction.CW); rim.addCircle(x, y, r * .82f, Path.Direction.CCW);
            c.drawPath(rim, q);
            // ---- the rim turns with the car
            float turn = d.compass.bearing < 0 ? 0 : d.compass.bearing;
            String[] side = {"ش", "ق", "ج", "غ"};
            for (int i = 0; i < 72; i++) {
                if (i % 18 == 0 || i % 18 == 1 || i % 18 == 17) continue;
                c.save(); c.rotate(i * 5 - turn, x, y);
                q.setColor(i % 9 == 0 || light ? s.fg : s.muted); q.setAlpha(i % 9 == 0 ? 255 : 130);
                q.setStrokeWidth(r * (i % 9 == 0 ? .016f : .008f));
                c.drawLine(x, y - r * .95f, x, y - r * (i % 9 == 0 ? .87f : .9f), q);
                c.restore();
            }
            t.setTypeface(Ui.display(getContext())); t.setTextSize(r * .13f);
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(i * 90 - turn);
                t.setColor(i == 0 && !light ? s.sand : s.fg);
                c.drawText(side[i], x + (float) Math.sin(a) * r * .91f, y - (float) Math.cos(a) * r * .91f + r * .035f, t);
            }
            if (d.compass.home >= 0) mark(c, d.compass.home - turn, 0xff2fe3a4, false);
            if (d.compass.qibla >= 0) mark(c, d.compass.qibla - turn, d.ts.sand, true);
            q.setAlpha(255); q.setColor(s.fg);
            Path car = new Path();   // the car's own mark, still, at the top of the face
            car.moveTo(x, y - r * .84f); car.lineTo(x + r * .05f, y - r * .755f); car.lineTo(x - r * .05f, y - r * .755f); car.close();
            c.drawPath(car, q);
            // ---- the speed
            int kmh = d.dial.kmh, limit = d.dial.limit;
            float ar = r * .68f;
            arc.set(x - ar, y - ar, x + ar, y + ar);
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(r * .1f); q.setStrokeCap(Paint.Cap.BUTT);
            int n = 36;
            float step = 240f / n;
            for (int i = 0; i < n; i++) {
                float at = i / (n - 1f);
                boolean lit = kmh > 0 && i * Drive.Dial.MAX / n < kmh;
                q.setColor(lit ? light ? Ui.mix(s.sand, 0xff000000, .5f) : Ui.heat(s, at) : light ? Color.argb(40, 0, 0, 0) : s.line);
                c.drawArc(arc, 150 + i * step + step * .16f, step * .68f, false, q);
            }
            q.setStyle(Paint.Style.FILL);
            String v = kmh < 0 ? "—" : Ui.ar(kmh);
            t.setTextSize(r * (v.length() > 2 ? .54f : .66f)); t.setColor(s.fg);
            android.graphics.Rect box = new android.graphics.Rect();
            t.getTextBounds("٨", 0, 1, box);
            c.drawText(v, x, y - r * .03f - (box.top + box.bottom) / 2f, t);
            t.setTypeface(Ui.medium(getContext())); t.setTextSize(r * .1f); t.setColor(light ? s.fg : s.muted);
            c.drawText("كم/س", x, y + r * .39f, t);
            if (limit > 0) {   // the road's limit: a badge on the rim
                float br = r * .15f, bx = x + r * .62f, by = y + r * .62f;
                q.setColor(b[1]); c.drawCircle(bx, by, br * 1.18f, q);
                t.setTypeface(Ui.display(getContext()));
                Drive.Sign.draw(c, t, bx, by, br, limit);
                t.setStyle(Paint.Style.FILL);
            }
        }
        /** On the rim: the Kaaba (a block with its band) or the home (a house), upright. */
        private void mark(Canvas c, float deg, int color, boolean kaaba) {
            float r = getWidth() / 2f, a = (float) Math.toRadians(deg);
            float mx = r + (float) Math.sin(a) * r * .91f, my = r - (float) Math.cos(a) * r * .91f, s = r * .065f;
            q.setAlpha(255); q.setColor(TILE); c.drawCircle(mx, my, s * 1.6f, q);
            if (!kaaba) { Drive.house(c, mx, my, s * .95f, color); return; }
            q.setColor(color);
            c.drawRoundRect(mx - s * .8f, my - s * .85f, mx + s * .8f, my + s * .85f, s * .2f, s * .2f, q);
            q.setColor(TILE);
            c.drawRect(mx - s * .8f, my - s * .4f, mx + s * .8f, my - s * .12f, q);
        }
        private static final int TILE = Ui.TILE_INK;
    }
}
