package sa.urcar.home;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** «رحلاتي»: the trips, the newest first; one of them opened is told from its start to its end. */
public class TripsActivity extends FormPage {
    private static final int PAGE = 30;
    private List<Journal.Trip> trips;
    private boolean more;
    private double[][] months;
    private Journal.Trip one;
    private List<Journal.Event> events;
    private List<Fuel.Fill> fills;
    private long asked;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); asked = getIntent().getLongExtra("trip", 0); }
    @Override protected void onResume() { super.onResume(); if (!isFinishing()) load(); }
    @Override public void onBackPressed() { if (one != null) { one = null; build(); } else super.onBackPressed(); }

    private void load() {
        Store.read(this, d -> new double[][]{Journal.month(d, 0), Journal.month(d, 1)}, r -> { months = r; });
        int n = trips == null ? PAGE : Math.max(PAGE, trips.size());
        Journal.trips(this, Long.MAX_VALUE, n + 1, r -> {
            more = r.size() > n;
            trips = more ? new ArrayList<>(r.subList(0, n)) : r;
            if (isFinishing()) return;
            for (Journal.Trip t : trips) if (t.start == asked) { asked = 0; show(t); return; }
            if (one == null) build();
        });
    }
    private void show(Journal.Trip t) {
        one = t; events = null;
        Store.read(this, Fuel::all, f -> { fills = f; Journal.events(this, t.start, r -> { if (one == t && !isFinishing()) { events = r; build(); } }); });
        build();
    }
    @Override void build() { if (one != null) told(); else list(); }

    static String ways(Journal.Trip t) {
        if (t.guest) return "رحلة ضيف";
        if (t.from.isEmpty() && t.to.isEmpty()) return "رحلة";
        if (t.open) return t.from.isEmpty() ? "رحلة جارية" : "من " + t.from;
        if (t.from.equals(t.to)) return "جولة في " + t.from;
        return t.from.isEmpty() ? "إلى " + t.to : t.to.isEmpty() ? "من " + t.from : t.from + " إلى " + t.to;
    }
    private static String day(long at) {
        long d = Math.round((Care.day(System.currentTimeMillis()) - Care.day(at)) / 86400_000.0);
        return d == 0 ? "اليوم" : d == 1 ? "أمس" : Day.weekday(at) + "، " + Day.date(at);
    }
    private String km(double km) { return Odo.n(Odo.shown(this, km), km < 10 ? 1 : 0) + " " + Odo.unit(this); }

    // ---------------------------------------------------------------- all of them
    private void list() {
        String sub = "على هذه الشاشة وحدها";
        if (months != null && months[0][0] > 0) sub = "هذا الشهر " + trips((int) months[0][0]) + "، " + km(months[0][1]) + (months[1][0] > 0 ? "، والماضي " + km(months[1][1]) : "");
        frame("رحلاتي", sub);
        act(Ui.Icon.MAP, "جواز السفر", true, () -> startActivity(new Intent(this, PassportActivity.class)));
        act(Ui.Icon.GEAR, "الحفظ", false, this::keeping);
        if (trips == null) { nothing("لحظة…"); return; }
        if (trips.isEmpty()) { nothing("لا رحلات بعد. تُكتب الرحلة وحدها حين تتحرك السيارة، وتنتهي بوقوف ٢٥ دقيقة أو أكثر."); return; }
        LinearLayout col = column();
        String last = "";
        for (Journal.Trip t : trips) {
            String d = day(t.start);
            if (!d.equals(last)) { boolean first = last.isEmpty(); col.addView(words(d, 3, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(first ? 0 : 1.6f); bottomMargin = px(1); }}); last = d; }
            LinearLayout card = new LinearLayout(this), w = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(3), px(1.6f), px(3), px(1.6f));
            card.setBackground(ground(t.open));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(words(ways(t), 3.6f, th.fg, true));
            w.addView(words(Day.clockOf(t.start) + (t.open ? "، جارية" : " إلى " + Day.clockOf(t.end)), 2.8f, th.muted, false));
            card.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout n = new LinearLayout(this);
            n.setOrientation(LinearLayout.VERTICAL);
            n.addView(words(km(t.km), 3.8f, th.fg, true));
            n.addView(words(Ui.remaining(t.time() / 1000), 2.8f, th.muted, false));
            card.addView(n, new LinearLayout.LayoutParams(px(34), -2));
            card.addView(new Ui.Icon(this, Ui.Icon.NEXTUP, th.muted), new LinearLayout.LayoutParams(px(4.4f), px(4.4f)));
            card.setOnClickListener(v -> show(t));
            col.addView(card, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
        }
        if (more) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER);
            r.addView(pill("أقدم", false, () -> Journal.trips(this, trips.get(trips.size() - 1).start, PAGE + 1, x -> { more = x.size() > PAGE; trips.addAll(more ? x.subList(0, PAGE) : x); if (one == null && !isFinishing()) build(); })));
            col.addView(r, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1); bottomMargin = px(2); }});
        }
    }
    static String trips(int n) { return Ui.qty(n, "رحلة", "رحلتان", "رحلات"); }

    private void keeping() {
        final int[] days = {90, 365, 0};
        int now = Prefs.of(this).getInt("trips_keep", 365), at = now == 90 ? 0 : now == 0 ? 2 : 1;
        new android.app.AlertDialog.Builder(this).setTitle("تفاصيل الرحلات: كم تبقى؟")
                .setSingleChoiceItems(new String[]{"٣ أشهر", "سنة", "دائمًا"}, at, (d, w) -> { Prefs.of(this).edit().putInt("trips_keep", days[w]).apply(); Journal.trim(this); d.dismiss(); })
                .setNeutralButton("احذف كل الرحلات", (d, w) -> sure("تُحذف كل الرحلات المنتهية وأحداثها، ولا رجعة. تبقى المدن في جواز السفر حتى تمسحها منه.", "احذفها", () -> Journal.clearTrips(this, this::load)))
                .setNegativeButton("إغلاق", null).show();
    }

    // ---------------------------------------------------------------- one, told
    private void told() {
        final Journal.Trip t = one;
        frame(ways(t), day(t.start));
        act(Ui.Icon.NEXTUP, "كل الرحلات", false, () -> { one = null; build(); });
        if (!t.open) act(Ui.Icon.TRASH, "احذف", false, () -> sure("حذف هذه الرحلة وأحداثها؟", "احذف", () -> Journal.delete(this, t.start, () -> { one = null; load(); })));
        LinearLayout[] half = halves(1, 1.25f);
        List<View> f = new ArrayList<>();
        f.add(figure("المسافة", km(t.km), ""));
        f.add(figure("المدة", Ui.remaining(t.time() / 1000), ""));
        if (t.told()) {
            f.add(figure("السير", Ui.remaining(t.moving / 1000), ""));
            long still = t.time() - t.moving;
            f.add(figure("الوقوف", still < 60_000 ? "لا يُذكر" : Ui.remaining(still / 1000), t.stops == 0 ? "" : Ui.qty(t.stops, "وقفة", "وقفتان", "وقفات")));
            if (t.listen > 60_000) f.add(figure("الاستماع", Ui.remaining(t.listen / 1000), ""));
        }
        double cost = Fuel.tripCost(this, t.km);
        if (cost > 0) f.add(figure("وقودها نحو", Odo.cost(this, cost), "بمتوسط سجل الوقود"));
        grid(half[0], 2, f);
        if (!t.told()) half[0].addView(words("كُتبت هذه الرحلة قبل الدفتر الجديد: لها مسافتها ومدتها فقط.", 2.7f, th.muted, false));

        LinearLayout road = half[1];
        if (events == null) return;
        step(road, "انطلاق" + (t.from.isEmpty() ? "" : " من " + t.from), "", t.start, Ui.Icon.CAR, true, false, null);
        List<Object[]> all = new ArrayList<>();
        for (Journal.Event e : events) all.add(new Object[]{e.at, e});
        if (fills != null) for (Fuel.Fill x : fills) if (x.at >= t.start && x.at <= t.end + 5 * 60_000L) all.add(new Object[]{x.at, x});
        all.sort((a, b) -> Long.compare((Long) a[0], (Long) b[0]));
        for (Object[] o : all) {
            if (o[1] instanceof Fuel.Fill) { Fuel.Fill x = (Fuel.Fill) o[1]; step(road, "تعبئة وقود", (x.litres > 0 ? Odo.n(x.litres, 1) + " لتر" : "") + (x.amount > 0 ? "، " + Odo.cost(this, x.amount) : ""), x.at, Ui.Icon.FUEL, false, false, null); continue; }
            Journal.Event e = (Journal.Event) o[1];
            String len = Ui.remaining((e.till - e.at) / 1000);
            switch (e.kind) {
                case "city": step(road, "دخول " + e.what, "بعد " + km(e.km), e.at, Ui.Icon.PIN, false, false, null); break;
                case "prayer": step(road, "دخل وقت " + e.what, "", e.at, Ui.Icon.CLOCK, false, false, null); break;
                case "khatma": step(road, "الختمة: " + e.what, len, e.at, Ui.Icon.BOOK, false, false, null); break;
                case "library": step(road, "المكتبة: " + e.what, len, e.at, Ui.Icon.PHONES, false, false, null); break;
                case "radio": step(road, "إذاعة القرآن", len, e.at, Ui.Icon.RADIO, false, false, null); break;
                case "stop": {
                    boolean mosque = e.what.equals("mosque");
                    step(road, (mosque ? "وقفة عند مسجد" : e.what.equals("rest") ? "استراحة" : e.what.equals("fuel") ? "وقفة عند محطة" : "وقفة"), len, e.at, mosque ? Ui.Icon.MOSQUE : e.what.equals("fuel") ? Ui.Icon.FUEL : Ui.Icon.PAUSE, false, false, () -> stop(e));
                    break;
                }
                default:
            }
        }
        step(road, t.open ? "الرحلة جارية" : t.to.isEmpty() ? "نهاية الرحلة" : "وصول إلى " + t.to, t.open ? km(t.km) + " حتى الآن" : "", t.open ? 0 : t.end, t.open ? Ui.Icon.NAVI : Ui.Icon.STAR, true, true, null);
    }
    /** What it was is the owner's to say: a car near a mosque has not prayed, nor one at a station filled its tank. */
    private void stop(Journal.Event e) {
        String[] name = {"مسجد", "استراحة", "محطة وقود", "وقفة فقط"}, key = {"mosque", "rest", "fuel", ""};
        new android.app.AlertDialog.Builder(this).setTitle("ماذا كانت هذه الوقفة؟").setItems(name, (d, w) -> { e.what = key[w]; Journal.stopWas(this, e.id, key[w], this::build); }).show();
    }

    /** The road goes down at the right, a sign on it, its words beside it and the hour at the far end. */
    private void step(LinearLayout col, String name, String under, long at, int icon, boolean strong, boolean last, Runnable tap) {
        LinearLayout row = new LinearLayout(this), w = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(10));
        FrameLayout sign = new FrameLayout(this);
        sign.addView(new Road(this, th.line == 0 || Ui.youth() ? Ui.mix(th.bg, th.fg, .2f) : th.muted, col.getChildCount() == 0, last), new FrameLayout.LayoutParams(-1, -1));
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.box(strong ? th.sand : Ui.mix(th.bg, th.sand, .22f), 0, px(4)));
        b.addView(new Ui.Icon(this, icon, strong ? th.sandInk : th.sand), new FrameLayout.LayoutParams(px(4.2f), px(4.2f), Gravity.CENTER));
        sign.addView(b, new FrameLayout.LayoutParams(px(7.4f), px(7.4f), Gravity.CENTER));
        row.addView(sign, new LinearLayout.LayoutParams(px(9), -1));
        w.setOrientation(LinearLayout.VERTICAL);
        w.setGravity(Gravity.CENTER_VERTICAL);
        w.setPadding(0, px(1.2f), 0, px(1.2f));
        w.addView(words(name, 3.4f, th.fg, strong || tap != null));
        if (!under.isEmpty()) w.addView(words(under, 2.7f, th.muted, false));
        row.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.8f)); }});
        if (tap != null) row.addView(pill("ما هي؟", false, tap));
        if (at > 0) row.addView(words(Day.clockOf(at), 3, th.muted, false));
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }
    private static final class Road extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean first, last;
        Road(android.content.Context c, int color, boolean first, boolean last) { super(c); this.first = first; this.last = last; p.setColor(color); }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, h = getHeight(), w = Math.max(2, getWidth() / 22f);
            c.drawRect(x - w / 2, first ? h / 2 : 0, x + w / 2, last ? h / 2 : h, p);
        }
    }
}
