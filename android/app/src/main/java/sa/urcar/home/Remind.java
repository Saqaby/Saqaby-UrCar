package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * The owner's reminders: at the car's next start, the next trip, reaching or leaving a place, after a while, at an hour.
 * They lie in the database and, while the service runs, in a list read once: a second's look at them opens no file. One
 * that has come due stays due, through restarts, until «تم» or «ذكّرني لاحقًا»; so it is never said twice by itself.
 */
final class Remind {
    static final int START = 0, TRIP = 1, ARRIVE = 2, LEAVE = 3, AT = 4;
    static final int ONCE = 0, AGAIN = 1, WEEKLY = 2;   // AGAIN: each time, or for an hour: each day
    /** Within this of a place (km) the car is at it; beyond FAR it has left it. Between the two nothing changes: the GPS wanders. */
    static final double NEAR = 0.25, FAR = 0.5;

    static final class One {
        long id, at, later;          // later: put off until then, whatever its kind
        String text = "", place = "";
        int kind, every;
        double lat = 999, lon = 999;
        boolean armed;               // ARRIVE: it has been away from the place; LEAVE: it has been at it
        long due;                    // since when it waits for the owner; 0: not yet
        int shown;                   // 0; 1: said in a line while moving; 2: its card was shown. Kept, so a restart says nothing again
    }

    private final Context c;
    List<One> all = new ArrayList<>();
    boolean read;
    /** Read once from the disk; until then nothing is judged. An event that came before that waits. */
    private final List<Runnable> waiting = new ArrayList<>();
    Remind(Context c) { this.c = c; load(); }

    private void load() {
        Store.read(c, d -> {
            List<One> out = new ArrayList<>();
            try (Cursor q = d.rawQuery("SELECT id, text, kind, every, at, later, lat, lon, place, armed, due, shown FROM remind ORDER BY id", null)) {
                while (q.moveToNext()) {
                    One o = new One();
                    o.id = q.getLong(0); o.text = q.getString(1); o.kind = q.getInt(2); o.every = q.getInt(3); o.at = q.getLong(4); o.later = q.getLong(5);
                    o.lat = q.getDouble(6); o.lon = q.getDouble(7); o.place = q.getString(8); o.armed = q.getInt(9) == 1; o.due = q.getLong(10); o.shown = q.getInt(11);
                    out.add(o);
                }
            }
            return out;
        }, r -> {
            if (r != null) all = r;
            read = true;
            for (Runnable w : waiting) w.run();
            waiting.clear();
        });
    }
    private void keep(One o) {
        final ContentValues v = new ContentValues();
        v.put("id", o.id); v.put("text", o.text); v.put("kind", o.kind); v.put("every", o.every); v.put("at", o.at); v.put("later", o.later);
        v.put("lat", o.lat); v.put("lon", o.lon); v.put("place", o.place); v.put("armed", o.armed ? 1 : 0); v.put("due", o.due); v.put("shown", o.shown);
        Store.write(c, d -> d.replace("remind", null, v));
    }

