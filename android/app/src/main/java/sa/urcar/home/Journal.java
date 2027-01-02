package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * «دفتر الطريق»: the running trip as it is written down, and the reading of those before it. The service says what
 * happens (PanelService.trip); this keeps the trip's row, its events and the cities it touched. One writing every half
 * minute of a trip, and only while there is one. A guest's trip has its length and hours alone, if it is kept at all.
 */
final class Journal {
    /** A stop shorter than this is a traffic light. */
    static final long STOP_MS = 2 * 60_000L, TOLD_MS = 5 * 60_000L;
    static final int MOST = 3000;
    /** In a city this long at one stop, or left there: a visit; else it was passed through. */
    static final long VISIT_MS = 10 * 60_000L;
    /** Back in a city within this: the same time in it (as with the welcome). */
    static final long AGAIN_MS = 3 * 3600_000L;

    private final Context c;
    Journal(Context c) { this.c = c; }

    // ---------------------------------------------------------------- the running trip
    private long start, last;            // its start (0: none), and its last move
    private boolean plain, loading;      // a guest's; the row being read back after a restart
    private long moving, listen, pendMove, pendListen, tickAt, stillAt, pendAt, pendTill;
    private int stops;
    private float far = -1, high = -9999, low1 = -9999, low2 = -9999;
    private double la0, lo0, la, lo, km;
    private float acc;
    private String city = "";
    private long cityAt, lastId;
    private String playing = "", what = "", firstWhat = "";
    private long playId, playAt;

    private long id() { long t = System.currentTimeMillis(); return lastId = Math.max(t, lastId + 1); }
    private void clear() {
        moving = listen = pendMove = pendListen = stillAt = pendAt = pendTill = playId = cityAt = 0;
        stops = 0; far = -1; high = low1 = low2 = -9999; km = 0; city = playing = what = firstWhat = "";
        loading = false;
    }
    void begin(long now, double lat, double lon, boolean guest) {
        clear();
        start = last = now; plain = guest;
        la0 = la = lat; lo0 = lo = lon;
        Store.write(c, Journal::close);
        save(now, 0);
    }
    /** A trip that ended by a long stop or a sleep: its last city was one the car was left in; one of nothing is dropped. */
    private static void close(SQLiteDatabase d) {
        d.execSQL("UPDATE stay SET visit = 1 WHERE id IN (SELECT s.id FROM stay s JOIN trip t ON t.open = 1 WHERE s.till >= t.till - 90000 AND s.till <= t.till + 90000)");
        d.execSQL("DELETE FROM event WHERE trip IN (SELECT start FROM trip WHERE open = 1 AND km < 0.3)");
        d.execSQL("DELETE FROM trip WHERE open = 1 AND km < 0.3");
        d.execSQL("UPDATE trip SET open = 0 WHERE open = 1");
        d.execSQL("DELETE FROM event WHERE trip IN (SELECT start FROM trip ORDER BY start DESC LIMIT -1 OFFSET " + MOST + ")");
        d.execSQL("DELETE FROM trip WHERE start IN (SELECT start FROM trip ORDER BY start DESC LIMIT -1 OFFSET " + MOST + ")");
    }
    /** The screen came back within a short stop: the same trip goes on from its row. */
    void resume(long tripStart, long lastMove, long now, double lat, double lon, boolean guest) {
        clear();
        start = tripStart; last = now; plain = guest;
        la0 = la = lat; lo0 = lo = lon;
        loading = true;
        if (!guest && now - lastMove >= TOLD_MS) { stops = 1; event("stop", "", lastMove, now); } else if (now - lastMove >= STOP_MS) stops = 1;
        final long s = start;
        Store.read(c, d -> {
            try (Cursor q = d.rawQuery("SELECT moving, listen, stops, far, high, la0, lo0 FROM trip WHERE start = ?", new String[]{"" + s})) {
                return q.moveToFirst() ? new double[]{q.getLong(0), q.getLong(1), q.getInt(2), q.getDouble(3), q.getDouble(4), q.getDouble(5), q.getDouble(6)} : null;
            }
        }, r -> {
            if (start != s) return;
            loading = false;
            if (r == null) return;
            moving += (long) r[0]; listen += (long) r[1]; stops += (int) r[2]; far = Math.max(far, (float) r[3]); high = Math.max(high, (float) r[4]);
            if (r[5] < 90) { la0 = r[5]; lo0 = r[6]; }
        });
    }
    /** What the trip was is forgotten (the guest's, unless it is to be kept). */
    void drop() { if (start != 0 && plain) { final long s = start; Store.write(c, d -> { d.delete("trip", "start = ?", new String[]{"" + s}); }); } start = 0; clear(); }
    void end(long lastMove, double tripKm) {
        if (start == 0) return;
        settle(lastMove);
        save(lastMove, tripKm);
        Store.write(c, Journal::close);
        start = 0;
        clear();
    }
    boolean on(long now) { return start != 0 && now - last < PanelService.STOP_MS; }

