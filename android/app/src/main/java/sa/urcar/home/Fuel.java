package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * The fuel log and what follows from it. The use is measured from one full tank to the next, and only then: the litres
 * put in after the first, the last one's included, over the way between their two readings. Until two full tanks are
 * known there is no average, and none is guessed.
 */
final class Fuel {
    private Fuel() {}
    static final String[] GRADES = {"٩١", "٩٥", "٩٨", "ديزل"};

    static final class Fill {
        long id, at;
        double odo = -1, litres, amount, price, lat = 999, lon = 999;
        boolean typed, full = true, missed;   // typed: the reading is the owner's, not the GPS's; missed: a fill before this one was not written
        String grade = GRADES[0], station = "", note = "";
    }

    static List<Fill> all(SQLiteDatabase d) {
        List<Fill> out = new ArrayList<>();
        try (Cursor q = d.rawQuery("SELECT id, at, odo, typed, litres, amount, price, grade, station, lat, lon, full, missed, note FROM fuel ORDER BY at DESC, id DESC", null)) {
            while (q.moveToNext()) {
                Fill f = new Fill();
                f.id = q.getLong(0); f.at = q.getLong(1); f.odo = q.getDouble(2); f.typed = q.getInt(3) != 0; f.litres = q.getDouble(4); f.amount = q.getDouble(5); f.price = q.getDouble(6);
                f.grade = q.getString(7); f.station = q.getString(8); f.lat = q.getDouble(9); f.lon = q.getDouble(10); f.full = q.getInt(11) != 0; f.missed = q.getInt(12) != 0; f.note = q.getString(13);
                out.add(f);
            }
        }
        return out;
    }
    /** false: not written. */
    static void save(Context c, Fill f, java.util.function.Consumer<Boolean> done) {
        final ContentValues v = new ContentValues();
        if (f.id == 0) f.id = System.currentTimeMillis();
        v.put("id", f.id); v.put("at", f.at); v.put("odo", f.odo); v.put("typed", f.typed ? 1 : 0); v.put("litres", f.litres); v.put("amount", f.amount); v.put("price", f.price); v.put("grade", f.grade);
        v.put("station", f.station); v.put("lat", f.lat); v.put("lon", f.lon); v.put("full", f.full ? 1 : 0); v.put("missed", f.missed ? 1 : 0); v.put("note", f.note);
        Store.read(c, d -> d.insertWithOnConflict("fuel", null, v, SQLiteDatabase.CONFLICT_REPLACE) >= 0, r -> { load(c); done.accept(Boolean.TRUE.equals(r)); });
    }
    static void delete(Context c, long id, Runnable done) { Store.read(c, d -> d.delete("fuel", "id = ?", new String[]{"" + id}), r -> { load(c); done.run(); }); }

    // ---------------------------------------------------------------- what is known from it
    static final class Stats {
        double l100 = -1, perKm = -1, lastL100 = -1;   // litres and money; -1: not known
        int spans;                                       // from full to full
        double week, month, before, year, litres;        // money, and the month's litres
        double kmSpan;
        List<Object[]> prices = new ArrayList<>();       // {grade, price, since}, the newest first
    }
    static Stats stats(List<Fill> newestFirst, long now) {
        Stats s = new Stats();
        List<Fill> all = new ArrayList<>(newestFirst);
        all.sort((a, b) -> Long.compare(a.at, b.at));
        Fill from = null;
        double litres = 0, money = 0, sumL = 0, sumKm = 0, paid = 0, paidKm = 0;
        boolean good = false, priced = true;
        for (Fill f : all) {
            if (f.missed) { from = null; good = false; }
            litres += f.litres; money += f.amount;
            if (f.litres <= 0) good = false;
            if (f.amount <= 0) priced = false;
            if (!f.full) continue;
            if (from != null && good && f.odo >= 0) {
                double km = f.odo - from.odo;
                if (km >= 20 && km < 3000) {   // a reading typed wrong is not an average
                    sumL += litres; sumKm += km; s.spans++; s.lastL100 = litres / km * 100;
                    if (priced) { paid += money; paidKm += km; }
                }
            }
            from = f.odo >= 0 ? f : null; good = from != null; priced = true; litres = money = 0;
        }
        if (sumKm > 0) { s.l100 = sumL / sumKm * 100; s.kmSpan = sumKm; }
        if (paidKm > 0) s.perKm = paid / paidKm;
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(now);
        k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        k.set(Calendar.DAY_OF_MONTH, 1);
        long month = k.getTimeInMillis();
        k.add(Calendar.MONTH, -1);
        long before = k.getTimeInMillis();
        k.setTimeInMillis(month); k.set(Calendar.MONTH, 0);
        long year = k.getTimeInMillis();
        java.util.Map<String, Double> was = new java.util.HashMap<>();
        for (Fill f : all) {
            if (f.at > now) continue;
            if (now - f.at < 7 * 86400_000L) s.week += f.amount;
            if (f.at >= month) { s.month += f.amount; s.litres += f.litres; } else if (f.at >= before) s.before += f.amount;
            if (f.at >= year) s.year += f.amount;
            if (f.price > 0 && (was.get(f.grade) == null || Math.abs(was.get(f.grade) - f.price) > .004)) { was.put(f.grade, f.price); s.prices.add(0, new Object[]{f.grade, f.price, f.at}); }
        }
        return s;
    }
    /** What a way of so many km cost, about; -1: not known yet. */
    static double tripCost(Context c, double km) {
        float per = Prefs.of(c).getFloat("fuel_km", -1);
        return per > 0 ? per * km : -1;
    }

    // ---------------------------------------------------------------- «هل عبّأت الوقود؟»
    private static volatile List<Fill> fills = new ArrayList<>();
    /** At the service's start and after each change: the stations of the owner's own fills, and the cost of a km. */
    static void load(Context c) {
        final Context app = c.getApplicationContext();
        Store.read(app, Fuel::all, r -> {
            if (r == null) return;
            fills = r;
            Prefs.of(app).edit().putFloat("fuel_km", (float) stats(r, System.currentTimeMillis()).perKm).apply();
        });
    }
    /** Where a tank was filled before (120 m), and none written in the last two hours; null: no. */
    static Fill station(double la, double lo, long now) {
        Fill at = null;
        for (Fill f : fills) {
            if (now - f.at < 2 * 3600_000L && f.at <= now) return null;
            if (at == null && f.lat < 90 && Day.km(f.lat, f.lon, la, lo) <= .12) at = f;
        }
        return at;
    }
    /** The last price written for this grade; 0: none. */
    static double price(String grade) { for (Fill f : fills) if (f.price > 0 && f.grade.equals(grade)) return f.price; return 0; }
    static Fill last() { return fills.isEmpty() ? null : fills.get(0); }
}
