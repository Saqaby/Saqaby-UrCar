package sa.urcar.home;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The records that grow, in one database on the screen (urcar.db); the settings stay in Prefs. All of it is written and
 * read on one thread of its own, never on the views'. Nothing in it leaves the screen.
 */
final class Store extends SQLiteOpenHelper {
    private static Store one;
    private static Handler work;
    private Store(Context c) { super(c.getApplicationContext(), "urcar.db", null, 2); }

    static synchronized Handler thread() {
        if (work == null) { HandlerThread t = new HandlerThread("store", android.os.Process.THREAD_PRIORITY_BACKGROUND); t.start(); work = new Handler(t.getLooper()); }
        return work;
    }
    private static synchronized Store get(Context c) { if (one == null) one = new Store(c); return one; }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS why (id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, feature TEXT NOT NULL, what TEXT NOT NULL, why TEXT NOT NULL)");
        d.execSQL("CREATE INDEX IF NOT EXISTS why_at ON why(at)");
        two(d);
    }
    // «IF NOT EXISTS»: a screen that went back to version 1 of the database and came again still has them
    private static void two(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS remind (id INTEGER PRIMARY KEY, text TEXT NOT NULL, kind INTEGER NOT NULL, every INTEGER NOT NULL, at INTEGER NOT NULL, later INTEGER NOT NULL, lat REAL, lon REAL, place TEXT NOT NULL, armed INTEGER NOT NULL, due INTEGER NOT NULL, shown INTEGER NOT NULL)");
        d.execSQL("CREATE TABLE IF NOT EXISTS parked (at INTEGER NOT NULL, fix_at INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, acc REAL NOT NULL, spot TEXT NOT NULL, floor TEXT NOT NULL, note TEXT NOT NULL)");
    }
    /** Each version adds to the one before it; nothing of the owner's is dropped. */
    @Override public void onUpgrade(SQLiteDatabase d, int from, int to) { if (from < 2) two(d); }
    /** An older version of the app put back (from the test channel to the stable one): what it does not know is left alone. */
    @Override public void onDowngrade(SQLiteDatabase d, int from, int to) { }

    /** Soon, on the store's thread; a full or broken disk loses the line, not the app. */
    static void write(Context c, Consumer<SQLiteDatabase> job) {
        final Context app = c.getApplicationContext();
        thread().post(() -> { try { job.accept(get(app).getWritableDatabase()); } catch (Exception ignored) { } });
    }
    /** Read on the store's thread, answered on the views' (null when it could not be read). */
    static <T> void read(Context c, Function<SQLiteDatabase, T> job, Consumer<T> answer) {
        final Context app = c.getApplicationContext();
        thread().post(() -> {
            T r = null;
            try { r = job.apply(get(app).getReadableDatabase()); } catch (Exception ignored) { }
            final T out = r;
            new Handler(Looper.getMainLooper()).post(() -> answer.accept(out));
        });
    }
}