    /** Each fix: where, how far from home, how high (when the GPS says it well, and three fixes say the same). */
    void fix(android.location.Location l, double tripKm) {
        if (start == 0) return;
        la = l.getLatitude(); lo = l.getLongitude(); km = tripKm;
        float[] home = Prefs.spot(c, "home");
        if (home != null) far = Math.max(far, (float) Day.km(home[0], home[1], la, lo));
        if (l.hasAltitude() && l.hasVerticalAccuracy() && l.getVerticalAccuracyMeters() <= 15 && l.hasAccuracy() && l.getAccuracy() <= 15) {
            float a = (float) l.getAltitude();
            if (low2 > -9999) high = Math.max(high, Math.min(a, Math.min(low1, low2)));
            low2 = low1; low1 = a;
        }
    }
    /** At 10 km/h or more: what was waiting to know whether the trip goes on belongs to it. */
    void moved(long now) {
        if (start == 0) return;
        last = now;
        moving += pendMove; listen += pendListen; pendMove = pendListen = 0;
        if (pendAt > 0) {
            stops++;
            if (pendTill - pendAt >= TOLD_MS) event("stop", "", pendAt, pendTill);
            if (pendTill - pendAt >= VISIT_MS && cityAt > 0) { final long id = cityAt; Store.write(c, d -> d.execSQL("UPDATE stay SET visit = 1 WHERE id = " + id)); }
            pendAt = 0;
        }
    }
    /** Each second. kind: «khatma», «library», «radio», or "" for silence. */
    void tick(long now, Motion m, String kind, String name) {
        long d = Math.max(0, Math.min(3000, now - tickAt));
        tickAt = now;
        if (start == 0) return;
        if (m.lost(now) || (m.fresh(now) && m.kmh >= 4)) pendMove += d;
        if (m.stoodAt > 0) { if (stillAt == 0) stillAt = m.stoodAt; }
        else if (stillAt > 0) {
            if (now - stillAt >= STOP_MS) { if (pendAt == 0) pendAt = stillAt; pendTill = now; }   // a car shuffled in its park: one stop
            stillAt = 0;
        }
        if (!kind.isEmpty()) pendListen += d;
        if (plain) return;
        if (!kind.equals(playing)) {
            if (!playing.isEmpty()) play(now);
            playing = kind; playId = 0;
            if (!kind.isEmpty()) { playId = id(); playAt = now; firstWhat = what = name; }
        } else if (!kind.isEmpty() && !name.equals(what)) { what = name; play(now); }
    }
    private void play(long now) {
        if (now - playAt < 60_000 || playAt > last || now - last > 10 * 60_000L) return;   // a touch; or begun, or gone on, in a car that stands: not yet of the trip
        put(playId, playing, firstWhat.equals(what) || !playing.equals("khatma") ? what : firstWhat + " إلى " + what, playAt, now);
    }
    void event(String kind, String what, long at, long till) { if (start != 0 && !plain) put(id(), kind, what, at, till); }
    private void put(long id, String kind, String what, long at, long till) {
        final ContentValues v = new ContentValues();
        v.put("id", id); v.put("trip", start); v.put("at", at); v.put("till", till); v.put("km", km); v.put("kind", kind); v.put("what", what);
        Store.write(c, d -> d.insertWithOnConflict("event", null, v, SQLiteDatabase.CONFLICT_REPLACE));
    }

