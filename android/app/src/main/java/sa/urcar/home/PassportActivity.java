package sa.urcar.home;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** «جواز السفر»: the cities the car has been in, each a stamp, and what the trips add up to. Of what happened only. */
public class PassportActivity extends FormPage {
    static final class City { String name, region = ""; int visits, passes; long first, last; double lat = 999, lon; boolean home; }
    static final class Book {
        List<City> cities = new ArrayList<>();
        TreeSet<String> regions = new TreeSet<>();
        int trips; double km, longest, far = -1, high = -9999; long longestAt, since;
        double[] months = new double[12]; double year;
        City most;
        Cities all;
    }
    private Book book;
    private int show;   // 0 the stamps, 1 the numbers, 2 the map

    @Override protected void onResume() { super.onResume(); if (!isFinishing()) load(); }
    private void load() { Store.read(this, d -> read(getApplicationContext(), d, System.currentTimeMillis()), r -> { book = r == null ? new Book() : r; if (!isFinishing()) build(); }); }

    static Book read(Context c, android.database.sqlite.SQLiteDatabase d, long now) {
        Book b = new Book();
        Cities all = b.all = new Cities(c);
        float[] h = Prefs.spot(c, "home");
        String home = h == null ? "" : all.at(h[0], h[1]);
        try (Cursor q = d.rawQuery("SELECT city, SUM(visit), COUNT(*) - SUM(visit), MIN(at), MAX(till) FROM stay GROUP BY city ORDER BY SUM(visit) > 0 DESC, MAX(till) DESC", null)) {
            while (q.moveToNext()) {
                City x = new City();
                x.name = q.getString(0); x.visits = q.getInt(1); x.passes = q.getInt(2); x.first = q.getLong(3); x.last = q.getLong(4);
                x.home = x.name.equals(home);
                int i = all.find(x.name);
                if (i >= 0) { x.lat = all.lat[i]; x.lon = all.lon[i]; x.region = all.region(x.name); }
                b.cities.add(x);
                if (x.visits > 0 && !x.region.isEmpty()) b.regions.add(x.region);
                if (!x.home && x.visits > 1 && (b.most == null || x.visits > b.most.visits)) b.most = x;
            }
        }
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.setTimeInMillis(now);
        int ym = k.get(java.util.Calendar.YEAR) * 12 + k.get(java.util.Calendar.MONTH);
        try (Cursor q = d.rawQuery("SELECT start, km, far, high FROM trip WHERE km >= 0.3 AND guest = 0 ORDER BY start", null)) {
            while (q.moveToNext()) {
                long at = q.getLong(0);
                double km = q.getDouble(1);
                if (b.trips++ == 0) b.since = at;
                b.km += km;
                if (km > b.longest) { b.longest = km; b.longestAt = at; }
                b.far = Math.max(b.far, q.getDouble(2)); b.high = Math.max(b.high, q.getDouble(3));
                k.setTimeInMillis(at);
                int m = ym - (k.get(java.util.Calendar.YEAR) * 12 + k.get(java.util.Calendar.MONTH));
                if (m >= 0 && m < 12) b.months[m] += km;
                if (k.get(java.util.Calendar.YEAR) == ym / 12) b.year += km;
            }
        }
        return b;
    }
    static String region(String r) { return r.length() > 3 ? r.substring(3) : r; }
    private String km(double km) { return Odo.n(Odo.shown(this, km), 0) + " " + Odo.unit(this); }

    @Override void build() {
        int seen = 0;
        if (book != null) for (City x : book.cities) if (x.visits > 0) seen++;
        frame("جواز السفر", book == null || book.trips == 0 ? "على هذه الشاشة وحدها" : Ui.qty(seen, "مدينة", "مدينتان", "مدن") + (book.regions.isEmpty() ? "" : "، " + Ui.qty(book.regions.size(), "منطقة", "منطقتان", "مناطق")) + "، " + km(book.km));
        String[] n = {"الأختام", "الأرقام", "الخريطة"};
        int[] icon = {Ui.Icon.BOOK, Ui.Icon.GRID, Ui.Icon.MAP};
        for (int i = 0; i < 3; i++) { final int to = i; act(icon[i], n[i], show == i, () -> { show = to; build(); }); }
        if (book == null) { nothing("لحظة…"); return; }
        if (show == 1) numbers(); else if (book.cities.isEmpty()) nothing("لا مدن بعد. يُختم الجواز حين تقف في مدينة عشر دقائق أو أكثر، والمرور بها لا يُحسب زيارة."); else if (show == 2) stage.addView(new Sky(this, th, book), new FrameLayout.LayoutParams(-1, -1)); else stamps();
    }

