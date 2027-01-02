package sa.urcar.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The street map's squares, for the one page that sets a place exactly (PinActivity). By OpenStreetMap's tile policy
 * (operations.osmfoundation.org/policies/tiles): only what is being looked at, never ahead of it; the app's own name
 * said; each kept for a week or more. Asked for only while that page is open.
 */
final class Tiles {
    static final int MAX = 19;
    private static final long WEEK = 7 * 86400_000L, AGAIN = 20_000;
    private static final long ROOM = 24L << 20;   // of the disk, the oldest go first

    private final Context c;
    private final File dir;
    private final String agent;
    private final Runnable came;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> kept = new LruCache<>(48);   // 128 KB each
    private final Map<String, Long> asked = new HashMap<>();            // on their way (MAX_VALUE), or when to ask again
    private volatile java.util.Set<String> wanted = new java.util.HashSet<>();
    private volatile boolean shut;
    /** The last answer from the net was a failure: the page says so. */
    boolean cut;

    Tiles(Context a, Runnable came) {
        c = a.getApplicationContext(); this.came = came;
        dir = new File(c.getCacheDir(), "tiles");
        String v = "";
        try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        agent = "UrCar/" + (v == null || v.isEmpty() ? "1" : v) + " (Android; " + c.getPackageName() + ")";
        net.execute(this::trim);
    }

    /** What is on the view now: what left it before it was fetched is not fetched. */
    void looking(java.util.Set<String> keys) { wanted = keys; }

    /** The square, or null while it is fetched. On the main thread. */
    Bitmap get(int z, int x, int y) {
        String k = z + "_" + x + "_" + y;
        Bitmap b = kept.get(k);
        if (b != null || shut) return b;
        Long at = asked.get(k);
        if (at != null && android.os.SystemClock.elapsedRealtime() < at) return null;
        asked.put(k, Long.MAX_VALUE);
        net.execute(() -> {
            Bitmap got = null; boolean tried = false;
            try {
                File f = new File(dir, k + ".png");
                boolean fresh = f.isFile() && System.currentTimeMillis() - f.lastModified() < WEEK;
                if (!fresh && !shut && wanted.contains(k)) { tried = true; try { fetch("https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png", f); } catch (Exception e) { if (!f.isFile()) throw e; } }
                if (f.isFile()) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.RGB_565; got = BitmapFactory.decodeFile(f.getPath(), o); if (got == null) f.delete(); }
            } catch (Exception ignored) { }
            final Bitmap r = got; final boolean t = tried;
            h.post(() -> {
                if (shut) return;
                if (r != null) { kept.put(k, r); asked.remove(k); } else asked.put(k, t ? android.os.SystemClock.elapsedRealtime() + AGAIN : 0);
                if (t || r != null) cut = r == null;
                came.run();
            });
        });
        return null;
    }
    private void fetch(String url, File to) throws Exception {
        HttpURLConnection u = (HttpURLConnection) new URL(url).openConnection();
        u.setConnectTimeout(10000);
        u.setReadTimeout(12000);
        u.setRequestProperty("User-Agent", agent);
        dir.mkdirs();
        File part = new File(to.getPath() + ".part" + Thread.currentThread().getId());
        try {
            if (u.getResponseCode() != 200) throw new Exception("HTTP " + u.getResponseCode());
            try (InputStream in = u.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            if (!part.renameTo(to)) throw new Exception("rename");
        } finally { u.disconnect(); part.delete(); }
    }
    private void trim() {
        File[] all = dir.listFiles();
        if (all == null) return;
        long sum = 0;
        for (File f : all) sum += f.length();
        if (sum <= ROOM) return;
        long[][] by = new long[all.length][];
        for (int i = 0; i < all.length; i++) by[i] = new long[]{all[i].lastModified(), i};
        Arrays.sort(by, (a, b) -> Long.compare(a[0], b[0]));
        for (long[] b : by) { if (sum <= ROOM / 2) break; File f = all[(int) b[1]]; sum -= f.length(); f.delete(); }
    }
    void close() { shut = true; net.shutdownNow(); kept.evictAll(); }
}
