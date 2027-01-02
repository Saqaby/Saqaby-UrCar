package sa.urcar.home;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «وضع الضيف»: on with a tap, off with the number; the first time a number is chosen and the recovery code shown. */
public class GuestActivity extends PageActivity {
    private static final int HOME = 0, CHOOSE = 1, AGAIN = 2, CODE = 3, OUT = 4, RECOVER = 5;
    private int step = -1;
    private String first = "", typed = "", code = "";
    private TextView dots, line;
    private boolean busy;
    private final android.os.Handler clock = new android.os.Handler(android.os.Looper.getMainLooper());

    /** The way out is needed at once, wherever the car is. */
    @Override boolean asksReading() { return !Guest.on(this); }
    @Override protected void onPause() { clock.removeCallbacksAndMessages(null); typed = ""; super.onPause(); }
    @Override public void onBackPressed() { if (step == RECOVER) { step = OUT; typed = ""; build(); } else super.onBackPressed(); }

    @Override void build() {
        clock.removeCallbacksAndMessages(null);
        if (Guest.on(this)) { if (step != RECOVER) step = OUT; }
        else if (step == -1 || step == OUT || step == RECOVER) step = HOME;
        switch (step) {
            case CHOOSE: pad("اختر رمزًا", "من ٤ إلى ٨ أرقام، وبه وحده ينتهي وضع الضيف."); break;
            case AGAIN: pad("أعد الرمز", "للتأكد."); break;
            case CODE: recovery(); break;
            case OUT: pad("وضع الضيف يعمل", "اكتب رمزك لإنهائه."); break;
            case RECOVER: pad("رمز الاستعادة", "الأرقام العشرة التي حفظتها عند اختيار الرمز."); break;
            default: home();
        }
    }

