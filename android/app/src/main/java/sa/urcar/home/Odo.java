package sa.urcar.home;

import android.content.Context;

/**
 * The car's odometer, by its owner's word: the last reading typed in, and what the GPS has measured since. An estimate
 * always; a new reading takes the place of the old one and of all that was measured after it, so nothing counts twice.
 * Whoever drives, the car has driven: a guest's way counts here, and only its length.
 */
final class Odo {
    private Odo() {}
    static final float MILE = 1.609344f;
    private static double fresh;   // measured, not yet written; the views' thread only

    static void add(double km) { if (km > 0 && km < 50) fresh += km; }
    /** With the trip, every half minute. */
    static void keep(Context c) {
        if (fresh < .001) return;
        if (known(c)) Prefs.of(c).edit().putFloat("odo_run", (float) (Prefs.of(c).getFloat("odo_run", 0) + fresh)).apply();
        fresh = 0;
    }
    static boolean known(Context c) { return Prefs.of(c).contains("odo_km"); }
    /** In km; -1: never told. */
    static double now(Context c) { return known(c) ? Prefs.of(c).getInt("odo_km", 0) + Prefs.of(c).getFloat("odo_run", 0) + fresh : -1; }
    /** What the GPS has measured since the reading. */
    static double since(Context c) { return known(c) ? Prefs.of(c).getFloat("odo_run", 0) + fresh : 0; }
    static long at(Context c) { return Prefs.of(c).getLong("odo_at", 0); }
    static void read(Context c, double km) {
        fresh = 0;
        Prefs.of(c).edit().putInt("odo_km", (int) Math.round(km)).putFloat("odo_run", 0).putLong("odo_at", System.currentTimeMillis()).apply();
    }

    // ---- the owner's units and money
    static boolean miles(Context c) { return Prefs.of(c).getString("car_unit", "km").equals("mi"); }
    static double shown(Context c, double km) { return miles(c) ? km / MILE : km; }
    static double toKm(Context c, double typed) { return miles(c) ? typed * MILE : typed; }
    static String unit(Context c) { return miles(c) ? "ميل" : "كم"; }
    static String text(Context c, double km) { return n(shown(c, km), 0) + " " + unit(c); }
    static final String[] MONEY = {"ر.س", "د.إ", "د.ك", "د.ب", "ر.ق", "ر.ع"};
    static String money(Context c) { return Prefs.of(c).getString("car_money", MONEY[0]); }
    static String cost(Context c, double v) { return n(v, v < 100 && v != Math.rint(v) ? 2 : 0) + " " + money(c); }
    /** «٤٥٬٢٠٠» or «١٢٫٤» */
    static String n(double v, int digits) { return Ui.ar(String.format(java.util.Locale.US, "%,." + digits + "f", v).replace(',', '٬')); }
}
