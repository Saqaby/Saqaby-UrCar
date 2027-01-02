package sa.urcar.home;

import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How long is left of the way, from what is truly known, the best first: the navigation app's own arrival; the owner's
 * trips before between these two places; the distance to the destination at the pace of the owner's own trips. Nothing
 * known: nothing said.
 */
final class TripTime {
    static final int NONE = 0, NAV = 1, TRIPS = 2, FAR = 3;
    private final Context c;
    private double la = 999, lo;             // where the car is going, when it is known
    private double fromLa = 999, fromLo;
    private long start, whole;               // the trip's start, and how long such a trip takes
    private int kind;
    TripTime(Context c) { this.c = c; }

    void began(double a, double o, long now) { fromLa = a; fromLo = o; start = now; la = 999; whole = 0; kind = NONE; }
    /** Going there: chosen by the owner, or the guess of this hour. */
    void toward(double a, double o, long now) {
        la = a; lo = o; whole = 0; kind = NONE;
        if (start == 0 || Guest.on(c)) return;
        final double fa = fromLa, fo = fromLo; final long at = now;
        Store.read(c, d -> look(d, fa, fo, a, o), r -> {
            if (r == null || la != a || lo != o) return;
            if (r[0] > 0) { whole = r[0]; kind = TRIPS; }
            else if (r[1] > 0) {   // from where the car was when it was chosen
                double[] h = PanelService.live != null ? PanelService.live.here() : new double[]{fa, fo};
                whole = at - start + (long) (Day.km(h[0], h[1], a, o) * r[1]); kind = FAR;
            }
        });
    }
    void over() { start = 0; whole = 0; la = 999; kind = NONE; }

    /** {the middle of the trips between the two places, ms per straight km of all trips}; 0: too few to say. */
    static long[] look(android.database.sqlite.SQLiteDatabase d, double fa, double fo, double ta, double to) {
        List<Long> same = new ArrayList<>(), pace = new ArrayList<>();
        try (Cursor q = d.rawQuery("SELECT till - start, la0, lo0, la1, lo1 FROM trip WHERE open = 0 AND guest = 0 AND la0 < 90 AND la1 < 90 AND till > start ORDER BY start DESC LIMIT 600", null)) {
            while (q.moveToNext()) {
                long t = q.getLong(0);
                double a0 = q.getDouble(1), o0 = q.getDouble(2), a1 = q.getDouble(3), o1 = q.getDouble(4), km = Day.km(a0, o0, a1, o1);
                if (same.size() < 20 && Day.km(a0, o0, fa, fo) <= Smart.NEAR && Day.km(a1, o1, ta, to) <= Smart.NEAR) same.add(t);
                if (km >= 2) pace.add((long) (t / km));
            }
        }
        return new long[]{same.size() >= 2 ? mid(same) : 0, pace.size() >= 5 ? mid(pace) : 0};
    }
    private static long mid(List<Long> l) { Collections.sort(l); return l.get(l.size() / 2); }

    /** ms left; -1: not known (or the trip is longer than such trips are). */
    long left(long now) {
        if (NotiListener.navigating()) { long n = said(NotiListener.navEta, now); if (n > 0) return n; }
        return whole > 0 && start > 0 && start + whole > now ? start + whole - now : -1;
    }
    int kind(long now) { return NotiListener.navigating() && said(NotiListener.navEta, now) > 0 ? NAV : left(now) > 0 ? kind : NONE; }
    static String how(int kind) { return kind == NAV ? "من تطبيق الملاحة" : kind == TRIPS ? "من رحلاتك السابقة على هذا الطريق" : kind == FAR ? "تقدير من المسافة وسرعة رحلاتك" : ""; }

    private static final String E = "(?![\\p{L}])";
    private static final Pattern H = Pattern.compile("(\\d+)\\s*(?:ساعات|ساعة|س|hours?|hrs?|h)" + E, Pattern.CASE_INSENSITIVE), M = Pattern.compile("(\\d+)\\s*(?:دقائق|دقيقة|د|minutes?|mins?|min)" + E, Pattern.CASE_INSENSITIVE),
            CLOCK = Pattern.compile("(?<!\\d)(\\d{1,2}):(\\d{2})\\s*(ص|م|am|pm)?" + E, Pattern.CASE_INSENSITIVE);
    /** «٤٥ دقيقة، ٣٠ كم، ٤:٥٠ م»: the time left, in ms; -1 when it does not say. */
    static long said(String eta, long now) {
        StringBuilder b = new StringBuilder();
        for (char ch : eta.toCharArray()) if (ch >= '٠' && ch <= '٩') b.append((char) ('0' + ch - '٠')); else if (ch == '\u00a0' || ch == '\u202f') b.append(' '); else if (Character.getType(ch) != Character.FORMAT) b.append(ch);
        String s = b.toString();
        Matcher h = H.matcher(s), m = M.matcher(s);
        boolean ah = h.find(), am = m.find();
        long hr = ah ? Long.parseLong(h.group(1)) : 0;
        if (!ah) { if (Pattern.compile("(?<!\\p{L})ساعتان|(?<!\\p{L})ساعتين").matcher(s).find()) { hr = 2; ah = true; } else if (Pattern.compile("(?<!\\p{L})ساعة(?!\\p{L})").matcher(s).find()) { hr = 1; ah = true; } }
        if (ah || am) { long t = hr * 60 + (am ? Long.parseLong(m.group(1)) : 0); return t > 0 && t < 24 * 60 ? t * 60_000L : -1; }
        Matcher k = CLOCK.matcher(s);
        if (!k.find()) return -1;
        int hh = Integer.parseInt(k.group(1)), mm = Integer.parseInt(k.group(2));
        if (hh > 23 || mm > 59) return -1;
        String half = k.group(3) == null ? "" : k.group(3).toLowerCase(java.util.Locale.ROOT);
        long best = -1;
        for (int add : half.isEmpty() && hh <= 12 ? new int[]{0, 12} : new int[]{half.equals("م") || half.equals("pm") ? 12 : 0}) {   // no half said: the nearer to come
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(now);
            c.set(java.util.Calendar.HOUR_OF_DAY, half.isEmpty() && hh > 12 ? hh : hh % 12 + add); c.set(java.util.Calendar.MINUTE, mm); c.set(java.util.Calendar.SECOND, 0);
            long t = c.getTimeInMillis() - now;
            if (t < -60_000) t += 86400_000L;
            if (best < 0 || t < best) best = Math.max(0, t);
        }
        return best > 0 && best < 12 * 3600_000L ? best : -1;
    }
}
