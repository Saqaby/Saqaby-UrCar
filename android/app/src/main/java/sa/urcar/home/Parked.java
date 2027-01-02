package sa.urcar.home;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.Locale;

/** «أين أوقفت سيارتي؟»: the one place kept, by the owner's own touch, with what its fix was worth at that moment. */
final class Parked {
    long at, fixAt;              // when it was saved; when the GPS last knew where it was
    double lat, lon;
    float acc = -1;              // metres; -1: not said
    String spot = "", floor = "", note = "";

    /** A fix older or wider than this is said to be so. */
    static final long OLD_MS = 60_000;
    static final float WIDE = 50;

    boolean old() { return at - fixAt > OLD_MS; }
    boolean wide() { return acc < 0 || acc > WIDE; }
    /** Google's own link for a point, the same on every phone: https://developers.google.com/maps/documentation/urls */
    String link() { return "https://www.google.com/maps/search/?api=1&query=" + coords(); }
    String coords() { return String.format(Locale.US, "%.6f,%.6f", lat, lon); }

    static void read(Context c, java.util.function.Consumer<Parked> answer) {
        Store.read(c, d -> {
            try (Cursor q = d.rawQuery("SELECT at, fix_at, lat, lon, acc, spot, floor, note FROM parked ORDER BY at DESC LIMIT 1", null)) {
                if (!q.moveToNext()) return null;
                Parked p = new Parked();
                p.at = q.getLong(0); p.fixAt = q.getLong(1); p.lat = q.getDouble(2); p.lon = q.getDouble(3); p.acc = q.getFloat(4);
                p.spot = q.getString(5); p.floor = q.getString(6); p.note = q.getString(7);
                return p;
            }
        }, answer);
    }
    void keep(Context c) {
        final ContentValues v = new ContentValues();
        v.put("at", at); v.put("fix_at", fixAt); v.put("lat", lat); v.put("lon", lon); v.put("acc", acc); v.put("spot", spot); v.put("floor", floor); v.put("note", note);
        Store.write(c, d -> {
            d.beginTransaction();
            try { d.delete("parked", null, null); d.insertOrThrow("parked", null, v); d.setTransactionSuccessful(); } finally { d.endTransaction(); }
        });
    }
    static void forget(Context c) { Store.write(c, d -> d.delete("parked", null, null)); }
}
