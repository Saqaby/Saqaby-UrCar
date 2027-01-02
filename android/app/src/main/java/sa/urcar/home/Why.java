package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «لماذا حدث هذا؟»: what the app decided by itself and the reason, in words its owner reads. Only what changed, never a
 * place, a name or what was listened to; the same line not twice within its feature's gap. Kept two weeks, 500 lines at
 * most; nothing is written while a guest has the car.
 */
final class Why {
    private Why() {}
    static final int MOST = 500;
    static final long KEEP_MS = 14 * 24 * 3600_000L;
    /** key, name, the minutes before the same line may be written again. */
    static final String[][] FEATURES = {{"dua", "الأذكار", "10"}, {"travel", "دعاء السفر", "1440"}, {"khatma", "الختمة", "5"}, {"adhan", "الأذان", "10"}, {"mosque", "المسجد", "60"},
            {"gps", "الموقع", "5"}, {"limit", "حد السرعة", "60"}, {"weather", "الطقس", "60"}, {"alert", "التنبيهات", "15"}, {"guess", "توقع الوجهة", "10"}, {"city", "المدن", "10"}, {"remind", "التذكيرات", "1"}, {"short", "الاختصار", "30"}, {"rider", "جوال الراكب", "1"}};
    static String name(String key) { for (String[] f : FEATURES) if (f[0].equals(key)) return f[1]; return key; }
    private static long gap(String key) { for (String[] f : FEATURES) if (f[0].equals(key)) return Integer.parseInt(f[2]) * 60_000L; return 600_000L; }

    static boolean on(Context c) { return Prefs.of(c).getBoolean("why_on", true); }
    private static final Map<String, Long> said = new HashMap<>();
    private static final List<String> recent = new ArrayList<>();
    private static int added;
    /** For the owner's report: the last five decisions of this run, the feature's key and the hour only. */
    static String recent(Context c) { synchronized (said) { return Guest.on(c) ? "" : String.join(", ", recent); } }

    static void note(Context c, String feature, String what, String why) {
        if (!on(c) || Guest.on(c)) return;
        final long now = System.currentTimeMillis();
        String line = feature + "|" + what + "|" + why;
        synchronized (said) {
            Long last = said.get(line);
            if (last != null && now >= last && now - last < gap(feature)) return;
            if (said.size() > 200) said.clear();
            said.put(line, now);
            recent.add(0, feature + " " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(now)));
            if (recent.size() > 5) recent.remove(5);
        }
        Store.write(c, d -> {
            ContentValues v = new ContentValues();
            v.put("at", now); v.put("feature", feature); v.put("what", what); v.put("why", why);
            d.insert("why", null, v);
            if (added++ % 40 == 0) trim(d, now);
        });
    }
    private static void trim(android.database.sqlite.SQLiteDatabase d, long now) {
        d.delete("why", "at < ? OR id <= (SELECT MAX(id) FROM why) - " + MOST, new String[]{String.valueOf(now - KEEP_MS)});
    }
    static void clear(Context c, Runnable done) {
        synchronized (said) { said.clear(); recent.clear(); }
        Store.read(c, d -> d.delete("why", null, null), n -> done.run());
    }
    /** The newest first: {at, feature, what, why}; feature null: all. */
    static void list(Context c, String feature, java.util.function.Consumer<List<Object[]>> answer) {
        Store.read(c, d -> {
            List<Object[]> out = new ArrayList<>();
            try (Cursor q = d.query("why", new String[]{"at", "feature", "what", "why"}, feature == null ? null : "feature = ?", feature == null ? null : new String[]{feature}, null, null, "id DESC", String.valueOf(MOST))) {
                while (q.moveToNext()) out.add(new Object[]{q.getLong(0), q.getString(1), q.getString(2), q.getString(3)});
            }
            return out;
        }, r -> answer.accept(r == null ? new ArrayList<>() : r));
    }
}