    /** The city the car is in ("" between them), as the welcome finds it: twice in a row, half a minute apart. */
    void city(String name, long now) {
        if (start == 0 || plain) return;
        final long at = now, trip = start;
        if (name.equals(city)) { if (cityAt > 0) { final long id = cityAt; Store.write(c, d -> d.execSQL("UPDATE stay SET till = " + at + " WHERE id = " + id)); } return; }
        final boolean first = city.isEmpty() && km < 3;   // where the trip began is not «entered»
        city = name; cityAt = 0;
        if (name.isEmpty()) return;
        final long id = id(), ev = id(), s = start;
        final double k = km;
        Store.read(c, d -> {
            long was = enter(d, name, at, at, false, id);
            if (!first && was == 0) {
                ContentValues v = new ContentValues();
                v.put("id", ev); v.put("trip", trip); v.put("at", at); v.put("till", at); v.put("km", k); v.put("kind", "city"); v.put("what", name);
                d.insertWithOnConflict("event", null, v, SQLiteDatabase.CONFLICT_REPLACE);
            }
            return was == 0 ? id : was;
        }, r -> { if (r != null && start == s && name.equals(city)) cityAt = r; });
    }
    /** A new time in a city, or the last one going on: its id then, and 0 for a new one. */
    private static long enter(SQLiteDatabase d, String city, long at, long till, boolean visit, long id) {
        try (Cursor q = d.rawQuery("SELECT id, city, till FROM stay ORDER BY till DESC, id DESC LIMIT 40", null)) {
            for (boolean newest = true; q.moveToNext(); newest = false) {
                if (!q.getString(1).equals(city)) continue;
                if (!newest && at - q.getLong(2) > AGAIN_MS) break;
                d.execSQL("UPDATE stay SET till = MAX(till, " + till + ")" + (visit ? ", visit = 1" : "") + " WHERE id = " + q.getLong(0));
                return q.getLong(0);
            }
        }
        d.execSQL("INSERT INTO stay (id, city, at, till, visit) VALUES (?, ?, ?, ?, ?)", new Object[]{id, city, at, till, visit ? 1 : 0});
        return 0;
    }

    /** What was waiting, when the trip is over: the way in, not the hours it stood after. */
    private void settle(long end) {
        long over = Math.max(0, end - start - moving);
        moving += Math.min(pendMove, over);
        if (!playing.isEmpty() && !plain) play(Math.max(end, playAt));
    }
    /** Every half minute, with the trip's own keeping. */
    void save(long lastMove, double tripKm) {
        if (start == 0 || loading) return;
        km = tripKm;
        final ContentValues v = new ContentValues();
        v.put("start", start); v.put("till", Math.max(start, lastMove)); v.put("km", Math.round(tripKm * 100) / 100.0);
        v.put("moving", moving); v.put("listen", listen); v.put("stops", stops); v.put("far", far); v.put("high", high);
        v.put("la0", la0); v.put("lo0", lo0); v.put("la1", la); v.put("lo1", lo); v.put("guest", plain ? 1 : 0); v.put("open", 1);
        if (plain) for (String k : new String[]{"la0", "lo0", "la1", "lo1"}) v.put(k, 999);
        Store.write(c, d -> d.insertWithOnConflict("trip", null, v, SQLiteDatabase.CONFLICT_REPLACE));
        if (!playing.isEmpty() && !plain) play(tickAt);
    }

