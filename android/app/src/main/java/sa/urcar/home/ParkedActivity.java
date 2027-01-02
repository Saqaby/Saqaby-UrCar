package sa.urcar.home;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** «أين أوقفت سيارتي؟»: the place saved at a stop, its code for the phone, and what is known of its fix. */
public class ParkedActivity extends PageActivity {
    private Parked at;
    private boolean read;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Guest.on(this)) { finish(); return; }
        boolean save = b == null && getIntent().getBooleanExtra("save", false);
        Parked.read(this, p -> { read = true; at = p; if (save) here(); else if (!isFinishing()) build(); });
    }
    /** Here and now, as the GPS last knew it. */
    private void here() {
        PanelService s = PanelService.live;
        Parked p = s == null ? null : s.placeHere();
        if (p == null) { Toast.makeText(this, "لم يصل موقع منذ تشغيل الشاشة", Toast.LENGTH_LONG).show(); build(); return; }
        at = p;
        p.keep(this);
        build();
    }
    @Override void build() {
        frame("أين أوقفت سيارتي؟", at == null ? null : "حُفظ " + WhyActivity.when(at.at).replace('\n', ' '));
        if (!read) return;
        if (at == null) {
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setGravity(Gravity.CENTER);
            mid.addView(new Ui.Icon(this, Ui.Icon.PIN, th.sand), new LinearLayout.LayoutParams(px(16), px(16)));
            TextView t = words("لا مكان محفوظ. احفظه حين تقف، ثم صوّر الرمز بجوالك.", 3.6f, th.fg, false);
            t.setGravity(Gravity.CENTER);
            mid.addView(t, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(3); }});
            stage.addView(mid, new FrameLayout.LayoutParams(-1, -1));
            act(Ui.Icon.PIN, "احفظ مكانها الآن", true, this::here);
            return;
        }
        act(Ui.Icon.TRASH, "احذف", false, () -> new AlertDialog.Builder(this).setMessage("حذف مكان السيارة المحفوظ؟").setPositiveButton("احذف", (d, w) -> { Parked.forget(this); at = null; build(); }).setNegativeButton("لا", null).show());
        act(Ui.Icon.PIN, "احفظ من جديد", false, () -> new AlertDialog.Builder(this).setMessage("استبدال المكان المحفوظ بمكان السيارة الآن؟").setPositiveButton("استبدل", (d, w) -> here()).setNegativeButton("لا", null).show());
        act(Ui.Icon.MAP, "على الخريطة", true, () -> { if (PanelService.live != null) PanelService.live.showOnMap(at.lat, at.lon); });

        LinearLayout both = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        both.setGravity(Gravity.CENTER_VERTICAL);
        int g = px(Ui.youth() ? 2 : 0);
        both.setPadding(g, g, g, g);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(list);
        both.addView(sv, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout row = new LinearLayout(this);
        field(row, "الطابق", at.floor, "مثل: ٢ أو القبو", v -> at.floor = v, 0);
        field(row, "رقم الموقف", at.spot, "مثل: ب ١٤", v -> at.spot = v, 1);
        field(row, "ملاحظة", at.note, "مثل: قرب المصعد", v -> at.note = v, 2);
        list.addView(row, new LinearLayout.LayoutParams(-1, px(15)));

        String bad = at.old() ? "آخر موقع معروف كان " + Diag.ago(at.at - at.fixAt) + " من الحفظ، فقد لا يكون هذا مكانها. اكتب الطابق ورقم الموقف."
                : at.wide() ? (at.acc < 0 ? "لم يذكر GPS دقته، فقد يبعد المكان." : "الدقة ضعيفة: قد يبعد المكان نحو " + Ui.ar(Math.round(at.acc)) + " م.") : null;
        LinearLayout fix = card();
        fix.addView(words(bad == null ? "الدقة نحو " + Ui.ar(Math.round(at.acc)) + " م" : "تنبّه", 3.2f, bad == null ? th.sand : 0xffe0902a, true));
        fix.addView(words(bad == null ? "أُخذ الموقع لحظة الحفظ. GPS قد لا يعمل داخل المواقف المغطاة." : bad, 2.9f, th.fg, false));
        list.addView(fix, gap());

        LinearLayout co = card();
        TextView n = words(at.coords(), 3.4f, th.fg, true);
        n.setTextDirection(View.TEXT_DIRECTION_LTR);
        co.addView(words("الإحداثيات، اضغط لنسخها", 2.8f, th.muted, false));
        co.addView(n);
        co.setContentDescription("انسخ الإحداثيات");
        co.setOnClickListener(v -> {
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("", at.coords()));
            Toast.makeText(this, "نُسخت", Toast.LENGTH_SHORT).show();
        });
        list.addView(co, gap());

        LinearLayout qr = new LinearLayout(this);
        qr.setOrientation(LinearLayout.VERTICAL);
        qr.setGravity(Gravity.CENTER_HORIZONTAL);
        try { qr.addView(new Qr.Look(this, new Qr(at.link().getBytes("UTF-8")), px(46)), new LinearLayout.LayoutParams(-2, -2)); } catch (Exception ignored) { }
        TextView say = words("صوّره بالجوال. الرمز يُصنع هنا، وفتح الرابط يعطي خرائط Google هذا المكان.", 2.6f, th.muted, false);
        say.setGravity(Gravity.CENTER);
        qr.addView(say, new LinearLayout.LayoutParams(px(46), -2) {{ topMargin = px(1); }});
        both.addView(qr, new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(4)); }});
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }
    private LinearLayout.LayoutParams gap() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(1.6f); return l; }
    private LinearLayout card() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(px(3), px(1.8f), px(3), px(1.8f));
        b.setBackground(ground(false));
        return b;
    }
    private void field(LinearLayout row, String name, String value, String hint, java.util.function.Consumer<String> set, int i) {
        LinearLayout b = card();
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.addView(words(name, 2.8f, th.sand, true));
        TextView v = words(value.isEmpty() ? "أضف" : Ui.ar(value), 3.8f, value.isEmpty() ? th.muted : th.fg, !value.isEmpty());
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.addView(v);
        b.setContentDescription(name);
        b.setOnClickListener(x -> {
            EditText in = new EditText(this);
            in.setText(value); in.setSelection(value.length()); in.setHint(hint); in.setTextSize(26); in.setSingleLine(true);
            new AlertDialog.Builder(this).setTitle(name).setView(in).setPositiveButton("حفظ", (d, w) -> { set.accept(in.getText().toString().trim()); at.keep(this); build(); }).setNegativeButton("إلغاء", null).show();
        });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
        if (i > 0) l.setMarginStart(px(1.6f));
        row.addView(b, l);
    }
}
