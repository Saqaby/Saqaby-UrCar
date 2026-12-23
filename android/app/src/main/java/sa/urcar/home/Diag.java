package sa.urcar.home;

import android.Manifest;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/**
 * What works and what does not, looked at when asked and never by a timer. States only: no place, no name, no number of
 * the device. DiagActivity shows it, Report takes the codes of what is not well.
 */
final class Diag {
    private Diag() {}
    static final int OK = 0, WARN = 1, BAD = 2, NONE = 3;   // green, yellow, red, grey: not tried or not needed

    static final class Row {
        final String key, name;
        int state = NONE;
        String said = "", cause = "", steps = "";
        String goName = ""; Intent go;      // the setting that mends it
        Runnable again;                     // what «أعد الاختبار» does besides looking again
        Row(String key, String name) { this.key = key; this.name = name; }
        Row is(int state, String said) { this.state = state; this.said = said; return this; }
        Row why(String cause, String steps) { this.cause = cause; this.steps = steps; return this; }
        Row fix(String goName, Intent go) { this.goName = goName; this.go = go; return this; }
    }

    /** The last answer of a real try of the internet (netTry): 0 not tried, 1 it answered, 2 it did not. */
    static volatile int netTried;
    static void netTry(Context c, Runnable done) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try { netTried = Net.get(Updater.RAW + "version.json").contains("versionCode") ? 1 : 2; } catch (Exception e) { netTried = 2; }
            new android.os.Handler(android.os.Looper.getMainLooper()).post(done);
        }).start();
    }

    static String ago(long ms) {
        long s = Math.max(0, ms / 1000);
        return s < 60 ? "قبل " + Ui.ar(s) + " ث" : s < 3600 ? "قبل " + Ui.minutes((int) (s / 60)) : s < 48 * 3600 ? "قبل " + Ui.hours((int) (s / 3600)) : "قبل " + Ui.qty((int) (s / 86400), "يوم", "يومين", "أيام");
    }

    static List<Row> look(Context c) {
        List<Row> out = new ArrayList<>();
        final PanelService s = PanelService.live;
        long now = System.currentTimeMillis();
        Uri us = Uri.parse("package:" + c.getPackageName());
        boolean loc = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == 0, online = Net.online(c), notif = NotiListener.allowed(c), over = Settings.canDrawOverlays(c);

        // ---- the place
        Row r = new Row("gps", "إشارة GPS");
        r.again = () -> { if (PanelService.live != null) PanelService.live.startLocation(); };
        if (!loc) r.is(NONE, "ينتظر إذن الموقع").why("لا يصل موقع بلا إذن.", "امنح إذن الموقع أولًا.");
        else if (s == null || s.m.fixAt == 0) r.is(WARN, "لا قراءة منذ التشغيل").why("السيارة تحت سقف، أو هوائي GPS غير موصول، أو «الموقع» مغلق في أندرويد.", "افتح «الموقع» في أندرويد، وقف تحت السماء دقيقتين، ثم أعد الاختبار.")
                .fix("إعدادات الموقع", new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        else {
            long age = now - s.m.fixAt;
            String acc = s.m.acc > 0 ? "، الدقة ±" + Ui.ar(Math.round(s.m.acc)) + " م" : "";
            if (s.m.fresh(now)) r.is(s.m.acc > 50 ? WARN : OK, "تصل الآن" + acc).why(s.m.acc > 50 ? "الدقة ضعيفة: مبانٍ عالية أو سقف قريب." : "", s.m.acc > 50 ? "تتحسن وحدها في مكان مكشوف." : "");
            else r.is(age < 10 * 60_000L ? WARN : BAD, "آخر قراءة " + ago(age) + acc).why("انقطعت الإشارة: نفق، أو موقف مغطى، أو هوائي مفصول.", "اخرج إلى مكان مكشوف. إن بقيت مقطوعة تحت السماء فافحص سلك الهوائي خلف الشاشة.")
                    .fix("إعدادات الموقع", new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        }
        out.add(r);
        out.add(r = new Row("loc", "إذن الموقع"));
        if (loc) r.is(OK, "ممنوح"); else r.is(BAD, "غير ممنوح").why("للسرعة والاتجاه والمواقيت والحرارة.", "افتح أذونات سيارتك، ثم «الموقع»، ثم «السماح».").fix("أذونات سيارتك", new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, us));

        // ---- the net, the weather
        out.add(r = new Row("net", "الإنترنت"));
        if (!online) r.is(BAD, "غير متصل").why("الشاشة ليست على شبكة.", "شغّل نقطة اتصال الجوال وصِل الشاشة بها. المواقيت والسرعة وحد السرعة والختمة المنزّلة تعمل بدونه.").fix("إعدادات الشبكة", new Intent(Settings.ACTION_WIFI_SETTINGS));
        else if (netTried == 2) r.is(WARN, "الشبكة موصولة ولا يصل رد").why("الشبكة بلا إنترنت، أو تاريخ الشاشة خطأ، أو الباقة منتهية.", "افتح موقعًا في المتصفح للتأكد، وراجع تاريخ الشاشة ووقتها.").fix("إعدادات الشبكة", new Intent(Settings.ACTION_WIFI_SETTINGS));
        else r.is(OK, netTried == 1 ? "متصل، ووصل رد" : "متصل");
        out.add(r = new Row("wx", "الطقس"));
        long wa = s == null ? 0 : s.weatherAt();
        r.again = () -> { if (PanelService.live != null) PanelService.live.askWeather(); };
        if (wa == 0) r.is(online ? WARN : NONE, "لم يصل بعد").why(online ? "لم يرد مصدر الطقس (Open-Meteo) بعد." : "ينتظر الإنترنت.", "أعد الاختبار بعد دقيقة.");
        else r.is(now - wa < 3 * 3600_000L ? OK : WARN, "آخر تحديث " + ago(now - wa)).why(now - wa < 3 * 3600_000L ? "" : "لا إنترنت منذ ذلك الوقت، أو لم يرد المصدر.", now - wa < 3 * 3600_000L ? "" : "صِل الشاشة بالإنترنت ثم أعد الاختبار.");

        // ---- the permissions that carry a feature
        Intent nl = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
        out.add(r = new Row("notif", "الوصول إلى الإشعارات"));
        if (notif) r.is(OK, "ممنوح"); else r.is(WARN, "غير ممنوح").why("بدونه لا يظهر المنعطف ولا اسم المقطع ولا تنبيهات الطريق.", "فعّل «سيارتك» في القائمة.").fix("افتح القائمة", nl);
        out.add(r = new Row("nav", "إشعارات الملاحة"));
        if (!notif) r.is(NONE, "تنتظر الإذن").why("تُقرأ من إشعار تطبيق الملاحة.", "امنح الوصول إلى الإشعارات أولًا.").fix("افتح القائمة", nl);
        else if (NotiListener.navigating()) r.is(OK, NotiListener.navIcon != null ? "يصل المنعطف وسهمه" : "يصل النص بلا سهم");
        else if (!NotiListener.navSaid.isEmpty()) r.is(OK, "وصلت في هذا التشغيل");
        else r.is(NONE, "لم تصل بعد").why("لم تبدأ ملاحة منذ تشغيل الشاشة.", "ابدأ مسارًا في تطبيق الملاحة ثم أعد الاختبار. إن بقيت كذلك فالتطبيق لا يكتب المنعطف في إشعاره.");
        out.add(r = new Row("over", "العرض فوق التطبيقات"));
        if (over) r.is(OK, "ممنوح"); else r.is(WARN, "غير ممنوح").why("بدونه لا تظهر بطاقة الدعاء ولا الشريط العائم فوق الخرائط.", "فعّل «سيارتك» في الصفحة.").fix("افتح الصفحة", new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, us));
        out.add(r = new Row("svc", "خدمة سيارتك"));
        if (s != null) r.is(OK, "تعمل"); else r.is(BAD, "متوقفة").why("أوقفها أندرويد أو برنامج تنظيف الذاكرة.", "أعد الاختبار ليعاد تشغيلها، واستثنِ «سيارتك» من أي منظف ذاكرة.");
        r.again = () -> { if (PanelService.live == null) PanelService.start(c); };

        // ---- what lies in the app and on the screen
        out.add(r = new Row("limits", "حدود السرعة"));
        boolean lim = Prefs.of(c).getBoolean("limit_on", true);
        if (!has(c, "limits.bin")) r.is(BAD, "قاعدة البيانات مفقودة").why("ملف التطبيق ناقص.", "أعد تثبيت آخر إصدار.");
        else if (!lim) r.is(NONE, "متوقفة من الإعدادات"); else r.is(OK, s != null && s.limitNow() > 0 ? "يظهر الحد الآن" : "القاعدة سليمة").why("", s != null && s.limitNow() > 0 ? "" : "يظهر الحد على الطرق المسجلة في OpenStreetMap وأنت تسير فوق ١٥ كم/س.");
        out.add(r = new Row("audio", "الملفات الصوتية"));
        boolean du = has(c, "dua/riding.mp3") && has(c, "dua/travel.mp3") && has(c, "dua/home.mp3"), ad = Sound.adhanKept(c);
        if (!du) r.is(BAD, "الأذكار مفقودة").why("ملف التطبيق ناقص.", "أعد تثبيت آخر إصدار.");
        else if (!ad) r.is(WARN, "الأذكار سليمة، والأذان لم يُنزَّل").why("يُنزَّل الأذان مرة واحدة حين يتوفر الإنترنت.", "صِل الشاشة بالإنترنت وأعد تشغيلها."); else r.is(OK, "الأذكار والأذان على الشاشة");
        out.add(r = new Row("disk", "التخزين"));
        long free = LibStore.free(c);
        if (free > 1_000_000_000L) r.is(OK, "المتاح " + LibStore.gb(free)); else r.is(free > 200_000_000L ? WARN : BAD, "المتاح " + LibStore.gb(free)).why("المساحة الضيقة توقف التحديث وتنزيل التلاوات.", "احذف تلاوات أو تطبيقات لا تحتاجها.").fix("تخزين الشاشة", new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        out.add(r = new Row("ram", "الذاكرة"));
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
        r.is(mi.lowMemory ? WARN : OK, "المتاح " + LibStore.gb(mi.availMem) + " من " + LibStore.gb(mi.totalMem));
        if (mi.lowMemory) r.why("تطبيقات كثيرة مفتوحة، فقد يغلق أندرويد بعضها.", "أغلق ما لا تستخدمه أو أعد تشغيل الشاشة.");

        // ---- the screen and the app
        out.add(r = new Row("android", "أندرويد"));
        String real = release(Build.VERSION.SDK_INT);
        boolean says = real.isEmpty() || Build.VERSION.RELEASE.split("\\.")[0].equals(real);
        r.is(says ? OK : WARN, says ? "الإصدار " + Ui.ar(Build.VERSION.RELEASE) : "الحقيقي " + Ui.ar(real) + "، والمكتوب " + Ui.ar(Build.VERSION.RELEASE));
        if (!says) r.why("بعض الشاشات تكتب إصدارًا أحدث من الذي تعمل به.", "لا يؤثر على «سيارتك». انتبه عند تنزيل تطبيقات تشترط إصدارًا أحدث.");
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        ((android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        out.add(new Row("size", "دقة الشاشة").is(OK, Ui.ar(dm.widthPixels) + " × " + Ui.ar(dm.heightPixels)));
        String v;
        try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { v = "؟"; }
        boolean test = Prefs.of(c).getString("channel", "stable").equals("test");
        out.add(new Row("app", "إصدار سيارتك").is(OK, Ui.ar(v) + (test ? "، القناة التجريبية" : "، القناة المستقرة")));
        out.add(r = new Row("upd", "التحديث"));
        String last = Prefs.of(c).getString("upd_last", "");
        boolean inst = c.getPackageManager().canRequestPackageInstalls(), failed = last.contains("لم ");
        if (!inst) r.is(WARN, "ينقصه إذن التثبيت").why("لا يستطيع التطبيق تحديث نفسه بلا إذن «تثبيت تطبيقات غير معروفة».", "فعّله لسيارتك.").fix("افتح الإذن", new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, us));
        else r.is(last.isEmpty() ? NONE : failed ? WARN : OK, last.isEmpty() ? "لم يُجرَّب بعد" : last).why(failed ? "انقطع الإنترنت أو لم يكتمل التثبيت." : "", failed ? "أعد الاختبار والإنترنت متصل." : "");
        r.again = () -> new Thread(() -> Updater.check(c, false)).start();
        out.add(r = new Row("fit", "توافق المزايا"));
        StringBuilder miss = new StringBuilder();
        if (!loc) miss.append("السرعة والمواقيت الدقيقة، ");
        if (!notif) miss.append("المنعطف وتنبيهات الطريق، ");
        if (!over) miss.append("البطاقات فوق التطبيقات، ");
        if (Prefs.nav(c).isEmpty()) miss.append("الوجهات (لا تطبيق ملاحة)، ");
        if (miss.length() == 0) r.is(OK, "كل المزايا متاحة"); else r.is(WARN, "بعضها لا يعمل").why("لا يعمل الآن: " + miss.substring(0, miss.length() - 2) + ".", "أصلح البنود الصفراء والحمراء في هذه الصفحة.");
        return out;
    }
    private static boolean has(Context c, String asset) { try (java.io.InputStream in = c.getAssets().open(asset)) { return in.read() >= 0; } catch (Exception e) { return false; } }
    private static String release(int sdk) {
        switch (sdk) { case 26: case 27: return "8"; case 28: return "9"; case 29: return "10"; case 30: return "11"; case 31: case 32: return "12"; case 33: return "13"; case 34: return "14"; case 35: return "15"; default: return ""; }
    }
    /** For the report: what is not well, «gps1 net2»; the green and the grey are left out. */
    static String codes(Context c) {
        StringBuilder b = new StringBuilder();
        try { for (Row r : look(c)) if (r.state == WARN || r.state == BAD) b.append(b.length() > 0 ? " " : "").append(r.key).append(r.state); } catch (Exception e) { return "?"; }
        return b.length() == 0 ? "ok" : b.toString();
    }
}
