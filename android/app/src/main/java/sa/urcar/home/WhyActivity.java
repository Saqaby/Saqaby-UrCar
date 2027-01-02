package sa.urcar.home;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** «لماذا حدث هذا؟»: the decisions, the newest first, by feature. */
public class WhyActivity extends PageActivity {
    private String only;
    private List<Object[]> rows = new ArrayList<>();
    private TextView none;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); if (Guest.on(this)) finish(); }
    @Override void build() {
        boolean on = Why.on(this);
        frame("لماذا حدث هذا؟", on ? "ما قرره التطبيق وحده وسببه، آخر أسبوعين" : "التسجيل متوقف");
        act(Ui.Icon.TRASH, "امسح", false, () -> new android.app.AlertDialog.Builder(this).setMessage("مسح سجل القرارات كله؟")
                .setPositiveButton("امسح", (d, w) -> Why.clear(this, this::load)).setNegativeButton("لا", null).show());
        act(on ? Ui.Icon.PAUSE : Ui.Icon.PLAY, on ? "أوقف التسجيل" : "سجّل", !on, () -> { Prefs.of(this).edit().putBoolean("why_on", !on).apply(); build(); });
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int g = px(Ui.youth() ? 2 : 0);
        col.setPadding(g, g, g, 0);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout pills = new LinearLayout(this);
        pills.addView(pill("الكل", only == null, () -> { only = null; build(); }));
        for (String[] f : Why.FEATURES) pills.addView(pill(f[1], f[0].equals(only), () -> { only = f[0]; build(); }));
        hs.addView(pills);
        col.addView(hs);
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setAdapter(rowsOf);
        lv.setSelector(new android.graphics.drawable.ColorDrawable(0));
        FrameLayout in = new FrameLayout(this);
        in.addView(lv, new FrameLayout.LayoutParams(-1, -1));
        none = words("لا قرارات بعد. كل قرار يتخذه التطبيق وحده يظهر هنا مع سببه.", 3.2f, th.muted, false);
        none.setGravity(Gravity.CENTER);
        in.addView(none, new FrameLayout.LayoutParams(-1, -1));
        col.addView(in, new LinearLayout.LayoutParams(-1, 0, 1) {{ topMargin = px(1.4f); }});
        stage.addView(col, new FrameLayout.LayoutParams(-1, -1));
        load();
    }
    private void load() { Why.list(this, only, r -> { rows = r; rowsOf.notifyDataSetChanged(); if (none != null) none.setVisibility(r.isEmpty() ? View.VISIBLE : View.GONE); }); }

    private final BaseAdapter rowsOf = new BaseAdapter() {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean isEnabled(int i) { return false; }
        @Override public View getView(int i, View v, ViewGroup p) {
            TextView[] t;
            if (v == null) {
                LinearLayout row = new LinearLayout(WhyActivity.this), card = new LinearLayout(WhyActivity.this), mid = new LinearLayout(WhyActivity.this);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                row.setPadding(0, 0, 0, px(1.2f));
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(px(3), px(1.6f), px(3), px(1.6f));
                card.setBackground(ground(false));
                t = new TextView[]{words("", 2.7f, th.muted, false), words("", 3.4f, th.fg, true), words("", 2.8f, th.muted, false), words("", 2.7f, th.sand, true)};
                card.addView(t[0], new LinearLayout.LayoutParams(px(20), -2));
                mid.setOrientation(LinearLayout.VERTICAL);
                mid.addView(t[1]); mid.addView(t[2]);
                card.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
                card.addView(t[3], new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(2)); }});
                row.addView(card, new LinearLayout.LayoutParams(-1, -2));
                row.setTag(t);
                v = row;
            } else t = (TextView[]) v.getTag();
            Object[] r = rows.get(i);
            t[0].setText(when((Long) r[0])); t[1].setText((String) r[2]); t[2].setText("لأن: " + r[3]); t[3].setText(Why.name((String) r[1]));
            return v;
        }
    };
    /** «اليوم ٧:١٠ ص», «أمس …», «الثلاثاء ٢٢ …» */
    static String when(long at) {
        Calendar a = Calendar.getInstance(), n = Calendar.getInstance();
        a.setTimeInMillis(at);
        int days = 0;
        while (days < 2 && a.get(Calendar.DAY_OF_YEAR) != n.get(Calendar.DAY_OF_YEAR)) { n.add(Calendar.DAY_OF_YEAR, -1); days++; }
        return (days == 0 ? "اليوم" : days == 1 ? "أمس" : Day.weekday(at) + " " + Ui.ar(a.get(Calendar.DAY_OF_MONTH))) + "\n" + Day.clockOf(at);
    }
}