    // ---------------------------------------------------------------- the stamps
    private void stamps() {
        LinearLayout col = column();
        List<View> all = new ArrayList<>(), by = new ArrayList<>();
        int i = 0;
        for (City x : book.cities) if (x.visits > 0) all.add(new Stamp(this, x, Round.hue(th, i++), th)); else by.add(pill(x.name, false, () -> about(x)));
        for (View v : all) { final City x = ((Stamp) v).city; v.setMinimumHeight(px(33)); v.setContentDescription(x.name); v.setOnClickListener(w -> about(x)); }
        grid(col, 4, all);
        if (!by.isEmpty()) {
            LinearLayout r = group(col, "مررت بها");
            for (View v : by) r.addView(v);
        }
        LinearLayout r = group(col, "");
        r.addView(pill("امسح الجواز", false, () -> sure("تُمسح المدن كلها من الجواز، ولا رجعة. رحلاتك تبقى في «رحلاتي».", "امسح", () -> Store.read(this, d -> d.delete("stay", null, null), n -> load()))));
        r.addView(words("أسماء المدن من GeoNames.", 2.5f, th.muted, false));
    }
    private void about(City x) {
        String s = (x.region.isEmpty() ? "" : region(x.region) + "\n") + (x.home ? "مدينتك.\n" : x.visits > 0 ? "زرتها " + times(x.visits) + ".\n" : "") + (x.passes > 0 ? "مررت بها " + times(x.passes) + " بلا وقوف.\n" : "")
                + "أول مرة: " + Day.date(x.first) + "\nآخر مرة: " + Day.date(x.last);
        new android.app.AlertDialog.Builder(this).setTitle(x.name).setMessage(s).setPositiveButton("إغلاق", null)
                .setNeutralButton("احذفها", (d, w) -> Store.read(this, q -> q.delete("stay", "city = ?", new String[]{x.name}), n -> load())).show();
    }
    static String times(int n) { return Ui.qty(n, "مرة", "مرتين", "مرات"); }

