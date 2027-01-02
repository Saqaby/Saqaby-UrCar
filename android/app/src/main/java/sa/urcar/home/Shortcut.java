package sa.urcar.home;

import android.content.Context;
import android.content.Intent;

import java.util.List;

/**
 * The one shortcut that changes with the moment, in the gold line that was there already («إلى العمل؟»). Rules in their
 * order, the first that holds is shown; it keeps its place twenty seconds at least, so the line does not flicker. While
 * moving only the way guessed and a reminder's few words; what asks for reading waits for the car to stand.
 */
final class Shortcut {
    static final long STAY_MS = 20_000, SAY_MS = 12_000, PARK_MS = 90_000;
    /** key, name: what the owner may pin in its place. */
    static final String[][] PINS = {{"remind", "تذكيراتي"}, {"parked", "أين أوقفت سيارتي؟"}, {"fuel", "سجل الوقود"}, {"care", "الصيانة"}, {"trips", "رحلاتي"}, {"library", "المكتبة الصوتية"}, {"khatma", "ورد الطريق"}, {"rider", "جوال الراكب"}, {"hub", "خدماتي"}, {"diag", "التشخيص"}};

    static final class One {
        final String key, text, why; final int icon; final Runnable go;
        One(String key, String text, int icon, String why, Runnable go) { this.key = key; this.text = text; this.icon = icon; this.why = why; this.go = go; }
    }
    private final PanelService s;
    Shortcut(PanelService s) { this.s = s; }
    static String mode(Context c) { return Prefs.of(c).getString("short", "auto"); }   // auto, off, or a pin's key

    private One now;
    private long since, offAt, badAt;
    private long saidAt;             // since when a reminder is said while moving
    private volatile int bad;
    private boolean parkSaid;        // the car's place was offered at this stop
    private boolean fuelSaid, tripSaid;   // so with the fuel, and the trip's telling
    private Care.Item care;          // what is said of the car now, and since when
    private long careAt;

    /** naming: the offer to name a place often stopped at (it was in the line before); guess: the way guessed. */
    One pick(long t, One guess, One naming) {
        if (Guest.on(s)) { now = null; return null; }
        One n = rule(t, guess, naming);
        boolean same = n != null && now != null && n.key.equals(now.key);
        if (same) { now = n; return n; }
        // what was shown stays its twenty seconds, unless a reminder or the way takes the line, or the car moves
        if (now != null && t - since < STAY_MS && !s.m.driving(t) && (n == null || !(n.key.equals("guess") || n.key.equals("remind") || n.key.equals("wish"))) && !now.key.equals("wish") && !now.key.equals("guess") && !now.key.equals("remind")) return now;
        now = n; since = t;
        if (n != null && !n.key.equals("guess") && !n.key.equals("pin")) Why.note(s, "short", "تبدّل الاختصار", n.why);
        return n;
    }
    /** It was touched: its turn is over at this stop. */
    void taken() { now = null; }

