package sa.urcar.home;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/**
 * What the screen learns from the car's own trips, kept on the screen only: each trip's two ends («legs»), the places
 * the car keeps stopping at («places»), and from them the likely destination when a trip starts. Each of the five
 * extras has its switch in the settings («smart_…»).
 */
final class Smart {
    private Smart() {}

    /** Two points this close (km) are the same place: a car park, a street's two sides, the GPS's own error. */
    static final double NEAR = 0.3;
    /** A place stopped at this many times is a destination of the owner's. */
    static final int VISITS = 5;

    /** Round the home this far (km, straight) the shops are known by heart: a stop there makes no place, unless named by the owner. 0: no such ring. */
    static int ring(Context c) { return Prefs.of(c).getInt("places_ring", 3); }
    static boolean byHome(Context c, double la, double lo) {
        float hl = Prefs.of(c).getFloat("home_lat", 999), ho = Prefs.of(c).getFloat("home_lon", 999);
        return hl < 90 && Day.km(hl, ho, la, lo) <= ring(c);
    }

    static boolean on(Context c, String key, boolean def) { return Prefs.of(c).getBoolean("smart_" + key, def); }
    static void set(Context c, String key, boolean v) { Prefs.of(c).edit().putBoolean("smart_" + key, v).apply(); }

