package sa.urcar.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/**
 * «أماكني» (from «خدماتي»): the places the car keeps stopping at, a card each, the most visited
 * first: its name, the city and how far, the visits and the last one. A tap on the card starts the way to it; under it
 * «تعديل» (its name and its exact point), «عرض الموقع» (on the map, to know what it is, no way started) and «حذف». The city is from the app's own
 * list (Cities): nothing about the places leaves the screen until the owner opens one in a map.
 */
public class PlacesActivity extends Activity {
    private Ui.Theme th;
    private LinearLayout list;
    private Cities cities;

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { Hush.touch(e); return super.dispatchTouchEvent(e); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Guest.on(this)) { finish(); return; }
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        cities = new Cities(this);
        if (Ui.youth()) { radar = new Radar(this); setContentView(new android.widget.FrameLayout(this)); return; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(36, 22, 36, 18);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout heads = new LinearLayout(this);
        heads.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, 32, Ui.medium(this), th.fg);
        title.setText("أماكني");
        heads.addView(title);
        TextView sub = Ui.text(this, 19, Ui.regular(this), th.muted);
        sub.setText("اضغط البطاقة لبدء المسار");
        heads.addView(sub);
        top.addView(heads, new LinearLayout.LayoutParams(0, -2, 1));
        TextView back = Ui.text(this, 22, Ui.medium(this), th.fg);
        back.setText("رجوع");
        back.setPadding(26, 14, 26, 14);
        back.setBackground(Ui.box(th.panel, th.line, 14));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        root.addView(top);
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1);
        sl.topMargin = 16;
        root.addView(sv, sl);
        TextView add = Ui.text(this, 24, Ui.medium(this), th.sandInk);
        add.setText(ADD);
        add.setGravity(Gravity.CENTER);
        add.setPadding(20, 18, 20, 18);
        add.setBackground(Ui.box(th.sand, 0, 18));
        add.setOnClickListener(v -> add());
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = 14;
        root.addView(add, al);
        setContentView(root);
    }
    @Override protected void onResume() { super.onResume(); if (Guest.on(this)) finish(); else build(); }

    private void build() {
        if (radar != null) { round(); return; }
        list.removeAllViews();
        List<Object[]> ps = Smart.places(this);
        if (ps.isEmpty()) {
            TextView n = Ui.text(this, 22, Ui.regular(this), th.muted);
            n.setSingleLine(false);
            n.setText("لا أماكن بعد. يظهر هنا ما تقف عنده ٥ مرات أو أكثر، وما تضيفه بنفسك.");
            list.addView(n);
            return;
        }
        int cols = Math.max(1, Math.min(3, (getResources().getDisplayMetrics().widthPixels - 72) / 330));
        for (int i = 0; i < ps.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            for (int k = 0; k < cols; k++) {
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
                if (k > 0) l.setMarginStart(16);
                row.addView(i + k < ps.size() ? card(ps.get(i + k)) : new View(this), l);
            }
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.bottomMargin = 16;
            list.addView(row, rl);
        }
    }

    /** p: {index, name, visits, lat, lon, last visit} (Smart.places). */
    private View card(Object[] p) {
        final int index = (Integer) p[0], visits = (Integer) p[2];
        final String name = (String) p[1];
        final double la = (Double) p[3], lo = (Double) p[4];
        boolean named = !name.isEmpty();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(20, 20, 20, 18);
        card.setBackground(Ui.box(th.panel, th.line, 22));
        card.setOnClickListener(v -> {
            if (PanelService.live == null) return;
            PanelService.live.goTo(la, lo, Smart.placeLabel(p));
            finish();
        });

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout badge = new android.widget.FrameLayout(this);
        badge.setBackground(Ui.box(named ? th.sand : th.panel2, named ? 0 : th.line, 30));
        badge.addView(new Ui.Icon(this, named ? Ui.Icon.STAR : Ui.Icon.PIN, named ? th.sandInk : th.sand), new android.widget.FrameLayout.LayoutParams(34, 34, Gravity.CENTER));
        head.addView(badge, new LinearLayout.LayoutParams(60, 60));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView n = Ui.text(this, 27, Ui.medium(this), th.fg);
        n.setText(Smart.placeLabel(p));
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(n);
        TextView w = Ui.text(this, 19, Ui.regular(this), th.sand);
        w.setText(where(la, lo));
        w.setSingleLine(true);
        w.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(w);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1);
        wl.setMarginStart(16);
        head.addView(words, wl);
        card.addView(head);

        TextView v = Ui.text(this, 18, Ui.regular(this), th.muted);
        String last = ago((Long) p[5]);
        v.setText(count(visits, "زيارات", "زيارة") + (last.isEmpty() ? "" : " · آخرها " + last));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(-1, -2);
        vl.topMargin = 12;
        card.addView(v, vl);

        LinearLayout acts = new LinearLayout(this);
        acts.addView(action(Ui.Icon.EDIT, "تعديل", () -> startActivity(PinActivity.of(this, index))), third(0));
        acts.addView(action(Ui.Icon.PIN, "عرض الموقع", () -> { if (PanelService.live != null) PanelService.live.showOnMap(la, lo); }), third(8));
        acts.addView(action(Ui.Icon.TRASH, "حذف", () -> remove(index, Smart.placeLabel(p))), third(8));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = 14;
        card.addView(acts, al);
        return card;
    }
    private static LinearLayout.LayoutParams third(int start) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
        l.setMarginStart(start);
        return l;
    }
    private View action(int icon, String text, Runnable r) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(4, 12, 4, 10);
        b.setBackground(Ui.box(th.panel2, th.line, 14));
        b.addView(new Ui.Icon(this, icon, th.sand), new LinearLayout.LayoutParams(30, 30));
        TextView t = Ui.text(this, 18, Ui.medium(this), th.fg);
        t.setText(text);
        t.setSingleLine(true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = 4;
        b.addView(t, tl);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    // ---------------------------------------------------------------- «العصري»: the car in the middle, the places round it where they lie
    private static final int ON_RADAR = 10;
    private Radar radar;
    private int picked = -1, sheet;   // the place chosen (its index in the store), and which ten of them are shown

    private void round() {
        List<Object[]> ps = Smart.places(this);
        Round.Page page = new Round.Page(this, th, this::finish);
        float u = page.u;
        int sheets = Math.max(1, (ps.size() + ON_RADAR - 1) / ON_RADAR);
        sheet %= sheets;
        List<Object[]> here = ps.subList(Math.min(ps.size(), sheet * ON_RADAR), Math.min(ps.size(), (sheet + 1) * ON_RADAR));
        Object[] sel = null;
        for (Object[] p : here) if ((Integer) p[0] == picked) sel = p;
        if (sel == null && !here.isEmpty()) { sel = here.get(0); picked = (Integer) sel[0]; }
        radar = new Radar(this);
        for (int i = 0; i < here.size(); i++) {
            Object[] p = here.get(i);
            boolean on = p == sel, named = !((String) p[1]).isEmpty();
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER_HORIZONTAL);
            android.widget.FrameLayout f = Round.ball(this, named ? Ui.Icon.STAR : Ui.Icon.PIN, Round.hueInk(th), Round.hue(th, i), 11 * u, Smart.placeLabel(p), () -> tap(p));
            if (on) f.setBackground(Ui.box(Round.hue(th, i), th.fg, 11 * u, Math.round(.5f * u)));
            else if (!Ui.vivid()) { f.setBackground(Ui.box(Ui.mix(th.panel, th.sand, .22f), 0, 11 * u)); ((Ui.Icon) f.getChildAt(0)).set(named ? Ui.Icon.STAR : Ui.Icon.PIN, th.sand); }
            int s = Math.round((on ? 13 : 11) * u);
            b.addView(f, new LinearLayout.LayoutParams(s, s));
            TextView n = Ui.text(this, 2.9f * u, Ui.medium(this), on ? th.sand : th.fg);
            n.setText(Smart.placeLabel(p)); n.setGravity(Gravity.CENTER); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.addView(n, new LinearLayout.LayoutParams(-1, -2));
            b.setOnClickListener(v -> tap(p));
            radar.add(b, (Double) p[3], (Double) p[4]);
        }
        page.stage.addView(radar, new android.widget.FrameLayout.LayoutParams(-1, -1));
        TextView[] say = page.say(th);
        if (sel == null) {
            say[0].setText("لا أماكن بعد");
            say[1].setText("يظهر هنا ما تقف عنده ٥ مرات أو أكثر، وما تضيفه بنفسك.");
        } else {
            final Object[] p = sel;
            String last = ago((Long) p[5]);
            say[0].setText(Smart.placeLabel(p));
            say[1].setText(where((Double) p[3], (Double) p[4]) + " · " + count((Integer) p[2], "زيارات", "زيارة") + (last.isEmpty() ? "" : "، آخرها " + last));
            if (sheets > 1) page.word(Ui.Icon.NEXTUP, Ui.ar(sheet + 1) + "/" + Ui.ar(sheets), th, false, () -> { sheet++; picked = -1; round(); });
            page.ball(Ui.Icon.EDIT, th, "تعديل", () -> startActivity(PinActivity.of(this, (Integer) p[0])));
            page.ball(Ui.Icon.MAP, th, "عرض الموقع", () -> { if (PanelService.live != null) PanelService.live.showOnMap((Double) p[3], (Double) p[4]); });
            page.ball(Ui.Icon.TRASH, th, "حذف", () -> remove((Integer) p[0], Smart.placeLabel(p)));
            page.word(Ui.Icon.NAVI, "انطلق", th, true, () -> go(p));
        }
        page.word(Ui.Icon.PIN, ADD, th, sel == null, this::add);
        setContentView(page);
    }
    /** The first tap chooses it, a second starts the way. */
    private void tap(Object[] p) { if ((Integer) p[0] == picked) go(p); else { picked = (Integer) p[0]; round(); } }
    private void go(Object[] p) {
        if (PanelService.live == null) return;
        PanelService.live.goTo((Double) p[3], (Double) p[4], Smart.placeLabel(p));
        finish();
    }

    /** North up; each place toward its own direction, the farther the nearer the edge, moved a little where two would touch. */
    private final class Radar extends android.view.ViewGroup {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<double[]> at = new java.util.ArrayList<>();   // {bearing, km}
        private final float u = Round.u(PlacesActivity.this);
        private final int cw = Math.round(23 * u), ch = Math.round(18 * u);
        Radar(android.content.Context c) { super(c); setWillNotDraw(false); setLayoutDirection(LAYOUT_DIRECTION_LTR); }
        void add(View v, double la, double lo) {
            double[] h = PanelService.live != null ? PanelService.live.here() : new double[]{24.7136, 46.6753};
            at.add(new double[]{Day.bearing(h[0], h[1], la, lo), Day.km(h[0], h[1], la, lo)});
            addView(v);
        }
        @Override protected void onMeasure(int ws, int hs) {
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs));
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int n = getChildCount();
            float w = r - l, h = b - t;
            double max = 1;
            for (double[] a : at) max = Math.max(max, a[1]);
            float[][] c = new float[n][];
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(at.get(i)[0]), f = .45 + .55 * Math.log1p(at.get(i)[1]) / Math.log1p(max);
                c[i] = new float[]{w / 2 + (float) (Math.sin(a) * f * (w / 2 - cw / 2f)), h / 2 - (float) (Math.cos(a) * f * (h / 2 - ch / 2f))};
            }
            float keepX = cw / 2f + 9 * u, keepY = ch / 2f + 9 * u;   // the car's own room
            for (int k = 0; k < 300; k++) {
                for (int i = 0; i < n; i++) {
                    float dx = c[i][0] - w / 2, dy = c[i][1] - h / 2;
                    if (Math.abs(dx) < keepX && Math.abs(dy) < keepY) c[i][0] += (dx >= 0 ? 1 : -1) * Math.min(6, keepX - Math.abs(dx) + 1);
                    for (int j = i + 1; j < n; j++) {
                        float x = c[j][0] - c[i][0], y = c[j][1] - c[i][1], ox = cw * 1.02f - Math.abs(x), oy = ch * 1.02f - Math.abs(y);
                        if (ox <= 0 || oy <= 0) continue;
                        if (ox < oy * 1.6f) { float m = Math.min(5, ox / 2 + .5f) * (x >= 0 ? 1 : -1); c[i][0] -= m; c[j][0] += m; }
                        else { float m = Math.min(5, oy / 2 + .5f) * (y >= 0 ? 1 : -1); c[i][1] -= m; c[j][1] += m; }
                    }
                    c[i][0] = Math.max(cw / 2f, Math.min(w - cw / 2f, c[i][0]));
                    c[i][1] = Math.max(ch / 2f + u, Math.min(h - ch / 2f, c[i][1]));
                }
            }
            for (int i = 0; i < n; i++) { int x = Math.round(c[i][0] - cw / 2f), y = Math.round(c[i][1] - ch / 2f); getChildAt(i).layout(x, y, x + cw, y + ch); }
        }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            for (int i = 4; i >= 1; i--) {   // rings out to the edges, darker as they near the car
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(Ui.mix(th.bg, th.sand, .05f + .045f * (4 - i)));
                c.drawOval(new android.graphics.RectF(x - x * i / 4 * 1.02f, y - y * i / 4 * 1.02f, x + x * i / 4 * 1.02f, y + y * i / 4 * 1.02f), p);
            }
            p.setColor(th.sand); p.setTextAlign(android.graphics.Paint.Align.CENTER); p.setTypeface(Ui.display(getContext())); p.setTextSize(4 * u);
            c.drawText("ش", x, 5 * u, p);
            c.drawCircle(x, y, 7 * u, p);
            p.setColor(th.sandInk);
            android.graphics.Path a = new android.graphics.Path();
            a.moveTo(x, y - 4 * u); a.lineTo(x + 3 * u, y + 3.4f * u); a.lineTo(x, y + 1.8f * u); a.lineTo(x - 3 * u, y + 3.4f * u); a.close();
            c.drawPath(a, p);
        }
    }

    private static final String ADD = "أضف موقعي الحالي";
    /** Where the car is, kept at once; then its name and its exact point, unless the car is being driven. */
    private void add() {
        PanelService s = PanelService.live;
        Parked p = s == null || Guest.on(this) ? null : s.placeHere();
        if (p == null) { toast("لا إشارة GPS بعد، فلا يُعرف الموقع"); return; }
        int i = Smart.add(this, p.lat, p.lon, p.at);
        if (i < 0) return;
        picked = i;
        List<Object[]> all = Smart.places(this);   // the ten it is among
        for (int k = 0; k < all.size(); k++) if ((Integer) all.get(k)[0] == i) sheet = k / ON_RADAR;
        toast(p.old() || p.wide() ? "حُفظ على آخر موقع معروف، راجع الدبوس" : "حُفظ في أماكني");
        build();
        if (!s.m.driving(System.currentTimeMillis())) startActivity(PinActivity.of(this, i));
    }
    private void toast(String t) { android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show(); }

    private void remove(int index, String label) {
        new AlertDialog.Builder(this).setTitle("حذف «" + label + "»")
                .setMessage("لن يظهر هذا المكان في القائمة مرة أخرى، حتى لو تكررت زيارته.")
                .setPositiveButton("احذف", (d, w) -> { Smart.edit(this, index, null, true, false); build(); })
                .setNegativeButton("لا", null).show();
    }

    /** «الخبر · على ٤٫٢ كم»: the city, and how far from the car in a straight line. */
    private String where(double la, double lo) {
        String city = cities.at(la, lo), far = "";
        if (PanelService.live != null) {
            double[] h = PanelService.live.here();
            double km = Day.km(h[0], h[1], la, lo);
            far = km <= Smart.NEAR ? "أنت عنده الآن" : "على " + Ui.ar(String.format(java.util.Locale.US, km < 10 ? "%.1f" : "%.0f", km)).replace('.', '٫') + " كم";
        }
        return city.isEmpty() ? far : far.isEmpty() ? city : city + " · " + far;
    }
    static String count(int n, String few, String many) { if (many.equals("زيارة") && n < 3) return n == 2 ? "زيارتان" : "زيارة واحدة"; return Ui.ar(n) + " " + (n % 100 >= 3 && n % 100 <= 10 ? few : many); }
    /** «اليوم», «أمس», «قبل يومين», «قبل ٥ أيام», «قبل ٢٠ يومًا», or "" when not known. */
    static String ago(long t) {
        if (t <= 0) return "";
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(t);
        for (Calendar c : new Calendar[]{a, b}) { c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); }
        int d = (int) Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400_000.0);
        return d <= 0 ? "اليوم" : d == 1 ? "أمس" : d == 2 ? "قبل يومين" : "قبل " + count(d, "أيام", "يومًا");
    }
}