    private void open(Class<?> page) { s.startActivity(new Intent(s, page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    private One rule(long t, One guess, One naming) {
        String mode = mode(s);
        boolean auto = mode.equals("auto"), drive = s.m.driving(t) || s.m.lost(t);
        long stood = s.m.stoodAt > 0 ? t - s.m.stoodAt : 0;
        if (stood < 5000) { parkSaid = fuelSaid = tripSaid = false; care = null; }
        if (guess != null) return guess;
        Remind.One r = s.remind.due();
        if (r != null) {   // a reminder is not a suggestion: it is said even with the shortcut off
            if (!drive) return new One("remind", (s.remind.dueCount() > 1 ? Ui.ar(s.remind.dueCount()) + " تذكيرات: " : "تذكير: ") + r.text, Ui.Icon.CLOCK, "حان تذكير", () -> open(RemindActivity.class));
            if (r.shown == 0) { s.remind.said(r, 1); saidAt = t; }
            if (saidAt > 0 && t - saidAt < SAY_MS) return new One("remind", "تذكير: " + r.text, Ui.Icon.CLOCK, "حان تذكير", null);
        }
        Remote ride = Remote.live;   // what the passenger offers waits for one touch, at any speed; the rest for a stop
        if (ride != null && ride.wish != null) return new One("wish", "الراكب يقترح: " + ride.wish[0], Ui.Icon.NAVI, "اقترح الراكب وجهة", drive ? () -> ride.wish(true) : () -> open(RemoteActivity.class));
        if (drive) return null;
        if (auto) {
            if (ride != null && ride.on() && stood >= Scene.STILL_MS && stood < 60_000) return new One("rider", "جوال الراكب متصل", Ui.Icon.PHONES, "جوال الراكب متصل بالشاشة", () -> open(RemoteActivity.class));
            // the net gone a minute, and surahs kept on the screen
            boolean online = Net.online(s);
            if (online) offAt = 0; else if (offAt == 0) offAt = t;
            if (offAt > 0 && t - offAt > 60_000 && t - offAt < 4 * 60_000L && !Guest.hidesSound(s) && LibStore.any(s))
                return new One("offline", "لا إنترنت: افتح المحفوظ على الشاشة", Ui.Icon.PHONES, "انقطع الإنترنت، وعلى الشاشة تلاوات محفوظة", () -> open(LibraryActivity.class));
            // where a tank was filled before: asked, never written by itself
            if (stood >= 60_000 && stood < 8 * 60_000L && !fuelSaid) {
                Parked p = s.placeHere();
                if (p != null && Fuel.station(p.lat, p.lon, t) != null) return new One("fuel", "هل عبّأت الوقود؟", Ui.Icon.FUEL, "وقفت السيارة عند محطة عبّأت منها من قبل", () -> { fuelSaid = true; s.startActivity(new Intent(s, FuelActivity.class).putExtra("add", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
            }
            // the end of a way, away from home and work: where the car is left
            if (stood >= PARK_MS && stood < PARK_MS + 5 * 60_000L && !parkSaid && s.parkHere())
                return new One("park", "احفظ مكان السيارة", Ui.Icon.PIN, "وقفت السيارة بعد رحلة", () -> { parkSaid = true; s.startActivity(new Intent(s, ParkedActivity.class).putExtra("save", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
            // what the car waits for: once a day each, a minute long
            if (care == null && stood >= Scene.STILL_MS && stood < 3 * 60_000L && (care = Care.toSay(s, t)) != null) { careAt = t; Care.said(s, care, t); }
            if (care != null && t - careAt < 60_000) return new One("care", care.title() + ": " + care.when(s, t, Odo.now(s)), Ui.Icon.CAR, "بند صيانة حان أو قارب موعده", () -> { care = null; open(CareActivity.class); });
            // home, or at work, after a way worth telling
            double[] way = stood >= 2 * 60_000L && stood < 7 * 60_000L && !tripSaid ? s.tripSoFar() : null;
            if (way != null && way[1] >= 20 && !s.parkHere())
                return new One("trip", "ملخص الرحلة: " + Odo.text(s, way[1]) + "، " + Ui.remaining((long) way[2] / 1000), Ui.Icon.ROAD, "انتهت رحلة من ٢٠ كم أو أكثر", () -> { tripSaid = true; s.startActivity(new Intent(s, TripsActivity.class).putExtra("trip", (long) way[0]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
            if (naming != null) return naming;
            if (stood > 60_000 && t - badAt > 10 * 60_000L) {
                badAt = t;
                Store.thread().post(() -> { try { int n = 0; for (Diag.Row d : Diag.look(s)) if (d.state == Diag.BAD && !d.key.equals("net") && !d.key.equals("gps")) n++; bad = n; } catch (Exception ignored) { } });
            }
            if (bad > 0 && stood > 60_000 && stood < 10 * 60_000L) return new One("diag", "في الشاشة ما يحتاج إصلاحًا: اعرضه", Ui.Icon.PULSE, "بند أحمر في التشخيص", () -> { bad = 0; open(DiagActivity.class); });
            return null;
        }
        if (mode.equals("off") || stood < Scene.STILL_MS) return null;
        switch (mode) {
            case "remind": return pin("تذكيراتي", Ui.Icon.CLOCK, RemindActivity.class);
            case "parked": return pin("أين أوقفت سيارتي؟", Ui.Icon.PIN, ParkedActivity.class);
            case "fuel": return pin("سجل الوقود", Ui.Icon.FUEL, FuelActivity.class);
            case "care": return pin("الصيانة", Ui.Icon.CAR, CareActivity.class);
            case "trips": return pin("رحلاتي", Ui.Icon.ROAD, TripsActivity.class);
            case "library": return pin("المكتبة الصوتية", Ui.Icon.PHONES, LibraryActivity.class);
            case "khatma": return pin("ورد الطريق", Ui.Icon.BOOK, KhatmaActivity.class);
            case "rider": return pin("جوال الراكب", Ui.Icon.PHONES, RemoteActivity.class);
            case "hub": return pin("خدماتي", Ui.Icon.GRID, HubActivity.class);
            case "diag": return pin("التشخيص", Ui.Icon.PULSE, DiagActivity.class);
            default: return null;
        }
    }
    private One pin(String text, int icon, Class<?> page) { return new One("pin", text, icon, "", () -> open(page)); }
}
