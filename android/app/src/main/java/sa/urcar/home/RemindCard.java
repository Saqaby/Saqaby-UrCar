package sa.urcar.home;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A reminder that has come due, once the car stands: its words and two buttons, the size of the update's card. */
final class RemindCard {
    private RemindCard() {}
    static int width(Context c) { android.util.DisplayMetrics m = c.getResources().getDisplayMetrics(); return Math.round(620 * Math.min(m.heightPixels / 720f, m.widthPixels / 1280f)); }
    static View view(Context c, Remind.One o, boolean day, Runnable done, Runnable later) {
        Ui.Theme th = new Ui.Theme(day).on(Ui.CLOCK);
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        float u = Math.min(m.heightPixels / 720f, m.widthPixels / 1280f);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setPadding(Math.round(44 * u), Math.round(26 * u), Math.round(44 * u), Math.round(34 * u));
        card.setBackground(Ui.blocks() ? Ui.card(th, 36 * u, true) : Ui.box(th.panel, th.sand, 36 * u, 2));
        TextView a = Ui.text(c, 40 * u, Ui.youth() ? Ui.display(c) : Ui.ruqaa(c), th.sand);
        a.setIncludeFontPadding(true);
        a.setText("تذكير");
        card.addView(a, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Math.round(300 * u), Math.round(26 * u));
        card.addView(new CityCard.Rule(c, th.sand), rl);
        TextView t = Ui.text(c, 42 * u, Ui.medium(c), th.fg);
        t.setSingleLine(false);
        t.setMaxLines(3);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        t.setText(o.text);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = Math.round(12 * u);
        card.addView(t, tl);
        LinearLayout row = new LinearLayout(c);
        row.addView(button(c, th, u, "تم", Ui.Icon.DONE, true, done), new LinearLayout.LayoutParams(0, Math.round(96 * u), 1));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(0, Math.round(96 * u), 1.35f);
        ll.setMarginStart(Math.round(18 * u));
        row.addView(button(c, th, u, "بعد نصف ساعة", Ui.Icon.CLOCK, false, later), ll);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.topMargin = Math.round(26 * u);
        card.addView(row, gl);
        return card;
    }
    private static View button(Context c, Ui.Theme th, float u, String text, int icon, boolean strong, Runnable r) {
        int ink = strong ? th.sandInk : th.fg;
        LinearLayout b = new LinearLayout(c);
        b.setGravity(Gravity.CENTER);
        b.setBackground(strong ? Ui.box(th.sand, 0, 48 * u) : Ui.box(Ui.alpha(th.fg, .1f), 0, 48 * u));
        b.addView(new Ui.Icon(c, icon, ink), new LinearLayout.LayoutParams(Math.round(38 * u), Math.round(38 * u)));
        TextView w = Ui.text(c, 30 * u, Ui.medium(c), ink);
        w.setText(text);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(Math.round(12 * u));
        b.addView(w, l);
        b.setContentDescription(text);
        b.setOnClickListener(v -> r.run());
        return b;
    }
}
