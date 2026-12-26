package sa.urcar.home;

import android.app.Activity;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * A word in the corner of a page opened while the car seems to move: better used standing. It hinders nothing and goes by
 * itself (the owner: GPS may show a standing car creeping, and a passenger may be the one at the screen).
 */
final class Advice {
    private Advice() {}
    static final String WORDS = "يُنصح باستخدام هذه الصفحة عند توقف السيارة";
    static final long STAYS = 6000;

    static boolean due() { PanelService s = PanelService.live; return s != null && s.m.driving(System.currentTimeMillis()); }
    /** @param foot what the page has along its foot, to stand above it */
    static void show(Activity a, Ui.Theme th, float u, int foot) {
        ViewGroup page = a.findViewById(android.R.id.content), in = (ViewGroup) a.getWindow().getDecorView();   // over the page: one that is built again would take it away
        TextView t = Ui.text(a, 2.9f * u, Ui.medium(a), th.fg);
        t.setText(WORDS);
        t.setTag("advice");
        t.setPadding(Math.round(3 * u), Math.round(1.4f * u), Math.round(3 * u), Math.round(1.4f * u));
        t.setBackground(Ui.box(Ui.mix(th.panel2, th.sand, .16f), th.sand, Ui.youth() ? 6 * u : 2 * u));   // not clickable: a touch on it is the page's
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.BOTTOM);
        l.leftMargin = Math.round(2 * u) + page.getPaddingLeft();
        l.bottomMargin = foot + Math.round(2 * u) + page.getPaddingBottom();
        in.addView(t, l);
        t.setAlpha(0);
        t.animate().alpha(1).setDuration(300);
        t.postDelayed(() -> t.animate().alpha(0).setDuration(500).withEndAction(() -> { if (t.getParent() != null) ((ViewGroup) t.getParent()).removeView(t); }), STAYS);
    }
}
