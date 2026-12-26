package sa.urcar.home;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** «التشخيص»: each thing with a coloured light and a few words; a tap opens its reason, what to do, and the test again. */
public class DiagActivity extends PageActivity {
    private String open = "";
    private final android.os.Handler wait = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean tried;

    @Override protected void onPause() { wait.removeCallbacksAndMessages(null); super.onPause(); }
    @Override public void onBackPressed() { if (!open.isEmpty()) { open = ""; build(); } else super.onBackPressed(); }

    @Override void build() {
        if (!tried) { tried = true; if (Net.online(this)) Diag.netTry(this, () -> { if (!isFinishing()) build(); }); }
        List<Diag.Row> rows = Diag.look(this);
        for (Diag.Row r : rows) if (r.key.equals(open)) { one(r); return; }
        int bad = 0, warn = 0;
        for (Diag.Row r : rows) { if (r.state == Diag.BAD) bad++; if (r.state == Diag.WARN) warn++; }
        frame("التشخيص", bad + warn == 0 ? "كل شيء سليم" : (bad > 0 ? Ui.ar(bad) + (bad == 1 ? " يحتاج إصلاحًا" : " تحتاج إصلاحًا") : "") + (bad > 0 && warn > 0 ? "، و" : "") + (warn > 0 ? Ui.ar(warn) + " للانتباه" : ""));
        act(Ui.Icon.NEXTUP, "أعد الاختبار", true, () -> { Diag.netTried = 0; tried = false; build(); });
        act(Ui.Icon.INFO, "أبلغ عن مشكلة", false, () -> { Prefs.put(this, "set_tab", "about"); startActivity(new android.content.Intent(this, SettingsActivity.class).putExtra("open", "report")); });
        if (!Guest.on(this)) act(Ui.Icon.WHY, "لماذا؟", false, () -> startActivity(new android.content.Intent(this, WhyActivity.class)));
        LinearLayout list = column();
        // what needs a hand first, then the rest as they are
        java.util.List<Diag.Row> in = new java.util.ArrayList<>();
        for (int st : new int[]{Diag.BAD, Diag.WARN}) for (Diag.Row r : rows) if (r.state == st) in.add(r);
        for (Diag.Row r : rows) if (r.state == Diag.OK || r.state == Diag.NONE) in.add(r);
        for (int i = 0; i < in.size(); i += 3) {
            LinearLayout row = new LinearLayout(this);
            for (int k = 0; k < 3; k++) {
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
                if (k > 0) l.setMarginStart(px(1.6f));
                row.addView(i + k < in.size() ? tile(in.get(i + k)) : new View(this), l);
            }
            list.addView(row, new LinearLayout.LayoutParams(-1, px(13)) {{ bottomMargin = px(1.6f); }});
        }
    }
    private int light(int state) { return state == Diag.OK ? 0xff2fa866 : state == Diag.WARN ? 0xffe9a24b : state == Diag.BAD ? 0xffd9483b : th.muted; }
    private View lamp(int state) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.box(light(state), 0, px(3)));
        if (state != Diag.NONE) f.addView(new Ui.Icon(this, state == Diag.OK ? Ui.Icon.DONE : Ui.Icon.INFO, 0xffffffff), new FrameLayout.LayoutParams(px(3.4f), px(3.4f), Gravity.CENTER));   // a sign beside the colour, for whoever does not tell them apart
        return f;
    }
    private View tile(Diag.Row r) {
        LinearLayout t = new LinearLayout(this), w = new LinearLayout(this);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(2.6f), px(1), px(2.6f), px(1));
        t.setBackground(ground(false));
        t.addView(lamp(r.state), new LinearLayout.LayoutParams(px(5.4f), px(5.4f)));
        w.setOrientation(LinearLayout.VERTICAL);
        TextView a = Ui.text(this, 3.3f * u, Ui.medium(this), th.fg), b = Ui.text(this, 2.6f * u, Ui.regular(this), th.muted);
        a.setText(r.name); b.setText(r.said);
        for (TextView x : new TextView[]{a, b}) { x.setEllipsize(TextUtils.TruncateAt.END); w.addView(x, new LinearLayout.LayoutParams(-1, -2)); }
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1);
        wl.setMarginStart(px(2.2f));
        t.addView(w, wl);
        t.setContentDescription(r.name);
        t.setOnClickListener(v -> { open = r.key; build(); });
        return t;
    }

    /** One of them: what it is now, the likely reason, what to do. */
    private void one(Diag.Row r) {
        frame(r.name, r.said);
        act(Ui.Icon.NEXTUP, "أعد الاختبار", true, () -> {
            if (r.again != null) r.again.run();
            Toast.makeText(this, "يُختبر…", Toast.LENGTH_SHORT).show();
            Runnable then = () -> { if (!isFinishing()) build(); };
            if (r.key.equals("net")) Diag.netTry(this, then); else wait.postDelayed(then, r.key.equals("wx") || r.key.equals("upd") || r.key.equals("gps") ? 4000 : 600);
        });
        if (r.go != null && !Guest.on(this)) act(Ui.Icon.GEAR, r.goName, false, () -> {
            try { startActivity(r.go); } catch (Exception e) { try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS)); } catch (Exception ignored) { } }
        });
        act(Ui.Icon.APPS, "الكل", false, () -> { open = ""; build(); });
        LinearLayout list = column(), head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(3.4f), px(2.4f), px(3.4f), px(2.4f));
        head.setBackground(ground(false));
        head.addView(lamp(r.state), new LinearLayout.LayoutParams(px(8), px(8)));
        head.addView(words(r.said, 4.4f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(3)); }});
        list.addView(head, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.6f); }});
        for (String[] s : new String[][]{{"المعنى والسبب المرجح", r.cause}, {"ما العمل", r.steps}}) {
            if (s[1].isEmpty()) continue;
            LinearLayout k = new LinearLayout(this);
            k.setOrientation(LinearLayout.VERTICAL);
            k.setPadding(px(3.4f), px(2), px(3.4f), px(2.2f));
            k.setBackground(ground(false));
            k.addView(words(s[0], 3.2f, th.sand, true));
            k.addView(words(s[1], 3.6f, th.fg, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(.6f); }});
            list.addView(k, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.6f); }});
        }
        if (r.cause.isEmpty() && r.steps.isEmpty()) list.addView(words("لا يحتاج شيئًا.", 3.4f, th.muted, false));
    }
}
