package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** What the car needs and when, as its owner wrote it: no schedule of ours, for no two cars have the same one. */
final class Care {
    private Care() {}
    /** key, name, whether it goes by the way driven too (a paper does not). */
    static final String[][] KINDS = {{"oil", "زيت المحرك", "1"}, {"oilf", "فلتر الزيت", "1"}, {"airf", "فلتر الهواء", "1"}, {"cabin", "فلتر المكيف", "1"}, {"tyres", "الإطارات", "1"}, {"battery", "البطارية", ""},
            {"brakes", "الفرامل", "1"}, {"cool", "سائل التبريد", "1"}, {"inspect", "الفحص الدوري", ""}, {"insure", "التأمين", ""}, {"reg", "الاستمارة", ""}, {"other", "بند آخر", "1"}};
    static String name(String kind) { for (String[] k : KINDS) if (k[0].equals(kind)) return k[1]; return ""; }
    static boolean byWay(String kind) { for (String[] k : KINDS) if (k[0].equals(kind)) return !k[2].isEmpty(); return true; }

    static final int NONE = 0, FINE = 1, SOON = 2, OVER = 3;
    static final class Item {
        long id, nextAt, lastAt;            // 0: not said
        String kind = "oil", name = "";
        double nextKm = -1, lastKm = -1, everyKm = -1, soonKm = 500;
        int months, soonDays = 14;
        String title() { return name.isEmpty() ? Care.name(kind) : name; }
        int state(long now, double odo) {
            if (nextAt == 0 && nextKm < 0) return NONE;
            if ((nextAt > 0 && days(now) < 0) || (nextKm >= 0 && odo >= 0 && odo >= nextKm)) return OVER;
            if ((nextAt > 0 && days(now) <= soonDays) || (nextKm >= 0 && odo >= 0 && nextKm - odo <= soonKm)) return SOON;
            return FINE;
        }
        /** Whole days, from today to its day. */
        long days(long now) { return Math.round((day(nextAt) - day(now)) / 86400_000.0); }
        /** «بقي ٣٠٠ كم», «بعد ٥ أيام», «تأخر ٢٠٠ كم»: the nearer of the two first. */
        String when(Context c, long now, double odo) {
            List<String> out = new ArrayList<>();
            if (nextKm >= 0) out.add(odo < 0 ? "عند " + Odo.text(c, nextKm) : odo >= nextKm ? "تجاوز موعده بـ" + Odo.text(c, odo - nextKm) : "بقي نحو " + Odo.text(c, nextKm - odo));
            if (nextAt > 0) {
                long d = days(now);
                String s = d == 0 ? "موعده اليوم" : d == 1 ? "موعده غدًا" : d < 0 ? "فات موعده منذ " + Ui.qty((int) -d, "يوم", "يومين", "أيام") : d <= 60 ? "بعد " + Ui.qty((int) d, "يومًا", "يومين", "أيام") : "في " + Day.date(nextAt);
                if (d < 0 || (nextKm >= 0 && odo >= 0 && nextKm - odo > soonKm)) out.add(0, s); else out.add(s);
            }
            return out.isEmpty() ? "بلا موعد" : String.join("، أو ", out);
        }
    }
    static long day(long at) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(at); k.set(Calendar.HOUR_OF_DAY, 12); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0); return k.getTimeInMillis(); }
    static long after(long at, int months) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(at); k.add(Calendar.MONTH, months); return k.getTimeInMillis(); }

    /** Once it was done. */
    static final class Did { long id, item, at; double odo = -1, cost; String note = "", file = ""; }

    static List<Item> items(SQLiteDatabase d) {
        List<Item> out = new ArrayList<>();
        try (Cursor q = d.rawQuery("SELECT c.id, kind, name, next_at, next_km, months, every_km, soon_days, soon_km, (SELECT at FROM carelog l WHERE l.item = c.id ORDER BY at DESC LIMIT 1), (SELECT odo FROM carelog l WHERE l.item = c.id ORDER BY at DESC LIMIT 1) FROM care c ORDER BY c.id", null)) {
            while (q.moveToNext()) {
                Item i = new Item();
                i.id = q.getLong(0); i.kind = q.getString(1); i.name = q.getString(2); i.nextAt = q.getLong(3); i.nextKm = q.getDouble(4); i.months = q.getInt(5); i.everyKm = q.getDouble(6);
                i.soonDays = q.getInt(7); i.soonKm = q.getDouble(8); i.lastAt = q.getLong(9); i.lastKm = q.isNull(10) ? -1 : q.getDouble(10);
                out.add(i);
            }
        }
        return out;
    }
    /** item 0: of all of them. */
    static List<Did> done(SQLiteDatabase d, long item) {
        List<Did> out = new ArrayList<>();
        try (Cursor q = d.rawQuery("SELECT id, item, at, odo, cost, note, file FROM carelog" + (item == 0 ? "" : " WHERE item = " + item) + " ORDER BY at DESC, id DESC LIMIT 400", null)) {
            while (q.moveToNext()) {
                Did x = new Did();
                x.id = q.getLong(0); x.item = q.getLong(1); x.at = q.getLong(2); x.odo = q.getDouble(3); x.cost = q.getDouble(4); x.note = q.getString(5); x.file = q.getString(6);
                out.add(x);
            }
        }
        return out;
    }
    /** The item, and with it what was done (null: only the item), in one step. */
    static void save(Context c, Item i, Did x, java.util.function.Consumer<Boolean> done) {
        final ContentValues v = new ContentValues(), w = new ContentValues();
        if (i.id == 0) i.id = System.currentTimeMillis();
        v.put("id", i.id); v.put("kind", i.kind); v.put("name", i.name); v.put("next_at", i.nextAt); v.put("next_km", i.nextKm); v.put("months", i.months); v.put("every_km", i.everyKm); v.put("soon_days", i.soonDays); v.put("soon_km", i.soonKm);
        if (x != null) {
            if (x.id == 0) x.id = System.currentTimeMillis();
            x.item = i.id;
            w.put("id", x.id); w.put("item", x.item); w.put("at", x.at); w.put("odo", x.odo); w.put("cost", x.cost); w.put("note", x.note); w.put("file", x.file);
        }
        Store.read(c, d -> {
            d.beginTransaction();
            try {
                d.insertWithOnConflict("care", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                if (x != null) d.insertWithOnConflict("carelog", null, w, SQLiteDatabase.CONFLICT_REPLACE);
                d.setTransactionSuccessful();
            } finally { d.endTransaction(); }
            return true;
        }, r -> { load(c); done.accept(Boolean.TRUE.equals(r)); });
    }
    static void delete(Context c, Item i, Runnable done) {
        final File dir = invoices(c);
        Store.read(c, d -> {
            for (Did x : done(d, i.id)) if (!x.file.isEmpty()) new File(dir, x.file).delete();
            d.delete("carelog", "item = ?", new String[]{"" + i.id});
            return d.delete("care", "id = ?", new String[]{"" + i.id});
        }, r -> { load(c); done.run(); });
    }
    static void undo(Context c, Did x, Runnable done) {
        final File dir = invoices(c);
        Store.read(c, d -> { if (!x.file.isEmpty()) new File(dir, x.file).delete(); return d.delete("carelog", "id = ?", new String[]{"" + x.id}); }, r -> { load(c); done.run(); });
    }
    static File invoices(Context c) { return new File(c.getFilesDir(), "invoices"); }

    // ---------------------------------------------------------------- the word in the gold line
    private static volatile List<Item> items = new ArrayList<>();
    static void load(Context c) { Store.read(c.getApplicationContext(), Care::items, r -> { if (r != null) items = r; }); }
    static int waiting(Context c, long now) { int n = 0; double odo = Odo.now(c); for (Item i : items) if (i.state(now, odo) >= SOON) n++; return n; }
    /** The one that waits most and was not said today; null: none. */
    static Item toSay(Context c, long now) {
        Item best = null;
        double odo = Odo.now(c);
        for (Item i : items) {
            int s = i.state(now, odo);
            if (s >= SOON && (best == null || s > best.state(now, odo)) && Prefs.of(c).getLong("care_said_" + i.id, 0) != day(now)) best = i;
        }
        return best;
    }
    static void said(Context c, Item i, long now) { Prefs.of(c).edit().putLong("care_said_" + i.id, day(now)).apply(); }
}
