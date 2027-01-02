package sa.urcar.home;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;

/** The room inside the frame: some car screens lie partly under the dashboard's edge. Every page of ours keeps clear of it. */
final class Safe implements Application.ActivityLifecycleCallbacks {
    /** Each edge, in thousandths of the screen's width or height. */
    static final String[] EDGES = {"safe_l", "safe_t", "safe_r", "safe_b"};
    static final int MOST = 60, STEP = 5;
    private static boolean in;

    static void install(Context c) {
        if (in || !(c.getApplicationContext() instanceof Application)) return;
        in = true;
        ((Application) c.getApplicationContext()).registerActivityLifecycleCallbacks(new Safe());
    }
    static int of(Context c, int edge) { return Math.max(0, Math.min(MOST, Prefs.of(c).getInt(EDGES[edge], 0))); }
    static void apply(Activity a) {
        View v = a.findViewById(android.R.id.content);
        if (v == null) return;
        DisplayMetrics m = a.getResources().getDisplayMetrics();
        int l = m.widthPixels * of(a, 0) / 1000, t = m.heightPixels * of(a, 1) / 1000, r = m.widthPixels * of(a, 2) / 1000, b = m.heightPixels * of(a, 3) / 1000;
        if (v.getPaddingLeft() != l || v.getPaddingTop() != t || v.getPaddingRight() != r || v.getPaddingBottom() != b) v.setPadding(l, t, r, b);
    }
    @Override public void onActivityStarted(Activity a) { apply(a); }
    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityResumed(Activity a) { }
    @Override public void onActivityPaused(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { }
}
