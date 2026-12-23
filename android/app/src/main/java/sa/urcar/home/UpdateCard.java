package sa.urcar.home;

import android.content.Context;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A new version, downloaded and waiting: a card the size of a city's welcome, with one big button (the owner: also while driving). */
final class UpdateCard {
    private UpdateCard() {}
    private static float u(Context c) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.min(m.heightPixels / 720f, m.widthPixels / 1280f);
    }
    static int width(Context c) { return Math.round(620 * u(c)); }

    static View view(Context c, int version, boolean day, Runnable install) {
        Ui.Theme th = new Ui.Theme(day).on(Ui.CLOCK);
        float u = u(c);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setPadding(Math.round(50 * u), Math.round(30 * u), Math.round(50 * u), Math.round(38 * u));
        card.setBackground(Ui.blocks() ? Ui.card(th, 36 * u, true) : Ui.box(th.panel, th.sand, 36 * u, 2));   // as the city's
        TextView a = Ui.text(c, 46 * u, Ui.youth() ? Ui.display(c) : Ui.ruqaa(c), th.fg);
        a.setIncludeFontPadding(true);
        a.setText("تحديث جديد");
        card.addView(a, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Math.round(300 * u), Math.round(26 * u));
        rl.topMargin = Math.round(4 * u);
        card.addView(new CityCard.Rule(c, th.sand), rl);
        TextView t = Ui.text(c, 32 * u, Ui.medium(c), th.muted);
        t.setText("الإصدار " + Ui.ar(version));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Math.round(8 * u);
        card.addView(t, tl);

        LinearLayout go = new LinearLayout(c);
        go.setGravity(Gravity.CENTER);
        go.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        go.setBackground(Ui.box(th.sand, 0, 62 * u));
        go.addView(new Ui.Icon(c, Ui.Icon.DOWNLOAD, th.sandInk), new LinearLayout.LayoutParams(Math.round(62 * u), Math.round(62 * u)));
        TextView w = Ui.text(c, 56 * u, Ui.display(c), th.sandInk);
        w.setText("تثبيت");
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.setMarginStart(Math.round(18 * u));
        go.addView(w, wl);
        go.setContentDescription("تثبيت");
        go.setOnClickListener(v -> install.run());
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, Math.round(124 * u));
        gl.topMargin = Math.round(20 * u);
        card.addView(go, gl);
        return card;
    }
}
