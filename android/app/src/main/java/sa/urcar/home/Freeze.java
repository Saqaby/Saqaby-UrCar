package sa.urcar.home;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The home screen held as it is (the panel, the gauge or the clock opened wide): every touch is refused until it is
 * let go, against a stray touch or a child's hand. Two fingers drawn down freeze it, two drawn up free it (the owner's
 * choice: each way its own, and every touch panel knows two fingers). What is shown goes on living: the time, the
 * speed, the guidance and the sound. Never kept across a restart, so the screen cannot be locked for good.
 */
final class Freeze {
    static final int HINT = 2600;
    static final float WAY = .16f;   // of the screen's height
    static boolean on;
    private final FrameLayout root;
    private final Runnable cancelUnder;
    private final Runnable hide = this::hide;
    private final float[] x = new float[2], y = new float[2];
    private boolean mine, armed;
    private View note;

    Freeze(FrameLayout root, Runnable cancelUnder) { this.root = root; this.cancelUnder = cancelUnder; }

    static boolean allowed(Context c) { return Smart.on(c, "freeze", true); }

    /** True: the touch is taken here, and nothing under it is to see it. */
    boolean touch(MotionEvent e, boolean ready) {
        int a = e.getActionMasked(), n = e.getPointerCount();
        if (a == MotionEvent.ACTION_DOWN) {
            armed = false;
            mine = on;
            if (on) note();
        } else if (a == MotionEvent.ACTION_POINTER_DOWN) {
            armed = n == 2 && (on || ready && allowed(root.getContext()));   // a third finger: a hand, not this
            if (armed) for (int i = 0; i < 2; i++) { x[i] = e.getX(i); y[i] = e.getY(i); }
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (armed && n == 2 && drawn(e)) {
                armed = false;
                if (!mine) { mine = true; cancelUnder.run(); }
                on = !on;
                note();
            }
        } else armed = false;
        return mine;
    }
    /** Both fingers, the way that is wanted now (down to freeze, up to free), and more up or down than aside. */
    private boolean drawn(MotionEvent e) {
        float way = WAY * (root.getHeight() > 0 ? root.getHeight() : 720);
        for (int i = 0; i < 2; i++) {
            float dy = (e.getY(i) - y[i]) * (on ? -1 : 1), dx = Math.abs(e.getX(i) - x[i]);
            if (dy < way || dy < 1.5f * dx) return false;
        }
        return true;
    }
    /** The home screen left the front. */
    void left() { armed = false; hide(); }

    private void note() {
        hide();
        Context c = root.getContext();
        float u = (root.getHeight() > 0 ? root.getHeight() : 720) / 720f;
        Ui.Theme th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        LinearLayout box = new LinearLayout(c);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(Math.round(30 * u), Math.round(16 * u), Math.round(30 * u), Math.round(16 * u));
        box.setBackground(Ui.box(th.panel, th.sand, 40 * u, 2));
        box.setElevation(30);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Math.round(42 * u), Math.round(42 * u));
        il.setMarginEnd(Math.round(16 * u));
        box.addView(new Ui.Icon(c, on ? Ui.Icon.LOCK : Ui.Icon.DONE, th.sand), il);
        TextView t = Ui.text(c, 30 * u, Ui.medium(c), th.fg);
        t.setText(on ? "الشاشة مجمّدة. اسحب بإصبعين إلى الأعلى لتحريرها" : "تحررت الشاشة");
        box.addView(t);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = Math.round(24 * u);   // over the buttons, which do nothing now: the clock stays seen
        root.addView(note = box, lp);
        root.postDelayed(hide, HINT);
    }
    private void hide() {
        root.removeCallbacks(hide);
        if (note != null) { root.removeView(note); note = null; }
    }
    boolean noted() { return note != null; }
}
