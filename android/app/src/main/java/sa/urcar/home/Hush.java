package sa.urcar.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * While the adhan, a dhikr or a du'a is heard, a touch anywhere on the screen, or the wheel's «next» or «previous», stops it at once
 * (the owner). The app's own pages tell of their touches (touch); over another app a window of one dot hears that the
 * screen was touched, not where, and the touch still reaches that app. The wheel's buttons come through a media session:
 * Android gives them to the app whose sound began last.
 */
final class Hush {
    private final Context c;
    private final Runnable key, touched;
    private MediaSession ms;
    private View dot;

    Hush(Context c, Runnable key, Runnable touched) { this.c = c; this.key = key; this.touched = touched; }

    /** From an own page, before the touch goes on to what is under it. */
    static void touch(MotionEvent e) {
        PanelService s = PanelService.live;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && s != null) s.quiet("لمست الشاشة");
    }

    void on() {
        off();
        try {
            if (ms == null) {
                ms = new MediaSession(c, "UrCarDua");
                ms.setCallback(new MediaSession.Callback() {
                    @Override public boolean onMediaButtonEvent(Intent i) {   // not passed on: this press is only for what is heard
                        KeyEvent e = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                        if (e != null && e.getAction() == KeyEvent.ACTION_DOWN) key.run();
                        return true;
                    }
                    @Override public void onSkipToNext() { key.run(); }
                    @Override public void onSkipToPrevious() { key.run(); }
                    @Override public void onPause() { key.run(); }
                    @Override public void onStop() { key.run(); }
                });
            }
            ms.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP)
                    .setState(PlaybackState.STATE_PLAYING, 0, 1f).build());
            ms.setActive(true);
        } catch (Exception ignored) { }
        if (!android.provider.Settings.canDrawOverlays(c)) return;
        View v = new View(c);
        v.setOnTouchListener((x, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE || e.getActionMasked() == MotionEvent.ACTION_DOWN) touched.run();
            return false;
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        try { wm().addView(v, lp); dot = v; } catch (Exception ignored) { }
    }
    /**
     * The voice ended. The session is kept, without a state: Android looks for no other session of an app whose session is
     * released, and one still «paused» would take «play» from the khatma's.
     */
    void off() {
        if (ms != null) try { ms.setPlaybackState(null); ms.setActive(false); } catch (Exception ignored) { }
        View v = dot;
        dot = null;
        if (v != null) try { wm().removeView(v); } catch (Exception ignored) { }
    }
    void release() { off(); if (ms != null) { ms.release(); ms = null; } }
    private WindowManager wm() { return (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); }
}