    // ---------------------------------------------------------------- what was kept before this book
    /**
     * The trips kept in the settings until version 165 (start, end, km), and the ends of the ways («legs»): moved into
     * the book in one step, the old list emptied only once they are in. A screen that goes back to an older version and
     * comes again brings what it kept meanwhile.
     */
    static void bring(Context c) {
        final Context app = c.getApplicationContext();
        final SharedPreferences p = Prefs.of(app);
        final String trips = p.getString("trips", "[]"), legs = p.getString("legs", "[]");
        final long from = p.getLong("legs_in", 0), live = p.getLong("trip_start", 0), liveEnd = p.getLong("last_move", 0);
        final float liveKm = p.getFloat("trip_km", 0);
        if (from > 0 && trips.equals("[]")) { p.edit().putLong("legs_in", System.currentTimeMillis()).apply(); return; }   // this version's own: written as they happened
        final float hla = p.getFloat("home_lat", 999), hlo = p.getFloat("home_lon", 999);
        Store.read(app, d -> {
            JSONArray t, g;
            try { t = new JSONArray(trips); } catch (Exception e) { t = new JSONArray(); }
            try { g = new JSONArray(legs); } catch (Exception e) { g = new JSONArray(); }
            long newest = from;
            Cities cities = null;
            d.beginTransaction();
            try {
                for (int i = 0; i < t.length(); i++) {
                    JSONArray r = t.optJSONArray(i);
                    if (r != null && r.optLong(0) > 0) d.execSQL("INSERT OR IGNORE INTO trip (start, till, km) VALUES (?, ?, ?)", new Object[]{r.optLong(0), Math.max(r.optLong(0), r.optLong(1)), r.optDouble(2)});
                }
                if (live > 0 && liveKm >= .3 && liveEnd > live) d.execSQL("INSERT OR IGNORE INTO trip (start, till, km, open) VALUES (?, ?, ?, 1)", new Object[]{live, liveEnd, liveKm});
                for (int i = 0; i < g.length(); i++) {
                    JSONArray r = g.optJSONArray(i);
                    long at = r == null ? 0 : r.optLong(0);
                    if (at <= from) continue;
                    newest = Math.max(newest, at);
                    double a = r.optDouble(1), b = r.optDouble(2), x = r.optDouble(3), y = r.optDouble(4);
                    double far = hla > 90 ? -1 : Math.max(Day.km(hla, hlo, a, b), Day.km(hla, hlo, x, y));
                    d.execSQL("UPDATE trip SET la0 = ?, lo0 = ?, la1 = ?, lo1 = ?, far = MAX(far, ?) WHERE start = ? AND la0 > 90", new Object[]{a, b, x, y, far, at});
                    if (cities == null) cities = new Cities(app);
                    String in = cities.at(a, b), to = cities.at(x, y);
                    long end = at + 60_000;   // its end is known only when the book had the trip
                    try (Cursor q = d.rawQuery("SELECT till FROM trip WHERE start = ?", new String[]{"" + at})) { if (q.moveToFirst()) end = q.getLong(0); }
                    if (!in.isEmpty()) enter(d, in, at, at, true, at);
                    if (!to.isEmpty()) enter(d, to, end, end, true, at + 1);
                }
                d.setTransactionSuccessful();
            } finally { d.endTransaction(); }
            return newest;
        }, r -> {
            if (r == null) return;   // not written: the old list stays, and is tried again at the next start
            SharedPreferences.Editor e = p.edit().putLong("legs_in", Math.max(r, System.currentTimeMillis()));
            if (p.getString("trips", "[]").equals(trips)) e.remove("trips");
            e.apply();
        });
    }

    // ---------------------------------------------------------------- reading it
    static final class Trip {
        long start, end, moving, listen;
        double km, la0 = 999, lo0 = 999, la1 = 999, lo1 = 999;
        int stops;
        float far, high;
        boolean open, guest;
        String from = "", to = "";
        long time() { return Math.max(0, end - start); }
        /** Known only for trips written by this book. */
        boolean told() { return moving > 0; }
    }
    static final class Event { long id, at, till; double km; String kind, what; }

