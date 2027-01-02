package sa.urcar.home;

import android.content.Context;

/**
 * «الختمة على قدر الطريق»: the khatma goes on from its place as always, and stops at the end of an ayah or a surah as the
 * way ends, in place of being cut wherever the car stops. Two ways: a time chosen by hand (its end does not move), or the
 * way's own time, looked at again every half minute as the arrival moves. No surah is skipped and nothing is sped up.
 */
final class Wird {
    static final int OFF = 0, FIXED = 1, WAY = 2;
    private static final long LOOK_MS = 30_000;
    private final Context c;
    private final Khatma k;
    private final TripTime way;
    private int mode;
    private Timings.End end;
    private long lookedAt;

    Wird(Context c, Khatma k, TripTime way) { this.c = c; this.k = k; this.way = way; k.wird = this; }

    static boolean auto(Context c) { return Prefs.of(c).getBoolean("wird_auto", false); }
    int mode() { return mode; }
    Timings.End end() { return mode == OFF || !k.on ? null : end; }

    /** The place the khatma goes on from: {surah, ms}, at an ayah's start when its ayahs are timed. */
    int[] from() { int s = k.surah(); return new int[]{s, k.playing() ? k.now() : k.times.startOf(k.reciterId(), s, k.kept())}; }
    Timings.End see(long room) { int[] f = from(); return k.times.fit(k.reciterId(), f[0], f[1], room); }

    /** room: by hand; 0: the way's own. */
    void begin(long room) {
        end = null; lookedAt = 0;
        mode = room > 0 ? FIXED : WAY;
        if (room > 0) aim(see(room));
    }
    void off() { mode = OFF; end = null; k.aim(0, 0); }
    private void aim(Timings.End e) { end = e; if (e == null) k.aim(0, 0); else k.aim(e.surah, e.ms); }

    /** Each second from the service; it looks at the way once in a while. */
    void tick(long now) {
        if (!k.on) { if (mode != OFF) off(); return; }
        if (mode == OFF && auto(c) && !Guest.on(c)) begin(0);
        if (mode != WAY || k.held() != null || now - lookedAt < LOOK_MS) return;
        lookedAt = now;
        long left = way.left(now);
        Timings.End e = left < 0 ? null : see(left);
        if (e == null && left > 0 && end != null) return;   // the last one before the arrival stays the last
        aim(e);
    }

    /** The end was reached: true, the khatma stops here. The way's is let go on when more of the way is left than was thought. */
    boolean reached(long now) {
        if (mode == WAY) {
            long left = way.left(now);
            if (left < 0 || left > Timings.NEAR_END) { end = null; lookedAt = 0; return false; }
        }
        boolean stop = mode != OFF;
        mode = OFF; end = null;
        return stop;
    }
    static String place(Khatma k, Timings.End e) { return k.name(e.surah) + (e.ms < 0 ? "" : " " + Ui.ar(e.ayah)); }
}