    // ---------------------------------------------------------------- off: what it does, and its two choices
    private void home() {
        boolean pin = Guest.hasPin(this);
        frame("وضع الضيف", "للورشة وخدمة صف السيارات");
        act(Ui.Icon.LOCK, pin ? "فعّل الآن" : "اختر رمزًا وفعّل", true, () -> { if (pin) { Guest.enter(this); goHome(); } else { step = CHOOSE; typed = ""; build(); } });
        if (pin) act(Ui.Icon.EDIT, "غيّر الرمز", false, () -> { step = CHOOSE; typed = ""; build(); });
        LinearLayout list = column();
        card(list, "يُخفى", "البيت والعمل والأماكن والمسافة إليها، والرحلات، وتوقع الوجهة، وسجل القرارات، والإعدادات التي تكشفها. وتبقى الساعة والمواقيت والسرعة والملاحة والصوت.");
        choice(list, "ما أستمع إليه", "موضع الختمة و«تابع» والمفضلة والبودكاست الذي أضفته", new String[]{"يُخفى", "يبقى"}, Prefs.of(this).getBoolean("guest_sound", true),
                v -> Prefs.of(this).edit().putBoolean("guest_sound", v).apply());
        choice(list, "رحلات الضيف", "هل تُضاف إلى دفتر الطريق وأماكنك؟", new String[]{"لا تُسجَّل", "تُسجَّل"}, !Prefs.of(this).getBoolean("guest_trips", false),
                v -> Prefs.of(this).edit().putBoolean("guest_trips", !v).apply());
        card(list, "حدوده", "يحمي بيانات «سيارتك» فقط. لا يقفل أندرويد ولا التطبيقات الأخرى: خرائط Google مثلًا تحتفظ بأماكنك وحدها، ومن يصل إلى إعدادات أندرويد يستطيع مسح بيانات التطبيق كلها.");
    }
    private void card(LinearLayout list, String head, String text) {
        LinearLayout k = box(list);
        k.addView(words(head, 3.4f, th.sand, true));
        k.addView(words(text, 3, th.fg, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(.6f); }});
    }
    private LinearLayout box(LinearLayout list) {
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(px(3.4f), px(2), px(3.4f), px(2.2f));
        k.setBackground(ground(false));
        list.addView(k, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.6f); }});
        return k;
    }
    private void choice(LinearLayout list, String head, String text, String[] two, boolean firstOn, java.util.function.Consumer<Boolean> set) {
        LinearLayout k = box(list), row = new LinearLayout(this), t = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(words(head, 3.4f, th.sand, true));
        t.addView(words(text, 2.8f, th.muted, false));
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(pill(two[0], firstOn, () -> { set.accept(true); build(); }));
        row.addView(pill(two[1], !firstOn, () -> { set.accept(false); build(); }));
        k.addView(row);
    }

    // ---------------------------------------------------------------- the number: our own keys, large; no keyboard comes up
    private void pad(String title, String sub) {
        frame(title, null);
        if (step == OUT) act(Ui.Icon.WHY, "نسيت الرمز", false, () -> { step = RECOVER; typed = ""; build(); });
        LinearLayout both = new LinearLayout(this), words = new LinearLayout(this), keys = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        both.setGravity(Gravity.CENTER);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER);
        words.addView(new Ui.Icon(this, Ui.Icon.LOCK, th.sand), new LinearLayout.LayoutParams(px(14), px(14)));
        dots = words("", 8, th.fg, true);
        dots.setGravity(Gravity.CENTER);
        words.addView(dots, new LinearLayout.LayoutParams(-1, px(13)) {{ topMargin = px(2); }});
        line = words(sub, 3, th.muted, false);
        line.setGravity(Gravity.CENTER);
        words.addView(line, new LinearLayout.LayoutParams(-1, -2));
        both.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        keys.setOrientation(LinearLayout.VERTICAL);
        keys.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        for (String r : new String[]{"123", "456", "789", "<0>"}) {
            LinearLayout row = new LinearLayout(this);
            for (char ch : r.toCharArray()) {
                View k;
                if (ch == '<' || ch == '>') {
                    FrameLayout f = Round.ball(this, ch == '<' ? Ui.Icon.TRASH : Ui.Icon.DONE, ch == '>' ? th.sandInk : th.fg, ch == '>' ? th.sand : th.panel2, 16 * u, ch == '<' ? "احذف رقمًا" : "تم", () -> key(ch));
                    k = f;
                } else {
                    TextView t = words(Ui.ar(ch), 6.4f, th.fg, true);
                    t.setGravity(Gravity.CENTER);
                    t.setBackground(Ui.box(th.panel, Ui.youth() ? 0 : th.line, px(16)));
                    t.setContentDescription(String.valueOf(ch));
                    t.setOnClickListener(v -> key(ch));
                    k = t;
                }
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(22), px(16));
                l.setMargins(px(.8f), px(.8f), px(.8f), px(.8f));
                row.addView(k, l);
            }
            keys.addView(row);
        }
        both.addView(keys, new LinearLayout.LayoutParams(-2, -2) {{ setMarginEnd(px(6)); }});
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
        show();
        waiting();
    }
    private void show() {
        StringBuilder b = new StringBuilder();
        if (step == RECOVER) b.append(Ui.ar(typed)); else for (int i = 0; i < typed.length(); i++) b.append(i > 0 ? " " : "").append('●');
        dots.setText(b);
    }
    /** The wait after wrong tries, counted down. */
    private void waiting() {
        if (step != OUT && step != RECOVER) return;
        long w = Guest.waitMs(this);
        if (w <= 0) { if (line.getTag() != null) { line.setTag(null); line.setText("جرّب الآن."); } return; }
        line.setTag("w");
        line.setText("محاولات كثيرة. انتظر " + (w >= 60_000 ? Ui.minutes((int) Math.ceil(w / 60_000.0)) : Ui.ar((w + 999) / 1000) + " ثانية"));
        clock.postDelayed(this::waiting, 1000);
    }
    private void key(char ch) {
        if (busy) return;
        if (ch == '<') { if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1); show(); return; }
        if (ch != '>') { if (typed.length() < (step == RECOVER ? 10 : 8)) typed += ch; show(); return; }
        if (step == CHOOSE) {
            if (typed.length() < 4) { line.setText("أربعة أرقام على الأقل."); return; }
            first = typed; typed = ""; step = AGAIN; build();
        } else if (step == AGAIN) {
            if (!typed.equals(first)) { typed = ""; step = CHOOSE; build(); line.setText("لم يتطابقا. اختر من جديد."); return; }
            busy = true;
            line.setText("لحظة…");
            Guest.setPin(this, typed, r -> { busy = false; first = typed = ""; if (r == null) { line.setText("لم يُحفظ الرمز. أعد المحاولة."); return; } code = r; step = CODE; if (!isFinishing()) build(); });
        } else if (!typed.isEmpty()) {
            busy = true;
            line.setText("لحظة…");
            boolean rec = step == RECOVER;
            Guest.tryOut(this, typed, rec, r -> {
                busy = false; typed = "";
                if (r == Guest.OK) { android.widget.Toast.makeText(this, rec ? "انتهى وضع الضيف. اختر رمزًا جديدًا حين تحتاجه" : "انتهى وضع الضيف", android.widget.Toast.LENGTH_LONG).show(); goHome(); return; }
                show();
                line.setText(rec ? "رمز الاستعادة غير صحيح." : "الرمز غير صحيح.");
                waiting();
            });
        }
    }

    // ---------------------------------------------------------------- the recovery code, this once
    private void recovery() {
        frame("رمز الاستعادة", "يظهر هذه المرة فقط");
        act(Ui.Icon.DONE, "حفظته، فعّل الآن", true, () -> { code = ""; step = HOME; Guest.enter(this); goHome(); });
        act(Ui.Icon.BACK, "حفظته، لاحقًا", false, () -> { code = ""; step = HOME; build(); });
        LinearLayout both = new LinearLayout(this), t = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        both.setGravity(Gravity.CENTER);
        both.setPadding(px(6), 0, px(6), 0);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView n = words(Ui.ar(code.substring(0, 5) + " \u200e " + code.substring(5)), 9, th.sand, true);
        n.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.addView(n);
        t.addView(words("صوّره بجوالك الآن أو اكتبه بعيدًا عن السيارة. إن نسيت رمزك فهو الذي يخرجك من وضع الضيف.\n\nإن ضاعا معًا: امسح بيانات «سيارتك» من إعدادات أندرويد، فتذهب بياناتها كلها ويبدأ التطبيق من جديد.", 3.1f, th.fg, false),
                new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
        both.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        try { both.addView(new Qr.Look(this, new Qr(("سيارتك، رمز استعادة وضع الضيف: " + code).getBytes("UTF-8")), px(40)), new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(4)); }}); } catch (Exception ignored) { }
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }
    /** Back to the home screen, over any page of ours that is open under this one. */
    private void goHome() {
        startActivity(new android.content.Intent(this, HomeActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }
}
