package sa.urcar.home;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «خدماتي»: the one door to what is not on the home screen, in groups; only what is there, and for a guest only what is a guest's. */
public class HubActivity extends PageActivity {
    private static final class One {
        final int icon; final String name, line; final Class<?> page; final boolean guest;
        One(int icon, String name, String line, Class<?> page, boolean guest) { this.icon = icon; this.name = name; this.line = line; this.page = page; this.guest = guest; }
    }
    /** The way in for the driver at any speed; the pages behind it keep themselves shut while driving. */
    @Override boolean asksReading() { return false; }
    @Override void build() {
        boolean guest = Guest.on(this);
        frame("خدماتي", guest ? "وضع الضيف يعمل" : "رحلاتك وخصوصيتك وصحة الشاشة");
        int waiting = guest ? 0 : Care.waiting(this, System.currentTimeMillis());
        Object[][] groups = {
                {"رحلاتي", new One(Ui.Icon.STAR, "أماكني", "ما تقف عنده كثيرًا", PlacesActivity.class, false),
                        new One(Ui.Icon.ROAD, "رحلاتي", "كل رحلة بتفصيلها", TripsActivity.class, false),
                        new One(Ui.Icon.MAP, "جواز السفر", "المدن التي زرتها", PassportActivity.class, false),
                        new One(Ui.Icon.PIN, "موقف السيارة", "مكانها ورمز لجوالك", ParkedActivity.class, false)},
                {"الخصوصية", new One(Ui.Icon.LOCK, "وضع الضيف", guest ? "يعمل، اضغط لإنهائه" : "للورشة والمواقف", GuestActivity.class, true)},
                {"سيارتي", new One(Ui.Icon.CAR, "الصيانة", waiting > 0 ? Ui.qty(waiting, "بند ينتظر", "بندان ينتظران", "بنود تنتظر") : "ما تحتاجه ومتى", CareActivity.class, false),
                        new One(Ui.Icon.FUEL, "سجل الوقود", "الاستهلاك والتكلفة", FuelActivity.class, false)},
                {"أدوات ذكية", new One(Ui.Icon.BOOK, "ورد الطريق", "ختمة بقدر رحلتك", KhatmaActivity.class, false),
                        new One(Ui.Icon.PHONES, "جوال الراكب", "للصوت والوجهة", RemoteActivity.class, false),
                        new One(Ui.Icon.CLOCK, "تذكيراتي", "بوقت أو مكان", RemindActivity.class, false)},
                {"النظام والدعم", new One(Ui.Icon.PULSE, "التشخيص", "ما يعمل وما تعطل", DiagActivity.class, true),
                        new One(Ui.Icon.WHY, "لماذا حدث؟", "القرارات وأسبابها", WhyActivity.class, false),
                        new One(Ui.Icon.SCREEN, "ضبط الشاشة", "الشكل والأذونات", SetupActivity.class, false),
                        new One(Ui.Icon.SHOW, "جرّب المزايا", "عرض تجريبي", DemoActivity.class, false)}};
        // the groups side by side, five tiles across: the whole of it in one look; four when the text is larger, so that no name is cut
        int across = getResources().getDisplayMetrics().widthPixels / u >= 165 ? 5 : 4;
        LinearLayout list = column(), line = null;
        int n = 0, room = 0;
        for (Object[] g : groups) {
            java.util.List<One> in = new java.util.ArrayList<>();
            for (int i = 1; i < g.length; i++) if (!guest || ((One) g[i]).guest) in.add((One) g[i]);
            if (in.isEmpty()) continue;
            if (line == null || in.size() > room) {
                fill(line, room);
                list.addView(line = new LinearLayout(this), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.4f); }});
                room = across;
            }
            room -= in.size();
            LinearLayout box = new LinearLayout(this), row = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.addView(words((String) g[0], 3.2f, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1); setMarginStart(px(1)); }});
            for (One o : in) row.addView(tile(o, n++), cell(1));
            box.addView(row, new LinearLayout.LayoutParams(-1, px(18)));
            line.addView(box, new LinearLayout.LayoutParams(0, -2, in.size()));
        }
        fill(line, room);
    }
    private LinearLayout.LayoutParams cell(int w) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, w); l.setMargins(px(.7f), 0, px(.7f), 0); return l; }
    private void fill(LinearLayout line, int room) { if (line != null && room > 0) line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, room)); }
    private View tile(One o, int i) {
        LinearLayout t = new LinearLayout(this), w = new LinearLayout(this);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(1.8f), 0, px(1.6f), 0);
        t.setBackground(ground(false));
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.youth() ? Ui.box(Round.hue(th, i), 0, px(6)) : Ui.box(Ui.alpha(th.sand, .16f), 0, px(2)));
        b.addView(new Ui.Icon(this, o.icon, Ui.youth() ? Round.hueInk(th) : th.sand), new FrameLayout.LayoutParams(px(5.2f), px(5.2f), Gravity.CENTER));
        t.addView(b, new LinearLayout.LayoutParams(px(9), px(9)));
        w.setOrientation(LinearLayout.VERTICAL);
        TextView a = Ui.text(this, 3.3f * u, Ui.medium(this), th.fg), s = Ui.text(this, 2.4f * u, Ui.regular(this), th.muted);
        a.setText(o.name); s.setText(o.line);
        for (TextView x : new TextView[]{a, s}) { x.setEllipsize(android.text.TextUtils.TruncateAt.END); w.addView(x, new LinearLayout.LayoutParams(-1, -2)); }
        t.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.6f)); }});
        t.setContentDescription(o.name);
        t.setOnClickListener(v -> startActivity(new Intent(this, o.page)));
        return t;
    }
}
