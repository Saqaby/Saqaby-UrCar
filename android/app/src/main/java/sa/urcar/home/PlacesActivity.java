package sa.urcar.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/**
 * «أماكني» (the star beside the destinations): the places the car keeps stopping at, a card each, the most visited
 * first: its name, the city and how far, the visits and the last one. A tap on the card starts the way to it; under it
 * «تسمية», «عرض الموقع» (on the map, to know what it is, no way started) and «حذف». The city is from the app's own
 * list (Cities): nothing about the places leaves the screen until the owner opens one in a map.
 */
public class PlacesActivity extends Activity {
    private Ui.Theme th;
    private LinearLayout list;
    private Cities cities;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        cities = new Cities(this);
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
        setContentView(root);
    }
    @Override protected void onResume() { super.onResume(); build(); }

    private void build() {
        list.removeAllViews();
        List<Object[]> ps = Smart.places(this);
        if (ps.isEmpty()) {
            TextView n = Ui.text(this, 22, Ui.regular(this), th.muted);
            n.setSingleLine(false);
            n.setText("لا أماكن بعد. المكان الذي تقف عنده ٣ مرات أو أكثر يظهر هنا.");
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
        acts.addView(action(Ui.Icon.EDIT, "تسمية", () -> rename(index, name)), third(0));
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

    private void rename(int index, String name) {
        EditText in = new EditText(this);
        in.setText(name);
        in.setSelection(name.length());
        in.setHint("مثل: النادي، بيت الوالد");
        in.setTextSize(26);
        in.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("اسم المكان").setView(in)
                .setPositiveButton("حفظ", (d, w) -> { Smart.edit(this, index, in.getText().toString(), false, true); build(); })
                .setNegativeButton("إلغاء", null).show();
    }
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
    static String count(int n, String few, String many) { return Ui.ar(n) + " " + (n % 100 >= 3 && n % 100 <= 10 ? few : many); }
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