    private static JSONArray arr(Context c, String key) {
        try { return new JSONArray(Prefs.of(c).getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    /**
     * A trip starts here: so the trip before ended here. That trip's two ends are kept as a leg {start time, from, to}
     * (the last 400), and its end counts as a visit to a place.
     */
    static void tripStarts(Context c, double la, double lo, long now) {
        SharedPreferences p = Prefs.of(c);
        float fl = p.getFloat("leg_lat", 999), fo = p.getFloat("leg_lon", 999);
        long ft = p.getLong("leg_t", 0);
        if (fl < 90 && ft > 0 && Day.km(fl, fo, la, lo) > NEAR) {
            try {
                JSONArray legs = arr(c, "legs");
                legs.put(new JSONArray().put(ft).put(r5(fl)).put(r5(fo)).put(r5(la)).put(r5(lo)));
                while (legs.length() > 400) legs.remove(0);
                p.edit().putString("legs", legs.toString()).apply();
                visit(c, la, lo, now);
            } catch (Exception ignored) { }
        }
        p.edit().putFloat("leg_lat", (float) la).putFloat("leg_lon", (float) lo).putLong("leg_t", now).apply();
    }
    private static double r5(double v) { return Math.round(v * 1e5) / 1e5; }

    private static boolean at(Context c, String key, double la, double lo) {
        float hl = Prefs.of(c).getFloat(key + "_lat", 999), ho = Prefs.of(c).getFloat(key + "_lon", 999);
        return hl < 90 && Day.km(hl, ho, la, lo) <= NEAR;
    }

    /** One more stop at a place that is neither the home nor the work: counted on its place, or a new place. */
    private static void visit(Context c, double la, double lo, long now) throws Exception {
        if (at(c, "home", la, lo) || at(c, "work", la, lo)) return;
        JSONArray ps = arr(c, "places");
        int i = find(ps, la, lo);
        if (byHome(c, la, lo) && (i < 0 || !own(ps.getJSONObject(i)))) return;
        if (i >= 0) { JSONObject o = ps.getJSONObject(i); o.put("n", o.optInt("n") + 1).put("last", now); }
        else ps.put(new JSONObject().put("lat", r5(la)).put("lon", r5(lo)).put("n", 1).put("name", "").put("last", now));
        while (ps.length() > 60) {   // the least visited that is not the owner's own makes room
            int drop = -1, least = Integer.MAX_VALUE;
            for (int k = 0; k < ps.length(); k++) {
                JSONObject o = ps.getJSONObject(k);
                if (!own(o) && o.optInt("n") < least) { least = o.optInt("n"); drop = k; }
            }
            if (drop < 0) break;
            ps.remove(drop);
        }
        Prefs.put(c, "places", ps.toString());
    }
    /** Named or added by the owner: neither the count nor the ring round the home is asked. */
    private static boolean own(JSONObject o) { return !o.optString("name").isEmpty() || o.optBoolean("own"); }
    /** The place this point is of, the nearest of them, or -1. */
    private static int find(JSONArray ps, double la, double lo) {
        int best = -1; double least = NEAR;
        for (int i = 0; i < ps.length(); i++) {
            JSONObject o = ps.optJSONObject(i);
            double km = o == null ? 99 : Day.km(o.optDouble("lat"), o.optDouble("lon"), la, lo);
            if (km <= least) { least = km; best = i; }
        }
        if (best >= 0) return best;
        for (int i = 0; i < ps.length(); i++) {   // set by hand farther off: still known by where the car stops
            JSONObject o = ps.optJSONObject(i);
            if (o != null && o.has("stop_lat") && Day.km(o.optDouble("stop_lat"), o.optDouble("stop_lon"), la, lo) <= NEAR) return i;
        }
        return -1;
    }

    /** The owner's places: stopped at five times or more, or named already (the rule was three until version 166), and not removed, the most visited first; each {index, name, n, lat, lon, last visit}. */
    static java.util.List<Object[]> places(Context c) {
        java.util.List<Object[]> out = new java.util.ArrayList<>();
        JSONArray ps = arr(c, "places");
        for (int i = 0; i < ps.length(); i++) {
            JSONObject o = ps.optJSONObject(i);
            if (o == null || o.optBoolean("hidden") || (!own(o) && (o.optInt("n") < VISITS || byHome(c, o.optDouble("lat"), o.optDouble("lon"))))) continue;
            out.add(new Object[]{i, o.optString("name"), o.optInt("n"), o.optDouble("lat"), o.optDouble("lon"), o.optLong("last"), o.optBoolean("own")});
        }
        java.util.Collections.sort(out, (a, b) -> (Integer) b[2] - (Integer) a[2]);
        return out;
    }
    static String placeLabel(Object[] p) { return ((String) p[1]).isEmpty() ? (Boolean) p[6] ? "مكان محفوظ" : "مكان متكرر" : (String) p[1]; }

    /** The place the car stands at, when it is one of the owner's, has no name and was never asked about: its index, or -1. */
    static int toName(Context c, double la, double lo) {
        JSONArray ps = arr(c, "places");
        int i = find(ps, la, lo);
        if (i < 0) return -1;
        JSONObject o = ps.optJSONObject(i);
        return o.optInt("n") >= VISITS && !o.optBoolean("hidden") && !o.optBoolean("asked") && o.optString("name").isEmpty() && !byHome(c, o.optDouble("lat"), o.optDouble("lon")) ? i : -1;
    }
    /** name: a new name, or null to keep it; hidden / asked: set when true. */
    static void edit(Context c, int index, String name, boolean hidden, boolean asked) {
        try {
            JSONArray ps = arr(c, "places");
            JSONObject o = ps.getJSONObject(index);
            if (name != null) o.put("name", name.trim());
            if (hidden) o.put("hidden", true);
            if (asked) o.put("asked", true);
            Prefs.put(c, "places", ps.toString());
        } catch (Exception ignored) { }
    }

    /** The point the car is at, among the places at once, be it the first time: its index. One kept within 50 m of it already is that one. */
    static int add(Context c, double la, double lo, long now) {
        try {
            JSONArray ps = arr(c, "places");
            int at = -1; double least = .05;
            for (int i = 0; i < ps.length(); i++) { JSONObject o = ps.getJSONObject(i); double km = Day.km(o.optDouble("lat"), o.optDouble("lon"), la, lo); if (km <= least) { least = km; at = i; } }
            if (at < 0) { at = ps.length(); ps.put(new JSONObject().put("lat", Math.round(la * 1e6) / 1e6).put("lon", Math.round(lo * 1e6) / 1e6).put("n", 1).put("name", "").put("last", now)); }
            ps.getJSONObject(at).put("own", true).put("asked", true).put("hidden", false);
            Prefs.put(c, "places", ps.toString());
            return at;
        } catch (Exception e) { return -1; }
    }
    /** The owner's own name and point for it. Where the car stops for it is kept beside, so its visits go on being counted. */
    static void move(Context c, int index, String name, double la, double lo) {
        try {
            JSONArray ps = arr(c, "places");
            JSONObject o = ps.getJSONObject(index);
            o.put("name", name.trim()).put("asked", true);
            if (Day.km(o.optDouble("lat"), o.optDouble("lon"), la, lo) > .0005) {
                if (!o.has("stop_lat")) o.put("stop_lat", o.optDouble("lat")).put("stop_lon", o.optDouble("lon"));
                o.put("lat", Math.round(la * 1e6) / 1e6).put("lon", Math.round(lo * 1e6) / 1e6);
            }
            Prefs.put(c, "places", ps.toString());
        } catch (Exception ignored) { }
    }
    /** Where the way to this spot goes: the point the owner set for it, else the spot itself. */
    private static double[] exact(Context c, double la, double lo) {
        for (String k : new String[]{"home", "work"}) if (at(c, k, la, lo)) return new double[]{la, lo};
        JSONArray ps = arr(c, "places");
        int i = find(ps, la, lo);
        JSONObject o = i < 0 ? null : ps.optJSONObject(i);
        return o == null || !o.has("stop_lat") ? new double[]{la, lo} : new double[]{o.optDouble("lat"), o.optDouble("lon")};
    }

    private static boolean weekend(Calendar c) { int d = c.get(Calendar.DAY_OF_WEEK); return d == Calendar.FRIDAY || d == Calendar.SATURDAY; }

    /**
     * Where a trip starting here and now most likely goes: {label, lat, lon}, or null when nothing stands out.
     * From the legs that started at this place: each counts 1, one more on the same kind of day (work day or weekend),
     * two more within two hours of this hour. The place with the most must have two legs or more at this hour (an
     * evening habit says nothing of the morning) and half the weight. Otherwise: the home to the work on a work-day morning, the work to the home from noon.
     */
    static Object[] predict(Context c, double la, double lo, long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        boolean we = weekend(cal);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        JSONArray legs = arr(c, "legs");
        java.util.List<double[]> spots = new java.util.ArrayList<>();   // {lat, lon, weight, legs at this hour}
        double total = 0;
        for (int i = 0; i < legs.length(); i++) {
            JSONArray g = legs.optJSONArray(i);
            if (g == null || Day.km(g.optDouble(1), g.optDouble(2), la, lo) > NEAR) continue;
            cal.setTimeInMillis(g.optLong(0));
            int dh = Math.abs(cal.get(Calendar.HOUR_OF_DAY) - hour);
            boolean sameHour = Math.min(dh, 24 - dh) <= 2;
            double w = 1 + (weekend(cal) == we ? 1 : 0) + (sameHour ? 2 : 0);
            total += w;
            double tla = g.optDouble(3), tlo = g.optDouble(4);
            double[] hit = null;
            for (double[] s : spots) if (Day.km(s[0], s[1], tla, tlo) <= NEAR) { hit = s; break; }
            if (hit == null) spots.add(hit = new double[]{tla, tlo, 0, 0});
            hit[2] += w; if (sameHour) hit[3]++;
        }
        double[] best = null;
        for (double[] s : spots) if (best == null || s[2] > best[2]) best = s;
        if (best != null && best[3] >= 2 && best[2] >= total / 2 && !(byHome(c, best[0], best[1]) && nameOf(c, best[0], best[1]).equals(USUAL))) { double[] to = exact(c, best[0], best[1]); return new Object[]{nameOf(c, best[0], best[1]), to[0], to[1]}; }
        SharedPreferences p = Prefs.of(c);
        boolean home = p.getFloat("home_lat", 999) < 90, work = p.getFloat("work_lat", 999) < 90;
        if (home && work && at(c, "home", la, lo) && !we && hour >= 5 && hour <= 10)
            return new Object[]{"العمل", (double) p.getFloat("work_lat", 0), (double) p.getFloat("work_lon", 0)};
        if (home && work && at(c, "work", la, lo) && hour >= 12)
            return new Object[]{"البيت", (double) p.getFloat("home_lat", 0), (double) p.getFloat("home_lon", 0)};
        return null;
    }
    private static final String USUAL = "وجهتك المعتادة";
    private static String nameOf(Context c, double la, double lo) {
        if (at(c, "home", la, lo)) return "البيت";
        if (at(c, "work", la, lo)) return "العمل";
        JSONArray ps = arr(c, "places");
        int i = find(ps, la, lo);
        String n = i < 0 ? "" : ps.optJSONObject(i).optString("name");
        return n.isEmpty() ? USUAL : n;
    }

    /** Minutes from the adhan to the iqama, by the owner's mosque (the settings); Fajr 25, Maghrib 10, the rest 20 to begin with. */
    static int iqama(Context c, int prayer) {
        int def = prayer == PrayerMath.FAJR ? 25 : prayer == PrayerMath.MAGHRIB ? 10 : 20;
        return Prefs.of(c).getInt("iqama_" + prayer, def);
    }
}
