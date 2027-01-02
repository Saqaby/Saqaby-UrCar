package sa.urcar.home;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.InputStream;

/**
 * How long each surah is in the khatma's own files, and where its ayahs end (assets/timings.json and ayahs.bin, made and
 * checked by src/timings_for_app.py). What is not known is said not to be: no length and no ayah is guessed.
 */
final class Timings {
    private static final int ALL = 6236;
    private JSONObject dur;
    private JSONArray timed;
    private final int[] first = new int[115];   // the ayahs before each surah
    private final Context c;
    private String ayId = "";
    private int[] ay;                           // that reciter's, each ayah's length in hundredths of a second

    Timings(Context a, JSONArray surahs) {
        c = a.getApplicationContext();
        for (int i = 0; i < 114; i++) first[i + 1] = first[i] + (surahs.optJSONObject(i) == null ? 0 : surahs.optJSONObject(i).optInt("ayahs"));
        try (InputStream in = c.getAssets().open("timings.json")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            JSONObject j = new JSONObject(b.toString("UTF-8"));
            dur = j.getJSONObject("dur"); timed = j.getJSONArray("ayahs");
        } catch (Exception e) { dur = new JSONObject(); timed = new JSONArray(); }
    }
    /** The file played is not the one measured (the source changed it): its own length, and no ayah in it is known. */
    void heard(String id, int s, int ms) { if (Math.abs(ms - length(id, s)) > 3000) other.put(id + "/" + s, ms); }
    private final java.util.Map<String, Integer> other = new java.util.HashMap<>();
    /** ms; 0: not known. */
    int length(String id, int s) { Integer o = other.get(id + "/" + s); if (o != null) return o; JSONArray a = dur.optJSONArray(id); return a == null ? 0 : a.optInt(s - 1) * 100; }
    int ayahs(int s) { return first[s] - first[s - 1]; }
    private int row(String id) { for (int i = 0; i < timed.length(); i++) if (timed.optString(i).equals(id)) return i; return -1; }
    boolean timed(String id) { return row(id) >= 0; }

    /** Where each ayah of the surah ends, ms from its start; null: not known for this recitation. */
    synchronized int[] ends(String id, int s) {
        if (!id.equals(ayId)) {
            int[] got = null; int r = row(id);
            if (r >= 0) try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(c.getAssets().open("ayahs.bin"), 16384))) {
                long skip = r * 2L * ALL;
                while (skip > 0) { long k = in.skip(skip); if (k <= 0) throw new java.io.EOFException(); skip -= k; }
                got = new int[ALL];
                for (int i = 0; i < ALL; i++) got[i] = in.readUnsignedShort();
            } catch (Exception e) { got = null; }
            ay = got; ayId = id;
        }
        if (ay == null || other.containsKey(id + "/" + s) || first[s] > ALL || ay[first[s - 1]] == 0) return null;
        int[] out = new int[ayahs(s)];
        for (int i = 0, t = 0; i < out.length; i++) out[i] = (t += ay[first[s - 1] + i]) * 10;
        return out;
    }
    /** The ayah heard at that moment (1…), or 0 when not known. */
    int ayahAt(String id, int s, int ms) {
        int[] e = ends(id, s);
        if (e == null) return 0;
        for (int i = 0; i < e.length; i++) if (ms < e[i] - 200) return i + 1;
        return e.length;
    }
    /** The start of the ayah heard at that moment; the moment itself when not known. */
    int startOf(String id, int s, int ms) {
        int[] e = ends(id, s);
        if (e == null) return ms;
        int at = 0;
        for (int x : e) { if (x > ms + 200) break; at = x; }
        return at;
    }

    /** A passage from here: where it ends. ms < 0: at the surah's own end. */
    static final class End {
        int surah, ayah, ms = -1;
        long takes;          // ms from here
        boolean khatma;      // it is the last of An-Nas
    }
    /** An ayah's end is passed over for a surah's when the surah ended this little before it. */
    static final long NEAR_END = 3 * 60_000L;
    /**
     * The longest passage from this place that ends, at an ayah's end or a surah's, within that time; null: none does, or
     * a length on the way is not known. In the order of the mushaf and at the recitation's own pace, always.
     */
    End fit(String id, int s, int ms, long room) {
        End surah = null, ayah = null;
        long before = -ms;   // from here to this surah's start
        for (int k = s; k <= 114; k++) {
            int len = length(id, k);
            if (len <= 0) break;
            if (before + len <= room) {
                surah = new End();
                surah.surah = k; surah.ayah = ayahs(k); surah.takes = before + len; surah.khatma = k == 114;
                before += len;
                continue;
            }
            int[] e = ends(id, k);
            if (e != null) for (int i = 0; i < e.length - 1; i++) {
                long t = before + e[i];
                if (t > room) break;
                if (t < 1000) continue;   // behind, or just here
                ayah = new End(); ayah.surah = k; ayah.ayah = i + 1; ayah.ms = e[i]; ayah.takes = t;
            }
            break;
        }
        return surah != null && (ayah == null || ayah.takes - surah.takes <= NEAR_END) ? surah : ayah;
    }
}
