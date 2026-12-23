package sa.urcar.home;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * «جوال الراكب»: the picture that joins one phone, the driver's «اسمح», and the end of it (Remote). The code lives only
 * while this page is seen; a phone let in stays when the page is left. It is the passenger who uses it: a picture and
 * one button at a time, so it is not shut on the way.
 */
public class RemoteActivity extends PageActivity {
    private String why;
    private boolean ended;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    @Override boolean asksReading() { return false; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Guest.on(this)) { finish(); return; }
        begin();
    }
    private void begin() { ended = false; why = Remote.open(this); }
    @Override protected void onResume() { if (!isFinishing() && Guest.on(this)) finish(); super.onResume(); }
    @Override protected void onStop() {
        super.onStop();
        h.removeCallbacksAndMessages(null);
        Remote r = Remote.live;
        if (r != null) { r.changed = () -> { }; if (!r.on()) { Remote.end(); ended = true; } }
    }

    @Override void build() {
        if (isFinishing()) return;
        h.removeCallbacksAndMessages(null);
        Remote r = Remote.live;
        frame("جوال الراكب", r != null && r.on() ? "متصل، ولجوال واحد" : "يختار ما يُسمع، ويقترح وجهة، ولا يرى شيئًا غير ذلك");
        if (r == null) {
            message(why != null ? why : "انتهى الاتصال", why != null ? "شغّل نقطة اتصال الجوال وصل الشاشة بها، أو صلهما بشبكة Wi-Fi واحدة، ثم أعد المحاولة." : "الرمز القديم لم يعد يعمل. افتح اتصالًا جديدًا إن أردت.", Ui.Icon.SCREEN);
            act(Ui.Icon.PLAY, "اتصال جديد", true, () -> { begin(); build(); });
            return;
        }
        r.changed = () -> { if (!isFinishing()) build(); };
        if (r.refused) { message("لم يُسمح للجوال", "", Ui.Icon.LOCK); return; }
        if (r.asks()) {
            LinearLayout mid = middle();
            mid.addView(center("هل هذا الرقم على الجوال؟", 4, th.muted));
            android.widget.TextView n = center(Ui.ar(r.digits()), 17, th.fg);
            n.setTypeface(Ui.display(this));
            n.setIncludeFontPadding(false);
            mid.addView(n);
            LinearLayout row = new LinearLayout(this);
            row.addView(big("اسمح", true, () -> r.allow(true)));
            row.addView(big("ارفض", false, () -> r.allow(false)), new LinearLayout.LayoutParams(px(34), px(15)) {{ setMarginStart(px(2.4f)); }});
            mid.addView(row, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(4); }});
            return;
        }
        if (r.on()) {
            LinearLayout mid = middle();
            if (r.wish != null) {
                mid.addView(center("يقترح الراكب", 4, th.muted));
                android.widget.TextView w = center(r.wish[0], 7, th.fg);
                w.setMaxLines(2);
                mid.addView(w);
                LinearLayout row = new LinearLayout(this);
                row.addView(big("انطلق", true, () -> r.wish(true)));
                row.addView(big("لا", false, () -> r.wish(false)), new LinearLayout.LayoutParams(px(34), px(15)) {{ setMarginStart(px(2.4f)); }});
                mid.addView(row, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(4); }});
            } else {
                mid.addView(new Ui.Icon(this, Ui.Icon.PHONES, th.sand), new LinearLayout.LayoutParams(px(16), px(16)));
                mid.addView(center("الجوال متصل", 6, th.fg));
                mid.addView(center(r.queue.isEmpty() ? "ينتهي وحده بعد ١٠ دقائق بلا استخدام، أو ٣ ساعات" : "في الانتظار " + Ui.qty(r.queue.size(), "مقطع واحد", "مقطعان", "مقاطع"), 3.2f, th.muted));
            }
            act(Ui.Icon.STOP, "اقطع الاتصال", r.wish == null, () -> { ended = true; Remote.end(); });
            return;
        }
        LinearLayout both = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        both.setGravity(Gravity.CENTER_VERTICAL);
        int g = px(Ui.youth() ? 2 : 0);
        both.setPadding(g, g, g, g);
        LinearLayout say = new LinearLayout(this);
        say.setOrientation(LinearLayout.VERTICAL);
        long open = Remote.now() - r.heard();
        say.addView(words("امسح الرمز بكاميرا الجوال", 5.4f, th.fg, true));
        say.addView(words("الجوال والشاشة على شبكة واحدة، أو الشاشة متصلة بنقطة اتصال الجوال.", 3.4f, th.fg, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
        if (r.seenAt == 0 && open > 40_000) say.addView(words("لم يصل أي جوال بعد:\nتأكد أن الجوال على شبكة الشاشة نفسها.\nأوقف بيانات الجوال وVPN مؤقتًا.\nبعض الشبكات تعزل الأجهزة: صل الشاشة بنقطة اتصال الجوال.", 3.1f, 0xffe0902a, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
        else { say.addView(words("لا يعمل الرمز إلا وهذه الصفحة مفتوحة، ولجوال واحد، وبعد أن تسمح له هنا.", 2.9f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }}); if (r.seenAt == 0) h.postDelayed(this::build, Math.max(1000, 41_000 - open)); }
        both.addView(say, new LinearLayout.LayoutParams(0, -2, 1));
        try { both.addView(new Qr.Look(this, new Qr(r.link().getBytes("UTF-8")), px(58)), new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(4)); }}); } catch (Exception ignored) { }
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }
    private LinearLayout middle() {
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER);
        mid.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        mid.setPadding(px(10), 0, px(10), 0);
        stage.addView(mid, new FrameLayout.LayoutParams(-1, -1));
        return mid;
    }
    private android.widget.TextView center(String t, float size, int color) { android.widget.TextView v = words(t, size, color, size > 3.5f); v.setGravity(Gravity.CENTER); return v; }
    private void message(String a, String b, int icon) {
        LinearLayout mid = middle();
        mid.addView(new Ui.Icon(this, icon, th.sand), new LinearLayout.LayoutParams(px(14), px(14)));
        mid.addView(center(a, 5, th.fg));
        if (!b.isEmpty()) mid.addView(center(b, 3.3f, th.muted), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.4f); }});
    }
    private View big(String t, boolean strong, Runnable r) {
        android.widget.TextView v = center(t, 5, strong ? th.sandInk : th.fg);
        v.setBackground(strong ? Ui.box(th.sand, 0, px(Ui.youth() ? 7 : 2.4f)) : Ui.youth() ? Ui.box(th.panel, 0, px(7)) : Ui.box(th.panel, th.line, px(2.4f)));
        v.setOnClickListener(x -> r.run());
        v.setLayoutParams(new LinearLayout.LayoutParams(px(34), px(15)));
        return v;
    }
}