    /** A round stamp, a little turned as a hand turns it: the city, its region, the times and the last day. */
    static final class Stamp extends View {
        final City city;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int ink;
        private final Ui.Theme th;
        Stamp(Context c, City city, int ink, Ui.Theme th) { super(c); this.city = city; this.ink = ink; this.th = th; }
        private void say(Canvas c, String s, float y, float size, float most, android.graphics.Typeface t) {
            p.setStyle(Paint.Style.FILL); p.setTypeface(t); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size);
            float w = p.measureText(s);
            if (w > most) p.setTextSize(size * most / w);
            c.drawText(s, 0, y, p);
        }
        @Override protected void onDraw(Canvas c) {
            float r = Math.min(getWidth(), getHeight()) * .47f;
            c.save();
            c.translate(getWidth() / 2f, getHeight() / 2f);
            c.rotate((city.name.hashCode() & 7) - 3.5f);
            p.setColor(Ui.vivid() ? ink : th.sand);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * .035f);
            Path edge = new Path();
            for (int i = 0; i <= 96; i++) { double a = i * Math.PI / 48, q = r * (i % 2 == 0 ? .985 : .945); if (i == 0) edge.moveTo((float) (q * Math.cos(a)), (float) (q * Math.sin(a))); else edge.lineTo((float) (q * Math.cos(a)), (float) (q * Math.sin(a))); }
            c.drawPath(edge, p);
            p.setStrokeWidth(r * .018f);
            c.drawCircle(0, 0, r * .85f, p);
            c.drawLine(-r * .5f, r * .2f, r * .5f, r * .2f, p);
            if (!city.region.isEmpty() && !region(city.region).equals(city.name)) say(c, region(city.region), -r * .4f, r * .17f, r * 1.2f, Ui.regular(getContext()));
            say(c, city.name, r * .08f, r * .42f, r * 1.46f, Ui.ruqaa(getContext()));
            say(c, city.home ? "مدينتك" : city.visits == 1 ? "زيارة" : Ui.qty(city.visits, "زيارة", "زيارتان", "زيارات"), r * .43f, r * .19f, r * 1.2f, Ui.medium(getContext()));
            say(c, Day.date(city.last), r * .66f, r * .15f, r * .9f, Ui.regular(getContext()));
            c.restore();
        }
    }

    // ---------------------------------------------------------------- the numbers
    private void numbers() {
        if (book.trips == 0) { nothing("لا رحلات بعد."); return; }
        LinearLayout[] half = halves(1.35f, 1);
        int seen = 0, passed = 0;
        for (City x : book.cities) if (x.visits > 0) seen++; else passed++;
        List<View> f = new ArrayList<>();
        f.add(figure("المسافة كلها", km(book.km), "منذ " + Day.date(book.since)));
        f.add(figure("هذه السنة", km(book.year), ""));
        f.add(figure("المدن", Ui.ar(seen), passed == 0 ? "" : "ومررت بـ" + Ui.ar(passed) + " غيرها"));
        f.add(figure("المناطق", Ui.ar(book.regions.size()), ""));
        f.add(figure("أطول رحلة", km(book.longest), Day.date(book.longestAt)));
        f.add(figure("الرحلات", Ui.ar(book.trips), ""));
        if (book.far > 1) f.add(figure("أبعد ما بلغت", km(book.far), "عن البيت، خطًّا مستقيمًا"));
        if (book.most != null) f.add(figure("أكثر ما زرت", book.most.name, times(book.most.visits)));
        if (book.high > -500) f.add(figure("أعلى مكان", "نحو " + Odo.n(Math.round(book.high / 10) * 10, 0) + " م", "بقراءة GPS"));
        grid(half[0], 3, f);
        half[1].addView(words("كل شهر", 3, th.sand, true));
        half[1].addView(new Months(this, th, book.months), new LinearLayout.LayoutParams(-1, px(48)) {{ topMargin = px(1); }});
    }
    /** Twelve bars, the oldest at the right, this month the last at the left. */
    private final class Months extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Ui.Theme th; private final double[] km;
        Months(Context c, Ui.Theme th, double[] km) { super(c); this.th = th; this.km = km; }
        @Override protected void onDraw(Canvas c) {
            double most = 1;
            int top = 0;
            for (int i = 0; i < 12; i++) if (km[i] > most) { most = km[i]; top = i; }
            float w = getWidth() / 12f, foot = getHeight() - 5 * u, head = 5 * u;
            java.util.Calendar k = java.util.Calendar.getInstance();
            k.set(java.util.Calendar.DAY_OF_MONTH, 1);
            p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < 12; i++) {
                float x = w * i, y = (float) (foot - (foot - head) * km[i] / most);
                p.setColor(i == 0 ? th.sand : Ui.mix(th.bg, th.sand, .45f));
                c.drawRoundRect(new RectF(x + w * .2f, Math.min(y, foot - u * .4f), x + w * .8f, foot), u * .8f, u * .8f, p);
                p.setTextSize(2.4f * u); p.setTypeface(Ui.regular(getContext())); p.setColor(th.muted);
                c.drawText(Ui.ar(k.get(java.util.Calendar.MONTH) + 1), x + w / 2, foot + 3.4f * u, p);
                if (km[i] >= 1 && (i == 0 || i == top)) { p.setColor(th.fg); p.setTypeface(Ui.medium(getContext())); c.drawText(Odo.n(Odo.shown(getContext(), km[i]), 0), Math.max(w * .8f, Math.min(getWidth() - w * .8f, x + w / 2)), y - u, p); }
                k.add(java.util.Calendar.MONTH, -1);
            }
        }
    }

    // ---------------------------------------------------------------- the map
    /** Every town of the app's own list a faint star, those the car was in lit and named: no tiles, no net, nobody told. */
    static final class Sky extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Ui.Theme th; private final Book b;
        Sky(Context c, Ui.Theme th, Book b) { super(c); this.th = th; this.b = b; }
        @Override protected void onDraw(Canvas c) {
            float u = PageActivity.unit(getContext()), W = getWidth(), H = getHeight();
            double a0 = 90, a1 = -90, o0 = 180, o1 = -180;
            for (City x : b.cities) if (x.lat < 90) { a0 = Math.min(a0, x.lat); a1 = Math.max(a1, x.lat); o0 = Math.min(o0, x.lon); o1 = Math.max(o1, x.lon); }
            if (a0 > a1) return;
            double cos = Math.cos(Math.toRadians((a0 + a1) / 2)), pad = Math.max(.6, Math.max(a1 - a0, (o1 - o0) * cos) * .14);
            double s = Math.min(H / Math.max(3, a1 - a0 + 2 * pad), W / Math.max(3, (o1 - o0 + 2 * pad) * cos)), ma = (a0 + a1) / 2, mo = (o0 + o1) / 2;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.alpha(th.muted, .45f));
            for (int i = 0; i < b.all.name.length; i++) c.drawCircle((float) (W / 2 + (b.all.lon[i] - mo) * cos * s), (float) (H / 2 - (b.all.lat[i] - ma) * s), u * .4f, p);
            List<RectF> taken = new ArrayList<>(), names = new ArrayList<>();
            List<City> all = new ArrayList<>(b.cities);
            all.sort((x, y) -> x.home != y.home ? (x.home ? -1 : 1) : y.visits - x.visits);
            for (City x : all) if (x.lat < 90) {
                float px = (float) (W / 2 + (x.lon - mo) * cos * s), py = (float) (H / 2 - (x.lat - ma) * s), r = u * (x.visits > 0 ? 1.1f + Math.min(1.3f, (float) Math.sqrt(x.visits) * .25f) : .9f);
                p.setColor(Ui.alpha(th.sand, .22f));
                if (x.visits > 0) c.drawCircle(px, py, r * 2, p);
                p.setColor(th.sand);
                p.setStyle(x.visits > 0 ? Paint.Style.FILL : Paint.Style.STROKE);
                p.setStrokeWidth(u * .3f);
                c.drawCircle(px, py, r, p);
                taken.add(new RectF(px - r, py - r, px + r, py + r));
            }
            p.setStyle(Paint.Style.FILL);
            for (City x : all) if (x.lat < 90) {   // a name that would lie over another is left out: the stamp has it
                float px = (float) (W / 2 + (x.lon - mo) * cos * s), py = (float) (H / 2 - (x.lat - ma) * s), size = (x.home ? 3.4f : 2.9f) * u;
                p.setTypeface(x.visits > 0 ? Ui.medium(getContext()) : Ui.regular(getContext()));
                p.setTextSize(size);
                p.setTextAlign(Paint.Align.CENTER);
                float w = p.measureText(x.name) / 2 + u * .6f;
                boolean said = false;
                for (int pass = 0; pass < (x.home ? 2 : 1) && !said; pass++) for (float[] o : new float[][]{{0, -2.6f * u}, {0, 2.6f * u + size}, {w + 2.4f * u, size * .35f}, {-w - 2.4f * u, size * .35f}}) {
                    RectF box = new RectF(px + o[0] - w, py + o[1] - size, px + o[0] + w, py + o[1] + size * .3f);
                    boolean free = box.left >= 0 && box.right <= W && box.top >= 0 && box.bottom <= H;
                    for (RectF t : pass == 0 ? taken : names) if (RectF.intersects(t, box)) { free = false; break; }
                    if (!free) continue;
                    taken.add(box); names.add(box);   // the home is named even over a dot
                    said = true;
                    p.setColor(x.visits > 0 ? th.fg : th.muted);
                    c.drawText(x.name, px + o[0], py + o[1], p);
                    break;
                }
            }
        }
    }
}