    private static final String COLS = "start, till, km, moving, listen, stops, far, high, la0, lo0, la1, lo1, open, guest";
    private static Trip trip(Cursor q) {
        Trip t = new Trip();
        t.start = q.getLong(0); t.end = q.getLong(1); t.km = q.getDouble(2); t.moving = q.getLong(3); t.listen = q.getLong(4); t.stops = q.getInt(5);
        t.far = q.getFloat(6); t.high = q.getFloat(7); t.la0 = q.getDouble(8); t.lo0 = q.getDouble(9); t.la1 = q.getDouble(10); t.lo1 = q.getDouble(11);
        t.open = q.getInt(12) != 0; t.guest = q.getInt(13) != 0;
        return t;
    }
    /** The place's name as its owner calls it now, else its city. */
    static String place(Context c, Cities cities, double la, double lo) {
        if (la > 90) return "";
        for (String[] k : new String[][]{{"home", "البيت"}, {"work", "العمل"}}) { float[] at = Prefs.spot(c, k[0]); if (at != null && Day.km(at[0], at[1], la, lo) <= Smart.NEAR) return k[1]; }
        for (Object[] p : Smart.places(c)) if (!((String) p[1]).isEmpty() && Day.km((Double) p[3], (Double) p[4], la, lo) <= Smart.NEAR) return (String) p[1];
        return cities.at(la, lo);
    }
    /** The newest first, before a time. */
    static void trips(Context c, long before, int most, java.util.function.Consumer<List<Trip>> answer) {
        final Context app = c.getApplicationContext();
        Store.read(app, d -> {
            List<Trip> out = new ArrayList<>();
            Cities cities = new Cities(app);
            try (Cursor q = d.rawQuery("SELECT " + COLS + " FROM trip WHERE start < ? AND km >= 0.3 ORDER BY start DESC LIMIT " + most, new String[]{"" + before})) {
                while (q.moveToNext()) { Trip t = trip(q); t.from = place(app, cities, t.la0, t.lo0); t.to = place(app, cities, t.la1, t.lo1); out.add(t); }
            }
            return out;
        }, r -> answer.accept(r == null ? new ArrayList<>() : r));
    }
    static void events(Context c, long trip, java.util.function.Consumer<List<Event>> answer) {
        Store.read(c, d -> {
            List<Event> out = new ArrayList<>();
            try (Cursor q = d.rawQuery("SELECT id, at, till, km, kind, what FROM event WHERE trip = ? ORDER BY at, id", new String[]{"" + trip})) {
                while (q.moveToNext()) {
                    Event e = new Event();
                    e.id = q.getLong(0); e.at = q.getLong(1); e.till = q.getLong(2); e.km = q.getDouble(3); e.kind = q.getString(4); e.what = q.getString(5);
                    out.add(e);
                }
            }
            return joined(out);
        }, r -> answer.accept(r == null ? new ArrayList<>() : r));
    }
    /** A sound stopped by a call and gone on is one; the same city twice, the prayer twice: once. */
    static List<Event> joined(List<Event> all) {
        List<Event> out = new ArrayList<>();
        for (Event e : all) {
            Event was = null;
            for (int i = out.size() - 1; i >= 0; i--) if (out.get(i).kind.equals(e.kind)) { was = out.get(i); break; }
            boolean sound = e.kind.equals("khatma") || e.kind.equals("library") || e.kind.equals("radio");
            if (was != null && sound && e.at - was.till < 15 * 60_000L) {
                String a = was.what.split(" إلى ")[0], b = e.what.contains(" إلى ") ? e.what.substring(e.what.indexOf(" إلى ") + 5) : e.what;
                was.what = e.kind.equals("khatma") && !a.equals(b) ? a + " إلى " + b : b;
                was.till = e.till;
                continue;
            }
            if (was != null && (e.kind.equals("city") || e.kind.equals("prayer")) && was.what.equals(e.what)) continue;
            out.add(e);
        }
        return out;
    }
    /** What a stop was, by its owner's word alone. */
    static void stopWas(Context c, long id, String what, Runnable done) {
        Store.read(c, d -> { d.execSQL("UPDATE event SET what = ? WHERE id = ?", new Object[]{what, id}); return true; }, r -> done.run());
    }
    /** The trip and all that was written of it. */
    static void delete(Context c, long start, Runnable done) {
        Store.read(c, d -> { d.delete("event", "trip = ?", new String[]{"" + start}); return d.delete("trip", "start = ?", new String[]{"" + start}); }, r -> done.run());
    }
    static void clearTrips(Context c, Runnable done) { Store.read(c, d -> { d.delete("event", null, null); return d.delete("trip", "open = 0", null); }, r -> done.run()); }
    /** The details older than this many days go, the trips' length and hours stay; 0: keep them. */
    static void trim(Context c) {
        final int days = Prefs.of(c).getInt("trips_keep", 365);
        if (days > 0) Store.write(c, d -> d.delete("event", "at < ?", new String[]{"" + (System.currentTimeMillis() - days * 86400_000L)}));
    }
    /** {trips, km, ms} of the month so many before this one. */
    static double[] month(SQLiteDatabase d, int back) {
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.set(java.util.Calendar.DAY_OF_MONTH, 1); k.set(java.util.Calendar.HOUR_OF_DAY, 0); k.set(java.util.Calendar.MINUTE, 0); k.set(java.util.Calendar.SECOND, 0); k.set(java.util.Calendar.MILLISECOND, 0);
        k.add(java.util.Calendar.MONTH, -back);
        long a = k.getTimeInMillis();
        k.add(java.util.Calendar.MONTH, 1);
        try (Cursor q = d.rawQuery("SELECT COUNT(*), TOTAL(km), TOTAL(till - start) FROM trip WHERE km >= 0.3 AND start >= ? AND start < ?", new String[]{"" + a, "" + k.getTimeInMillis()})) {
            q.moveToFirst();
            return new double[]{q.getDouble(0), q.getDouble(1), q.getDouble(2)};
        }
    }
}