    // ---------------------------------------------------------------- the owner
    void save(One o) {
        if (o.id == 0) { o.id = System.currentTimeMillis(); for (One x : all) if (x.id >= o.id) o.id = x.id + 1; all.add(o); }
        o.due = o.later = 0; o.shown = 0; o.armed = false;
        keep(o);
    }
    void delete(One o) { all.remove(o); final long id = o.id; Store.write(c, d -> d.delete("remind", "id = ?", new String[]{String.valueOf(id)})); }
    /** Done: a single one goes; one that comes again waits for its next time. */
    void done(One o, long now) {
        if (o.every == ONCE) { delete(o); return; }
        o.due = o.later = 0; o.shown = 0;
        o.armed = o.kind == LEAVE && o.armed;
        if (o.kind == AT) o.at = next(o.at, o.every, now);
        keep(o);
    }
    void said(One o, int how) { o.shown = how; keep(o); }
    void later(One o, long until) { o.due = 0; o.later = until; o.shown = 0; keep(o); }
    /** The same hour on a later day, by the calendar (not by 24 hours). */
    static long next(long at, int every, long now) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(at);
        int step = every == WEEKLY ? 7 : 1;
        if (now - at > 40L * 86_400_000L) k.add(Calendar.DAY_OF_YEAR, (int) ((now - at) / 86_400_000L / step) * step - step);   // long asleep: near today at once
        while (k.getTimeInMillis() <= now) k.add(Calendar.DAY_OF_YEAR, step);
        return k.getTimeInMillis();
    }

    // ---------------------------------------------------------------- the car
    private void fire(One o, long now, String why) {
        if (o.due > 0) return;
        o.due = now; o.later = 0; o.shown = 0;
        keep(o);
        Why.note(c, "remind", "حان تذكير", why);
    }
    private void when(Runnable r) { if (read) r.run(); else waiting.add(r); }
    /** The car's screen came on: a new boot, or awake after a long sleep. Not the app's own restart. */
    void started(long now) { when(() -> { if (!Guest.on(c)) for (One o : all) if (o.kind == START && o.later == 0) fire(o, now, "شُغّلت السيارة"); }); }
    void trip(long now) { when(() -> { if (!Guest.on(c)) for (One o : all) if (o.kind == TRIP && o.later == 0) fire(o, now, "بدأت رحلة"); }); }
    /** Each second: the hours. */
    void tick(long now) {
        if (!read || Guest.on(c)) return;
        for (One o : all) {
            if (o.due > 0) continue;
            if (o.later > 0) { if (now >= o.later) fire(o, now, "انتهت مدة التأجيل"); }
            else if (o.kind == AT && now >= o.at) fire(o, now, "حان وقته");
        }
    }
    /** Each good fix. Reached: near and slow, so a road beside the place is not an arrival. */
    void at(double lat, double lon, float kmh, long now) {
        if (!read || Guest.on(c)) return;
        for (One o : all) {
            if ((o.kind != ARRIVE && o.kind != LEAVE) || o.due > 0 || o.later > 0 || o.lat > 90) continue;
            double k = Day.km(o.lat, o.lon, lat, lon);
            boolean was = o.armed;
            if (o.kind == ARRIVE) {
                if (!o.armed) o.armed = k > FAR;
                else if (k < NEAR && kmh < 25) { o.armed = false; fire(o, now, "وصلت السيارة إلى المكان المحدد"); continue; }
            } else {
                if (!o.armed) o.armed = k < NEAR && kmh < 25;
                else if (k > FAR) { o.armed = false; fire(o, now, "غادرت السيارة المكان المحدد"); continue; }
            }
            if (was != o.armed) keep(o);
        }
    }

    /** The first that waits for the owner, the longest due first; null: none, or a guest has the car. */
    One due() {
        if (Guest.on(c)) return null;
        One f = null;
        for (One o : all) if (o.due > 0 && (f == null || o.due < f.due)) f = o;
        return f;
    }
    int dueCount() { int n = 0; for (One o : all) if (o.due > 0) n++; return n; }

    // ---------------------------------------------------------------- its words
    static String when(One o, long now) {
        if (o.due > 0) return "حان الآن";
        if (o.later > 0) return "مؤجّل إلى " + time(o.later, now);
        String again = o.every == ONCE ? "" : o.kind == AT ? (o.every == WEEKLY ? "، كل أسبوع" : "، كل يوم") : "، كل مرة";
        switch (o.kind) {
            case START: return "عند تشغيل السيارة" + again;
            case TRIP: return "عند بدء الرحلة" + again;
            case ARRIVE: return "عند الوصول إلى " + o.place + again;
            case LEAVE: return "عند مغادرة " + o.place + again;
            default: return time(o.at, now) + again;
        }
    }
    static String time(long at, long now) {
        Calendar a = Calendar.getInstance(), n = Calendar.getInstance();
        a.setTimeInMillis(at); n.setTimeInMillis(now);
        String day = "";
        for (int i = 0; i < 2; i++) {
            if (a.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR) && a.get(Calendar.YEAR) == n.get(Calendar.YEAR)) { day = i == 0 ? "اليوم" : "غدًا"; break; }
            n.add(Calendar.DAY_OF_YEAR, 1);
        }
        if (day.isEmpty()) day = Day.weekday(at) + " " + Ui.ar(a.get(Calendar.DAY_OF_MONTH) + "/" + (a.get(Calendar.MONTH) + 1));
        return day + " " + Day.clockOf(at);
    }
}
