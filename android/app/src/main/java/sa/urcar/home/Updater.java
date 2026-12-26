package sa.urcar.home;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The app updates itself from this repository: app-apk.yml publishes each build in the release «app-test», with
 * version.json ({"versionCode": n}), and promote.yml copies a tried one to «app-stable» (see base()). A newer one is downloaded and handed to Android's installer, which asks the
 * owner once («تثبيت»). Every 6 hours while online, or «تحديث الآن» in the settings.
 */
final class Updater {
    private Updater() {}
    /**
     * While Android's installer asks «تثبيت», nothing of ours may be drawn over it: Android ignores a tap on a button
     * that another app's window covers (the strip over the navigation, version 70), and the update cannot be accepted.
     */
    static volatile long installingAt;
    static boolean installing() { return System.currentTimeMillis() - installingAt < 3 * 60_000L; }
    /** The last check's outcome, for the settings: «الإصدار ٧٣ نُزّل», «لم أصل إلى التحديث: …». */
    private static void said(Context c, String s) { Prefs.put(c, "upd_last", new java.text.SimpleDateFormat("d/M HH:mm", java.util.Locale.US).format(new java.util.Date()) + " " + s); }
    static final String REPO = "https://github.com/Saqaby/Saqaby-UrCar/releases/download/";
    /**
     * Two channels: «test» follows every build (app-test: the owner's screen, where a change is tried first), sealed to
     * the owner's number (Sealed.java) and followed only where that number was given; «stable» what was promoted to
     * app-stable (promote.yml) once it worked there. Every other screen is on «stable», one left on «test» as well.
     */
    static boolean test(Context c) { return unlocked(c) && Prefs.of(c).getString("channel", "stable").equals("test"); }
    static final String KEY = "test_key2";   // the first number was changed with version 176: what it opened is asked for again
    static boolean unlocked(Context c) { return !Prefs.of(c).getString(KEY, "").isEmpty(); }
    /** The owner's number, once on this screen: the channel opens, and is looked at. */
    static void unlock(Context c, String typed, java.util.function.Consumer<Boolean> answer) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            String k = null;
            try { k = Sealed.key(typed); } catch (Exception ignored) { }
            final boolean ok = k != null && Prefs.of(app).edit().putString(KEY, k).putString("channel", "test").commit();
            new Handler(Looper.getMainLooper()).post(() -> answer.accept(ok));
            if (ok) check(app, true);
        }).start();
    }
    static String base(Context c) { return REPO + (test(c) ? "app-test/" : "app-stable/"); }

    /** The same files kept in the repository, served by raw.githubusercontent.com without a redirect to another host. */
    static final String RAW = "https://raw.githubusercontent.com/Saqaby/Saqaby-UrCar/claude/urcar-arabic-head-unit-2e7knc/apk/";
    static String mirror(Context c) { return RAW + (test(c) ? "test/" : "stable/"); }

    /**
     * The release first, then its copy in the repository; each tried twice. The owner's screen got 404s and 504s from
     * the release downloads (which redirect to another host) and stopped updating at version 50.
     */
    /** One check at a time: «تحديث الآن» pressed twice, or pressed while the 6-hourly check runs, wrote the same file twice. */
    private static final java.util.concurrent.atomic.AtomicBoolean busy = new java.util.concurrent.atomic.AtomicBoolean();
    static void check(Context c, boolean manual) {
        if (!busy.compareAndSet(false, true)) { if (manual) toast(c, "التحديث جارٍ، انتظر قليلًا"); return; }
        try { run(c, manual); } finally { busy.set(false); }
    }
    private static void run(Context c, boolean manual) {
        final boolean test = test(c);
        String[] bases = {base(c), mirror(c)};
        Exception last = null;
        try {
            int ours = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
            int theirs = -1;
            for (String b : bases) {
                for (int i = 0; i < 2 && theirs < 0; i++) {
                    try { theirs = new JSONObject(Net.get(b + "version.json")).getInt("versionCode"); }
                    catch (Exception e) { last = e; sleep(2000); }
                }
                if (theirs >= 0) break;
            }
            if (theirs < 0) throw last;
            if (theirs <= ours) { said(c, "محدّثة: الإصدار " + Ui.ar(ours)); if (manual) toast(c, "سيارتك محدّثة (الإصدار " + Ui.ar(ours) + ")"); return; }
            if (ready(c, theirs)) { offer(c); return; }   // downloaded before and not installed
            if (manual) toast(c, "يُنزَّل الإصدار " + Ui.ar(theirs) + "…");
            File apk = apk(c, theirs), dir = apk.getParentFile();
            dir.mkdirs();
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) if (!f.equals(apk)) f.delete();
            new File(c.getCacheDir(), "urcar.apk").delete();
            new File(c.getCacheDir(), "urcar.apk.part").delete();
            boolean got = false;
            for (String b : bases) {
                for (int i = 0; i < 2 && !got; i++) {
                    try {
                        apk.delete();
                        try { if (test) sealed(c, b, apk); else Net.download(b + "urcar.apk", apk); }
                        catch (java.io.IOException e) { throw new java.io.IOException("التنزيل: " + e.getMessage(), e); }
                        got = isApk(apk);
                        if (!got) last = new Exception("الملف المنزَّل ليس تطبيقًا");
                    } catch (Exception e) { last = e; sleep(3000); }
                }
                if (got) break;
            }
            if (!got) throw last;
            said(c, "نُزّل الإصدار " + Ui.ar(theirs) + "، وينتظر «تثبيت»");
            waiting = theirs;
            offer(c);
        } catch (Exception e) {
            said(c, "لم أصل إلى التحديث: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")"));
            if (manual) toast(c, e instanceof java.net.UnknownHostException ? "لا إنترنت في الشاشة الآن: وصّلها بشبكة الجوال ثم أعد المحاولة"
                    : "لم أصل إلى التحديث: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")"));
        }
    }
    // ---------------------------------------------------------------- Android's «تثبيت»
    /** The version downloaded and not yet installed (0: none), and whether Android has asked for it since the last check. */
    static volatile int waiting;
    static volatile boolean offered;
    private static File apk(Context c, int version) { return new File(new File(c.getFilesDir(), "update"), "urcar-" + version + ".apk"); }   // not the cache, which Android may empty while it is written
    private static boolean ready(Context c, int version) {
        android.content.pm.PackageInfo p = null;
        try { if (apk(c, version).exists()) p = c.getPackageManager().getPackageArchiveInfo(apk(c, version).getPath(), 0); } catch (Exception ignored) { }
        if (p == null || p.versionCode != version || !c.getPackageName().equals(p.packageName)) return false;   // half a file is not read as an app
        waiting = version;
        return true;
    }
    /** PanelService hands it over at its next second, or after the card that is up. */
    private static void offer(Context c) { offered = false; if (PanelService.live == null) go(c); }
    /** To Android's installer, which asks the owner itself. */
    static void go(Context c) {
        final int v = waiting;
        installingAt = System.currentTimeMillis();
        if (PanelService.live != null) PanelService.live.stripReset();
        new Thread(() -> {
            try {
                try { install(c, apk(c, v)); }
                catch (Exception e) { sleep(2000); install(c, apk(c, v)); }   // once more, in a new session
            } catch (Exception e) {
                installingAt = 0;
                said(c, "لم يكتمل التثبيت (" + e.getMessage() + ")");
                toast(c, "لم يكتمل التحديث");
            }
        }).start();
    }

    private static void sealed(Context c, String base, File apk) throws Exception {
        File shut = new File(apk.getPath() + ".sealed");
        try { Net.download(base + "urcar.bin", shut); Sealed.open(shut, apk, Prefs.of(c).getString(KEY, "")); }
        finally { shut.delete(); }
    }
    /** An APK is a zip of some size: «PK» first, more than half a megabyte. */
    private static boolean isApk(File f) {
        if (f.length() < 500_000) return false;
        try (FileInputStream in = new FileInputStream(f)) { return in.read() == 'P' && in.read() == 'K'; } catch (Exception e) { return false; }
    }
    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }

    private static void install(Context c, File apk) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        // the sessions of earlier tries (an «تثبيت» not pressed, a write that failed) are let go first
        for (PackageInstaller.SessionInfo si : pi.getMySessions()) try { pi.abandonSession(si.getSessionId()); } catch (Exception ignored) { }
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        sp.setSize(apk.length());
        int id = pi.createSession(sp);
        PackageInstaller.Session s = pi.openSession(id);
        try {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("urcar.apk", 0, apk.length())) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                s.fsync(out);
            }
            Intent done = new Intent(c, Done.class);
            s.commit(PendingIntent.getBroadcast(c, id, done, PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
            s.close();
        } catch (Exception e) {
            try { s.abandon(); } catch (Exception ignored) { }
            throw new Exception("التثبيت: " + e.getMessage(), e);
        }
    }

    private static void toast(Context c, String t) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c.getApplicationContext(), t, Toast.LENGTH_LONG).show());
    }

    /** The installer's answer: it needs the owner's «تثبيت» first (an app that is not part of the system). */
    public static class Done extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                installingAt = System.currentTimeMillis();
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                installingAt = 0;
                String why = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                said(c, "لم يكتمل التثبيت (" + st + (why == null ? "" : ": " + why) + ")");
                Toast.makeText(c, "لم يكتمل التحديث", Toast.LENGTH_LONG).show();
            }
        }
    }
}
