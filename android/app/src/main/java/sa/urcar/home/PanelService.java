package sa.urcar.home;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.session.MediaController;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.Calendar;

/**
 * Keeps the panel floating on the driver's side (probe v5: the map stays live and touchable beside it) while the
 * navigation app or our home screen is in front, and hides it over any other app. Also: GPS, the temperature,
 * the adhan at each prayer time, the music, the Quran radio, and the daily update check.
 */
public class PanelService extends Service implements Panel.Actions {
    static PanelService live;

    private final Handler h = new Handler(Looper.getMainLooper());
    private Panel panel;     // the home screen's two halves, while it is open
    private Drive drive;
    private Quotes quotes;
    final Motion m = new Motion();
    // the road's speed limit (OpenStreetMap, in the app)
    private int limit;
    private long limitAt;
    private double limitLat = 999, limitLon;
    // the trip: starts when the car moves after an hour without moving (or when the screen starts)
    private long tripStart, lastMoveAt, duaUntil, savedMoveAt;
    private double tripKm, prevLat = 999, prevLon;
    private final Journal journal = new Journal(this);
    private String duaKind = "riding";   // what the quote card shows for its minute: riding, travel or home
    /** A stop this long, the car on or off, makes the next move a new trip (the riding dhikr). */
    static final long STOP_MS = 25 * 60_000L;
    private final java.util.Map<String, String[]> duas = new java.util.HashMap<>();
    static volatile boolean prefsChanged;
    private final Day day = new Day();
    private Sound sound;
    private Khatma khatma;
    TripTime way;            // how long is left of it, when it is known
    Wird wird;               // the khatma's passage for it
    private Listen library;
    private long stillSince, restUntil;
    private int restFor;
    private boolean khatmaPausedByStop, khatmaMoved;
    private long wxTriedAt, fmAt, updAt;
    private double wxLat, wxLon;
    private String lastFg = "", playedFor = "";
    private LocationManager lm;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        live = this;
        Crash.install(this);
        Safe.install(this);
        // a screen that used the app before the first-run setup (version 41) skips it; a new one gets it
        android.content.SharedPreferences pr = Prefs.of(this);
        if (!pr.contains("channel")) {
            boolean before = pr.contains("lat") || pr.contains("trip_start") || pr.contains("k_surah");
            pr.edit().putString("channel", "stable").putBoolean("setup_done", before).apply();
        }
        // the khatma's voice: Abdullah Al-Mousa on a screen being set up (the owner's choice); one already in use keeps the voice it has been hearing
        if (!pr.contains("k_reciter")) pr.edit().putString("k_reciter", pr.getBoolean("setup_done", true) ? "asim-luhaidan" : "abdullah-mousa").apply();
        // as a location service (the manifest's type): the GPS keeps coming while the navigation app is in front
        if (android.os.Build.VERSION.SDK_INT >= 29) startForeground(1, notification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        else startForeground(1, notification());
        quotes = new Quotes(this);
        scene = new Scene(this, day);
        scene.restGo = this::station; scene.mosqueGo = this::mosque;
        duas.putAll(DuaCard.texts(this));
        sound = new Sound(this);
        sound.changed = () -> h.post(this::drawRadio);
        sound.duaHeard = this::duaCard;
        hush = new Hush(this, () -> quiet("ضغطت زر المقطع التالي أو السابق"), () -> quiet("لمست الشاشة"));
        sound.voices = () -> { if (sound.praying()) hush.on(); else hush.off(); };
        Journal.bring(this);
        Journal.trim(this);
        Fuel.load(this);
        Care.load(this);
        remind = new Remind(this);
        shortcut = new Shortcut(this);
        bootSeen();
        khatma = new Khatma(this);
        new java.io.File(getFilesDir(), "soundlog.txt").delete();   // the v27 test log, no longer kept
        khatma.changed = () -> h.post(this::drawRadio);
        way = new TripTime(this);
        wird = new Wird(this, khatma, way);
        library = new Listen(this);
        library.changed = () -> h.post(this::drawRadio);
        library.ended = () -> h.post(() -> { if (Remote.live != null) Remote.live.ended(); });
        library.step = d -> h.post(() -> libraryStep(d));   // the wheel's next and previous
        PrayerMath.method = Prefs.of(this).getString("calc", "isna");
        Ui.palette(this);
        day.lat = Prefs.of(this).getFloat("lat", (float) day.lat);
        day.lon = Prefs.of(this).getFloat("lon", (float) day.lon);
        startLocation();
        new Thread(() -> { sound.cacheAdhan(); Net.refreshFm(this); }).start();
        h.post(tick);
    }

    @Override public int onStartCommand(Intent i, int f, int id) { h.post(this::applyPrefs); return START_STICKY; }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        Remote.end();
        Odo.keep(this);
        sound.release();
        if (hush != null) hush.release();
        if (strip != null) strip.show(false);
        khatma.stop();
        library.stop();
        if (lm != null) try { lm.removeUpdates(gps); } catch (Exception ignored) { }
        if (live == this) live = null;
        super.onDestroy();
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("panel", "لوحة سيارتك", NotificationManager.IMPORTANCE_MIN));
        return new Notification.Builder(this, "panel").setContentTitle("سيارتك تعمل").setSmallIcon(android.R.drawable.ic_menu_compass).build();
    }

    // ---------------------------------------------------------------- the home screen's views
    /** HomeActivity hands its two halves over while it is open; the service fills them every second. */
    void attach(Panel p, Drive d) { panel = p; drive = d; if (p != null) draw(System.currentTimeMillis()); }
    /** After «الإعدادات»: the home screen builds itself again (the driver's side may have changed). */
    void applyPrefs() { prefsChanged = true; Ui.palette(this); PrayerMath.method = Prefs.of(this).getString("calc", "isna"); }

    /**
     * «مرحبًا بك» when the screen starts: a new boot (the service starts afresh), or the screen waking after sleeping
     * ten minutes or more (a car screen often sleeps with the car rather than turning off; the tick then stops). Shown
     * by the home screen, now or when it next comes to the front.
     */
    static volatile boolean greetDue = true;
    private long lastTickAt, lastUpAt;
    Remind remind;
    private Shortcut shortcut;
    /** A boot not seen before is the car's start; the service coming back in the same boot is not. */
    private void bootSeen() {
        int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        if (boot == Prefs.of(this).getInt("boot", -2)) return;
        Prefs.of(this).edit().putInt("boot", boot).apply();
        remind.started(System.currentTimeMillis());
    }
    /** A reminder that came due, in a card, once the car has stood a while; while moving only its few words in the gold line. */
    private void remindCard(long now) {
        Remind.One o = remind.due();
        if (o == null || o.shown == 2 || m.driving(now) || m.lost(now) || m.stoodAt == 0 || now - m.stoodAt < Scene.STILL_MS || DuaCard.up() || CityCard.up() || DemoActivity.on || Updater.installing()) return;
        android.view.ViewGroup host = HomeActivity.live != null && HomeActivity.resumed ? HomeActivity.live.page() : null;
        if (host == null && (NotiListener.navigating() || RemindActivity.open || !Settings.canDrawOverlays(this))) return;   // a red light on the way: the map stays
        android.view.View card = RemindCard.view(host != null ? host.getContext() : this, o, themeDay(now),
                () -> { DuaCard.drop(); remind.done(o, System.currentTimeMillis()); }, () -> { DuaCard.drop(); remind.later(o, System.currentTimeMillis() + 30 * 60_000L); });
        duaUp = "";
        if (DuaCard.place(this, card, host, 60_000, RemindCard.width(this), true)) remind.said(o, 2);
    }
    // where the car last was, with its worth: any provider's fix, by its own age
    private long placeAt;
    private float placeAcc = -1;
    /** Here, as it is known now; null: nothing heard since the screen came on. */
    Parked placeHere() {
        if (placeAt == 0) return null;
        Parked p = new Parked();
        p.at = System.currentTimeMillis(); p.fixAt = Math.min(p.at, placeAt); p.lat = day.lat; p.lon = day.lon; p.acc = placeAcc;
        return p;
    }
    /** Worth offering to keep the car's place: the end of a real way, not at the home or the work. */
    boolean parkHere() {
        if (tripStart == 0 || tripKm < 1 || placeAt == 0) return false;
        for (String k : new String[]{"home", "work"}) { float[] at = Prefs.spot(this, k); if (at != null && Day.km(at[0], at[1], day.lat, day.lon) < 0.3) return false; }
        return true;
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            if (lastTickAt > 0 && now - lastTickAt > 10 * 60_000L) greetDue = true;
            lastTickAt = now;
            long up = android.os.SystemClock.elapsedRealtime();   // counts the sleep, and no change of the clock
            if (lastUpAt > 0 && up - lastUpAt > 10 * 60_000L) remind.started(now);
            lastUpAt = up;
            if (greetDue && HomeActivity.live != null && HomeActivity.resumed) HomeActivity.live.greet();
            adhan(now);
            restAndStop(now);
            guardKhatma();
            oneSound();
            wird.tick(now);
            askLimit(now);
            homeTick(now);
            glare(now);
            askCity(now);
            m.tick(now);
            journal(now);
            if (panel != null && HomeActivity.resumed) draw(now);
            strip(now);
            background(now);
            offerUpdate(now);
            watch.tick(now);
            remind.tick(now);
            remindCard(now);
            h.postDelayed(this, 1000);
        }
    };

    /** For the road's book: what is heard now. */
    private void journal(long now) {
        boolean kh = khatma.on && khatma.held() == null, lib = !kh && library.playing();
        journal.tick(now, m, kh ? "khatma" : lib ? "library" : sound.radioOn ? "radio" : "", kh ? khatma.surahName() : lib ? library.title() : "");
    }
    /** The running trip, for its summary: {start, km, ms}; null: none, or a guest has the car. */
    double[] tripSoFar() { return tripStart == 0 || Guest.on(this) ? null : new double[]{tripStart, tripKm, lastMoveAt - tripStart}; }
    // ---------------------------------------------------------------- what the panel shows
    private Scene scene;
    private final Watch watch = new Watch(this);
    boolean dusty(long now) { return scene.dustNow(now); }
    boolean nearAdhan(long now) { return day.bar(now) != null; }
    /** For the diagnosis: the weather's last answer (0: none yet), and asking for it again. */
    long weatherAt() { return scene.wxAt; }
    void askWeather() { wxTriedAt = 0; scene.wxAt = 0; }
    private void draw(long now) {
        day.ensure(now);
        Scene s = scene;
        s.now = now; s.light = themeDay(now);
        s.speed = m.speed(now); s.bearing = m.fresh(now) ? m.bearing : -1; s.moving = m.moving(now); s.limit = limitNow(); s.stoodAt = m.stoodAt;
        s.radar = now - NotiListener.radarAt < 20_000 ? NotiListener.radar : null;
        s.glare = now < glareUntil;
        s.restHours = now < restUntil ? (int) ((now - tripStart) / 3600_000L) : 0;
        s.mosqueKm = mosqueAhead(now);
        s.mosqueMin = mosqueMinutes(now);
        suggestLine(now);
        s.guest = Guest.on(this);
        s.trip = join(tripNow(), homeNow());
        s.home = homeBearing();
        s.nav = NotiListener.navigating(); s.navDist = NotiListener.navDist; s.navStep = NotiListener.navStep; s.navEta = NotiListener.navEta; s.navIcon = NotiListener.navIcon;
        // the riding (or travel) dhikr for a minute when a trip starts, else the hour's quote
        s.quote = now < duaUntil && duas.get(duaKind) != null ? duas.get(duaKind) : quotes.at(now);
        MediaController mc = s.media = NotiListener.session(this);
        s.mediaApp = mc == null ? "" : NotiListener.appName(this, mc.getPackageName());
        s.mediaTitle = mc == null ? "" : NotiListener.title(mc);
        s.mediaBy = mc == null ? "" : NotiListener.artist(mc);
        s.mediaOn = mc != null && NotiListener.playing(mc);
        s.paint(panel, drive);
        drawRadio();
    }

    boolean themeDay(long now) {
        String t = Prefs.theme(this);
        return t.equals("light") || (t.equals("auto") && !day.night(now));
    }

    /**
     * The owner heard the khatma go silent under a Bluetooth call or the phone's music and go on unheard, without
     * Android telling it (the screen's Bluetooth app takes no audio focus). So every second, while it plays:
     * a call (the audio mode, or a call's sound playing) or another app's media session that begins to play (YouTube,
     * «الجوال (بلوتوث)», a notification's sound …) pauses it, and it goes on by itself after 2 seconds of quiet (v26
     * stopped it for good on another sound: the owner wanted it back). A session already playing when the khatma
     * started does not count, until it stops and plays again; its button makes it go on over whatever plays.
     */
    private final java.util.Set<String> playingBefore = new java.util.HashSet<>();
    private boolean khatmaWasOn;
    private void guardKhatma() {
        if (!khatma.on) { khatmaWasOn = false; heldWhy = ""; return; }
        // busy, not only «playing»: YouTube loading mid-video for two seconds counted as quiet, the khatma went on and
        // took the sound, and YouTube stopped in the middle (the owner, after v131 let the trip start under YouTube)
        java.util.Set<String> now = NotiListener.busyPackages(this);
        if (!khatmaWasOn) { khatmaWasOn = true; playingBefore.clear(); playingBefore.addAll(now); quiet = 0; }
        playingBefore.retainAll(now);   // one that stopped playing counts again when it plays again
        String why = inCall() ? "مكالمة" : null;
        if (why == null) for (String pkg : now) if (!playingBefore.contains(pkg)) { why = NotiListener.appName(this, pkg) + " يعمل"; break; }
        if (why != null) {
            quiet = 0;
            if (khatma.held() == null) { khatma.hold("other"); Prefs.put(this, "k_err", why); Why.note(this, "khatma", "توقفت الختمة مؤقتًا", why.equals("مكالمة") ? "بدأت مكالمة" : "بدأ صوت من تطبيق آخر"); }
            if (!why.equals(heldWhy)) { heldWhy = why; drawRadio(); }
            return;
        }
        // still sound from another app (a session that says nothing, or between two videos): not quiet
        if (((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive()) { quiet = 0; return; }
        if (khatma.held() != null && !"focus".equals(khatma.held()) && ++quiet >= 4) {   // 4 seconds of quiet: it goes on
            heldWhy = "";
            khatma.resume();
            Why.note(this, "khatma", "عادت الختمة", "سكت الصوت الآخر");
        }
    }
    private int quiet;
    private String heldWhy = "";
    /**
     * Each other app's media session as it changes state, the last 20 (shown in the settings while the sound rules
     * were worked out with the owner, hidden since; kept for a next time). Version 95 paused whatever played before a newcomer, and YouTube
     * stopped a moment after it began, with nothing else playing: what turned up as «new» is to be seen here first.
     */
    static final java.util.LinkedList<String> soundSeen = new java.util.LinkedList<>();
    private final java.util.Map<String, Integer> soundState = new java.util.HashMap<>();
    private void oneSound() {
        long t = System.currentTimeMillis();
        java.util.Map<String, Integer> now = NotiListener.states(this);
        final int PLAY = android.media.session.PlaybackState.STATE_PLAYING;
        boolean btOn = Integer.valueOf(PLAY).equals(now.get("com.tw.bt")), started = false;
        String starter = null;
        for (java.util.Map.Entry<String, Integer> e : now.entrySet()) {
            Integer was = soundState.get(e.getKey());
            if (was == null || !was.equals(e.getValue())) log(e.getKey(), e.getValue());
            // YouTube (or another app) played again while the phone plays: the phone pauses, the newer one wins
            // (the owner's log, 20:02:59: YouTube on again over the phone, both heard)
            if (e.getValue() == PLAY && was != null && was != PLAY && !e.getKey().equals("com.tw.bt")) { started = true; starter = e.getKey(); }
            // the last to play: the phone's session only when it begins (it can stay «playing» after the phone stops)
            if (e.getValue() == PLAY && (!e.getKey().equals("com.tw.bt") || was == null || was != PLAY)) NotiListener.lastPlayer = e.getKey();
        }
        for (String k : soundState.keySet()) if (!now.containsKey(k)) log(k, -1);
        soundBefore.clear();
        for (java.util.Map.Entry<String, Integer> e : soundState.entrySet()) if (e.getValue() == PLAY && !e.getKey().equals("com.tw.bt")) soundBefore.add(e.getKey());
        soundState.clear();
        soundState.putAll(now);
        if (started && btOn && btDone) { NotiListener.pausePkg(this, "com.tw.bt"); NotiListener.lastPlayer = starter; return; }
        // the phone over Bluetooth playing for two seconds (a moment's «playing» is not taken): what else plays pauses,
        // once each time it starts. The screen's Bluetooth app takes no audio focus, so YouTube kept on over it.
        Integer bt = now.get("com.tw.bt");
        if (bt == null || bt != android.media.session.PlaybackState.STATE_PLAYING) { btSince = 0; btDone = false; return; }
        if (btSince == 0) { btSince = t; btBefore.clear(); btBefore.addAll(soundBefore); }
        if (!btDone && t - btSince >= 2000) {
            btDone = true;
            // only what was playing before the phone began: YouTube started after it is the newer one (the owner's
            // log, 20:22:12: YouTube began a second after the phone's session and was paused at once)
            for (String pkg : btBefore) NotiListener.pausePkg(this, pkg);
            NotiListener.lastPlayer = "com.tw.bt";
            if (sound.radioOn) sound.stopRadio();
        }
    }
    private long btSince;
    private final java.util.Set<String> btBefore = new java.util.HashSet<>(), soundBefore = new java.util.HashSet<>();
    private boolean btDone;
    private void log(String pkg, int st) {
        String[] names = {"بلا حالة", "متوقف", "متوقف مؤقتًا", "يعمل", "تقديم", "ترجيع", "تحميل", "خطأ", "يتصل", "السابق", "التالي", "التالي"};
        String s = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + "  \u2068" + NotiListener.appName(this, pkg) + "\u2069: "
                + (st < 0 ? "خرج من القائمة" : st < names.length ? names[st] : String.valueOf(st));
        synchronized (soundSeen) { soundSeen.addFirst(s); while (soundSeen.size() > 20) soundSeen.removeLast(); }
    }    /** The khatma's button while it waits: it goes on now, and what is playing now is let be. */
    private void khatmaGoOn() {
        playingBefore.addAll(NotiListener.playingPackages(this));
        heldWhy = "";
        khatma.resume();
    }
    private boolean inCall() {
        android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        int m = am.getMode();
        if (m == android.media.AudioManager.MODE_IN_CALL || m == android.media.AudioManager.MODE_IN_COMMUNICATION || m == android.media.AudioManager.MODE_RINGTONE) return true;
        try {   // a call's sound playing (isActive is hidden: if Android refuses it, this signal is skipped)
            java.lang.reflect.Method act = android.media.AudioPlaybackConfiguration.class.getMethod("isActive");
            for (android.media.AudioPlaybackConfiguration pc : am.getActivePlaybackConfigurations()) {
                int u = pc.getAudioAttributes().getUsage();
                if ((u == android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION || u == android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        && (Boolean) act.invoke(pc)) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** Another app plays, or is about to go on, or there is sound that is not ours. */
    private boolean othersPlay() {
        return !NotiListener.busyPackages(this).isEmpty() || ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive();
    }
    /** Every two hours of a trip, a minute's reminder to rest; the khatma pauses after 3 minutes still and goes on when moving. */
    private void restAndStop(long now) {
        boolean moving = m.moving(now);
        if (tripStart > 0) {
            int hours = (int) ((now - tripStart) / 3600_000L);
            if (hours >= 2 && hours % 2 == 0 && hours != restFor && moving) { restFor = hours; restUntil = now + 60_000; Why.note(this, "alert", "ظهر تنبيه الراحة", "مضت " + Ui.hours(hours) + " على بدء الرحلة"); }
        }
        // only a khatma that played while the car moved pauses after 3 minutes still: one started while parked plays on
        if (moving) {
            stillSince = 0;
            if (khatma.on) khatmaMoved = true;
            // moving again: on, unless something else plays now (YouTube started while parked is let be)
            if (khatmaPausedByStop) { khatmaPausedByStop = false; if (!library.on() && !othersPlay()) { khatma.start(); Why.note(this, "khatma", "استؤنفت الختمة", "تحركت السيارة"); } }
        } else if (m.lost(now)) {   // a tunnel is not a stop: the khatma goes on; a quarter of an hour of it is a covered car park
            stillSince = 0;
            if (khatma.on && khatmaMoved && now - m.fixAt > 15 * 60_000L) { khatma.stop(); khatmaPausedByStop = true; khatmaMoved = false; Why.note(this, "khatma", "توقفت الختمة", "انقطع الموقع ربع ساعة، كما في المواقف المغطاة"); }
        } else {
            if (stillSince == 0) stillSince = now;
            if (khatma.on && khatmaMoved && now - stillSince > 3 * 60_000L) { khatma.stop(); khatmaPausedByStop = true; khatmaMoved = false; Why.note(this, "khatma", "توقفت الختمة", "وقفت السيارة ٣ دقائق"); }
        }
    }

    private void drawRadio() {
        if (panel == null) return;
        panel.showLibrary(library.on());
        if (Guest.hidesSound(this)) panel.showKhatma("ختمة السيارة", "لا تعمل للضيف", false);
        else if (khatma.on && khatma.held() != null)   // waiting for a call or another sound to end
            panel.showKhatma("الختمة تنتظر", (heldWhy.isEmpty() ? "صوت آخر" : heldWhy) + "، اضغط لتكمل", true);
        else panel.showKhatma(khatma.on ? "إيقاف الختمة" : "ختمة السيارة", Ui.ar(khatma.percent()) + "٪، " + khatma.surahName()
                + (wird.end() != null ? " إلى " + Wird.place(khatma, wird.end()) : khatma.done() > 0 ? "، الختمة " + Ui.ar(khatma.done() + 1) : ""), khatma.on);
        Object[] fm = Prefs.radioSource(this).equals("fm") ? Net.fmHere(this, day.lat, day.lon) : null;
        panel.showRadio(sound.radioOn ? "إيقاف الإذاعة" : "إذاعة القرآن",
                fm != null ? "FM " + Ui.ar(String.format(java.util.Locale.US, "%.1f", ((Number) fm[1]).doubleValue())) : (sound.radioOn ? "" : "عبر الإنترنت"), sound.radioOn);
    }

    /** The adhan at the minute of each prayer, once. */
    private void adhan(long now) {
        day.ensure(now);
        int cur = day.current(now);
        if (cur < 0) return;
        String key = cur + "@" + day.at(cur);
        if (now - day.at(cur) < 60_000L && !key.equals(playedFor)) {
            playedFor = key;
            if (journal.on(now)) journal.event("prayer", day.name(cur, now), day.at(cur), day.at(cur));
            String how = Prefs.of(this).getString("adhan", "full");
            sound.playAdhan(how, Prefs.of(this).getFloat("adhan_vol", 1f));
            if (how.equals("silent")) Why.note(this, "adhan", "لم يُسمع الأذان", "اخترت «بلا صوت» في الإعدادات"); else Why.note(this, "adhan", "أُذّن في السيارة", "دخل وقت " + day.name(cur, now));
        }
    }

    /** The temperature every 30 minutes or after 10 km, the FM table daily, the update check every 6 hours. */
    private void background(long now) {
        if (!Net.online(this)) {
            if (now - scene.wxAt > 60 * 60_000L && m.fixAt > 0) Why.note(this, "weather", "لم يُحدَّث الطقس", "لا إنترنت في الشاشة");
            return;
        }
        boolean moved = Day.km(wxLat, wxLon, day.lat, day.lon) > 10;
        if ((now - scene.wxAt > 30 * 60_000L || moved) && now - wxTriedAt > 3 * 60_000L) {   // its age counts from the last answer, not from the last question
            wxTriedAt = now;
            final double la = day.lat, lo = day.lon;
            new Thread(() -> {
                double[] r = Net.weather(la, lo);
                if (r != null) h.post(() -> { scene.wx = r; scene.wxAt = System.currentTimeMillis(); wxLat = la; wxLon = lo; });
                else Why.note(this, "weather", "لم يُحدَّث الطقس", "لم يصل رد من خدمة الطقس");
                double d = Net.dust(la, lo);
                if (d >= 0) h.post(() -> { scene.dust = d; scene.dustAt = System.currentTimeMillis(); });
            }).start();
        }
        if (now - fmAt > 24 * 3600_000L) { fmAt = now; new Thread(() -> Net.refreshFm(this)).start(); }
        if (now - updAt > 6 * 3600_000L && !DemoActivity.on) { updAt = now; new Thread(() -> Updater.check(this, false)).start(); }
    }

    // ---------------------------------------------------------------- GPS
    private long keptAt;
    private double keptLat = 999, keptLon = 999;
    /** The place kept on the screen: every 30 seconds, and where the car slows to a stop (the power may go at once). */
    private void keepPlace(boolean must) {
        long now = System.currentTimeMillis();
        if (!must && now - keptAt < 30_000 && !(m.kmh < 4 && Day.km(keptLat, keptLon, day.lat, day.lon) > 0.03)) return;
        keptAt = now; keptLat = day.lat; keptLon = day.lon;
        Prefs.of(this).edit().putFloat("lat", (float) day.lat).putFloat("lon", (float) day.lon).apply();
    }
    /** Before a page saves «here» as the home or the work: the place of this moment, if there has been one. */
    static void placeNow() { if (live != null && live.keptAt > 0) live.keepPlace(true); }
    private final LocationListener gps = new LocationListener() {
        @Override public void onLocationChanged(Location l) {
            day.lat = l.getLatitude(); day.lon = l.getLongitude();
            placeAt = System.currentTimeMillis() - Math.max(0, android.os.SystemClock.elapsedRealtime() - l.getElapsedRealtimeNanos() / 1_000_000L);
            placeAcc = l.hasAccuracy() ? l.getAccuracy() : -1;
            if (LocationManager.GPS_PROVIDER.equals(l.getProvider()) || l.hasSpeed()) {
                if (!m.heard(l, System.currentTimeMillis())) { keepPlace(false); return; }   // a fix without a speed says nothing of a car that was moving
                trip(l, System.currentTimeMillis());
                m.took(l, System.currentTimeMillis());
                if (placeAcc >= 0 && placeAcc <= 100) remind.at(day.lat, day.lon, m.kmh, System.currentTimeMillis());
            }
            keepPlace(false);
        }
        @Override public void onStatusChanged(String p, int s, Bundle b) { }
        @Override public void onProviderEnabled(String p) { }
        @Override public void onProviderDisabled(String p) { }
    };
    /** A trip starts when the car moves (10 km/h) after 25 minutes or more without moving, with the screen on or off (the
     *  last move is kept on the screen, so a restart of the screen alone does not count as a stop). */
    private void trip(Location l, long now) {
        if (m.kmh >= 10) {
            if (lastMoveAt == 0) {   // the screen (re)started: a short stop goes on with the saved trip
                lastMoveAt = Prefs.of(this).getLong("last_move", 0);
                if (now - lastMoveAt < STOP_MS) {
                    tripStart = Prefs.of(this).getLong("trip_start", 0);
                    tripKm = Prefs.of(this).getFloat("trip_km", 0);
                    if (tripStart == 0) tripStart = now;   // a trip from before this version: counted from now
                    owed = Prefs.of(this).getInt("dua_owed", 0);
                    if (!Guest.skipsTrips(this)) journal.resume(tripStart, lastMoveAt, now, l.getLatitude(), l.getLongitude(), Guest.on(this));
                }
            }
            boolean leaving = now - lastMoveAt >= LEAVE_MS && fromHome(l);
            if (now - lastMoveAt >= STOP_MS) {
                boolean mine = !Guest.skipsTrips(this);
                if (mine) logTrip();
                tripStart = now; tripKm = 0; prevLat = 999; restFor = 0;
                if (mine) { Smart.tripStarts(this, l.getLatitude(), l.getLongitude(), now); journal.begin(now, l.getLatitude(), l.getLongitude(), Guest.on(this)); }
                suggest = Smart.on(this, "predict", true) && !Guest.on(this) ? Smart.predict(this, l.getLatitude(), l.getLongitude(), now) : null;
                suggestUntil = suggest == null ? 0 : now + 45_000;
                way.began(l.getLatitude(), l.getLongitude(), now);
                if (suggest != null) way.toward((Double) suggest[1], (Double) suggest[2], now);
                if (suggest != null) Why.note(this, "guess", "اقتُرحت وجهة", "رحلاتك السابقة من هذا المكان في مثل هذا الوقت");
                else if (Smart.on(this, "predict", true)) Why.note(this, "guess", "لم تُقترح وجهة", "لا نمط واضح في الرحلات من هذا المكان");
                remind.trip(now);
                owe(RIDE);
            }
            if (leaving) owe(owed | LEAVE);
            if (owed != 0 && Math.round(m.kmh) >= DUA_KMH) duas(now);
            lastMoveAt = now;
            journal.moved(now);
        }
        if (m.kmh >= 3 && prevLat < 90) { double d = Day.km(prevLat, prevLon, l.getLatitude(), l.getLongitude()); tripKm += d; Odo.add(d); }
        journal.fix(l, tripKm);
        arrivedHome(l, now);
        travelTick(l, now);
        prevLat = l.getLatitude(); prevLon = l.getLongitude();
        // kept on the screen every 30 seconds, so a restart of the screen goes on with the same trip
        if (tripStart > 0 && now - savedMoveAt > 30_000) {
            savedMoveAt = now;
            Prefs.of(this).edit().putLong("last_move", lastMoveAt).putLong("trip_start", tripStart).putFloat("trip_km", (float) tripKm).apply();
            journal.save(lastMoveAt, tripKm);
            Odo.keep(this);
        }
    }

    /** The du'as of setting out wait for this speed (the owner): the GPS, just switched on, can take a car at rest for one that
     *  moves. Until then they are owed, over a restart of the screen too: a false move does not use them up. */
    private static final int DUA_KMH = 20, RIDE = 1, LEAVE = 2;
    private int owed;
    private void owe(int what) { if (owed != what) Prefs.of(this).edit().putInt("dua_owed", owed = what).apply(); }
    /** First the du'a for leaving the home, then the riding dhikr if a trip started, then the khatma. */
    private void duas(long now) {
        final boolean trip = (owed & RIDE) != 0, leaving = (owed & LEAVE) != 0;
        owe(0);
        duaUntil = now + 60_000;
        duaKind = leaving ? "leave" : "riding";   // the travel du'a has its own moment: travelTick
        if (leaving) h.postDelayed(() -> leave(trip), 1500); else h.postDelayed(this::ride, 1500);
        if (trip) khatmaAfter(leaving ? 42_000 : 20_000);
    }
    private void khatmaAfter(long wait) {
        if (Prefs.of(this).getBoolean("khatma_auto", true) && !Guest.hidesSound(this) && !khatma.on && !sound.radioOn) {
            h.postDelayed(() -> {   // after the dhikr, and only if nothing else is playing
                if (khatma.on || Guest.hidesSound(this)) return;
                if (!sound.radioOn && !library.on() && !othersPlay()) { khatma.start(); Why.note(this, "khatma", "بدأت الختمة", "بدأت رحلة ولا صوت آخر يعمل"); }   // YouTube loading counts as playing
                else Why.note(this, "khatma", "لم تبدأ الختمة", "صوت آخر يعمل");
            }, wait);
        }
    }

    /** Leaving the home: moving again after 5 minutes or more at it, so a short stay counts too (a trip needs 25). */
    private static final long LEAVE_MS = 5 * 60_000L;
    /** Is the car at the saved home (200 m), or was it when last heard of: the first fix can come when it is already on its way? */
    private boolean fromHome(Location l) {
        android.content.SharedPreferences p = Prefs.of(this);
        float[] at = Prefs.spot(this, "home");
        return at != null && (Day.km(at[0], at[1], l.getLatitude(), l.getLongitude()) <= 0.2
                || Day.km(at[0], at[1], p.getFloat("lat", 999), p.getFloat("lon", 999)) <= 0.2);   // «lat» is still a fix before this one
    }
    private void ride() {
        duaKind = "riding";
        saidDua("ذكر الركوب", "بلغت السرعة ٢٠ كم/س بعد وقوف ٢٥ دقيقة أو أكثر");
        if (Prefs.of(this).getBoolean("dua_sound", true)) sound.playDua("riding", Prefs.of(this).getFloat("adhan_vol", 1f));
    }
    /** As long as it is heard (the app's recording or the owner's); not heard (sound off, the adhan on), a silent card for 13 seconds (8 while guiding). */
    private boolean rideNext;
    /** For «لماذا حدث هذا؟»: a du'a began by itself, heard or only written. */
    private void saidDua(String name, String why) {
        boolean heard = Prefs.of(this).getBoolean("dua_sound", true);
        Why.note(this, "dua", (heard ? "بدأ " : "كُتب ") + name + (heard ? "" : " بلا صوت"), why + (heard ? "" : "، والصوت متوقف في الإعدادات"));
    }
    private void leave(boolean trip) {
        saidDua("دعاء الخروج من المنزل", "خرجت السيارة من عند البيت بعد وقوف ٥ دقائق أو أكثر، وبلغت السرعة ٢٠ كم/س");
        sound.stopDua();
        rideNext = false;
        if (Prefs.of(this).getBoolean("dua_sound", true) && sound.playDua("leave", Prefs.of(this).getFloat("adhan_vol", 1f))) rideNext = trip;
        else {
            int most = NotiListener.navigating() ? 8000 : 13_000;
            boolean seen = duaCard("leave", most);
            if (trip) h.postDelayed(this::ride, seen ? most + 800 : 0);
        }
    }

    /** «رحلاتي»: the trip that ended is closed in the book (Journal), or dropped there under 300 m. */
    private void logTrip() { journal.end(lastMoveAt, tripKm); }

    /** «جرّب» in the settings. */
    /**
     * Home again: a trip of 2 km or more that comes within 150 m of the saved home plays the du'a for entering the
     * home and shows it for a minute, once a trip (kept on the screen, so a restart at home does not play it again).
     */
    /**
     * Home again: near the saved home (150 m: the GPS can be 70 to 80 m off) the du'a for entering the home waits for
     * the car to stop: its speed under 3 km/h for 3 seconds (or no fix for 5, as when the GPS goes quiet in a car
     * standing still), while still within 250 m. Driving on past the home cancels the wait. Once a trip of 2 km or more.
     */
    private boolean homeNear;
    private long homeStillSince;
    private void arrivedHome(Location l, long now) {
        float[] at = Prefs.spot(this, "home");
        if (at == null || tripStart == 0 || tripKm < 2 || duas.get("home") == null) { homeNear = false; return; }
        if (Prefs.of(this).getLong("home_done", 0) == tripStart) return;
        double k = Day.km(at[0], at[1], l.getLatitude(), l.getLongitude());
        if (!homeNear) { if (k <= 0.15) { homeNear = true; homeStillSince = 0; } return; }
        if (k > 0.25) homeNear = false;   // drove on past the home
    }
    /** Each second: near home, has the car stopped? */
    private void homeTick(long now) {
        if (duaUp.equals("home") && DuaCard.up() && now - m.fixAt < 3000 && m.kmh >= 4 && now - duaUntil < 0) DuaCard.drop();   // moving again at home (into the garage): the screen is needed
        if (!homeNear) return;
        // heard standing; or, this near the home, lost while creeping in: its own garage
        boolean still = m.standing(now) || (m.lost(now) && m.kmh < 20 && now - m.fixAt > 15_000);
        if (!still) { homeStillSince = 0; return; }
        if (homeStillSince == 0) { homeStillSince = now; return; }
        if (now - homeStillSince < 3000) return;
        homeNear = false;
        if (Prefs.of(this).getLong("home_done", 0) == tripStart) return;
        Prefs.of(this).edit().putLong("home_done", tripStart).apply();
        duaKind = "home";
        saidDua("دعاء دخول المنزل", "وقفت السيارة عند البيت بعد رحلة");
        duaUntil = now + 60_000;
        if (Prefs.of(this).getBoolean("dua_sound", true)) sound.playDua("home", Prefs.of(this).getFloat("adhan_vol", 1f));
    }
    /** The words on a large card while they are heard. A guidance running: eight seconds only, the way must not stay covered. */
    private String duaUp = "";
    private Hush hush;
    /** A touch or the wheel's «next» or «previous»: the adhan goes at once, or the du'a and its card go at once, and the dhikr that waited after it does not begin. */
    void quiet(String why) {
        if (sound == null) return;
        if (sound.adhanOn()) { Why.note(this, "adhan", "أُوقف الأذان", why); sound.hushAdhan(); }
        if (!sound.duaOn() && !DuaCard.dua()) return;
        if (sound.duaOn()) Why.note(this, "dua", "أُوقف الذكر", why);
        rideNext = false;
        sound.stopDua();
        DuaCard.close();
    }
    private void duaCard(String which) {
        if (which != null) { duaCard(which, NotiListener.navigating() ? 8000 : 0); return; }
        if (!duaUp.isEmpty()) DuaCard.end();
        if (rideNext) { rideNext = false; h.postDelayed(this::ride, 3300); }
    }
    private boolean duaCard(String which, long most) {
        String[] d = duas.get(which);
        if (d == null) return false;
        duaUp = which;
        android.view.ViewGroup host = HomeActivity.live != null && HomeActivity.resumed ? HomeActivity.live.page() : SettingsActivity.front;
        if (host == null && Updater.installing()) return false;
        return DuaCard.show(this, d, themeDay(System.currentTimeMillis()), host, most);
    }
    /**
     * A version waits: Android's own window asks for it, at once and alone (the owner: a card of ours before it was one
     * step more, and that window cannot be restyled by an app). Only not under a card, which would take its taps.
     */
    private void offerUpdate(long now) {
        if (DemoActivity.on || Updater.waiting == 0 || Updater.offered || DuaCard.up() || CityCard.up() || Updater.installing()) return;
        Updater.offered = true;
        Updater.go(this);
    }
    void testDua(String which) {
        if (which.equals("leave")) leave(false);
        else sound.playDua(which, Prefs.of(this).getFloat("adhan_vol", 1f));
    }

    /**
     * The travel du'a, once a journey: when the car, moving, gets 40 km from the saved home. It is not said again (the
     * owner heard it at every start while away) until the car has come back within 40 km of the home and gone out again:
     * a new journey. Kept on the screen, so turning the car off and on while away changes nothing. A screen that is
     * already away when this version arrives is taken as travelling, without the du'a.
     */
    private void travelTick(Location l, long now) {
        float[] at = Prefs.spot(this, "home");
        if (at == null) { if (m.kmh >= 10) Why.note(this, "travel", "لم يبدأ دعاء السفر", "لم تحفظ موقع البيت"); return; }
        boolean far = Day.km(at[0], at[1], l.getLatitude(), l.getLongitude()) >= 40;
        android.content.SharedPreferences pr = Prefs.of(this);
        if (!pr.contains("travelling")) { pr.edit().putBoolean("travelling", far).apply(); return; }
        if (far == pr.getBoolean("travelling", false)) {
            if (m.kmh >= 10) Why.note(this, "travel", "لم يبدأ دعاء السفر", far ? "سُمع من قبل في هذه السفرة" : "لم تبتعد السيارة ٤٠ كم عن البيت");
            return;
        }
        pr.edit().putBoolean("travelling", far).apply();
        if (!far || m.kmh < 10 || duas.get("travel") == null) return;
        duaKind = "travel";
        saidDua("دعاء السفر", "ابتعدت السيارة ٤٠ كم عن البيت");
        duaUntil = now + 60_000;
        if (pr.getBoolean("dua_sound", true)) sound.playDua("travel", pr.getFloat("adhan_vol", 1f));
    }

    void startLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        try {
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                if (!lm.getAllProviders().contains(p)) continue;
                lm.requestLocationUpdates(p, p.equals(LocationManager.GPS_PROVIDER) ? 1000 : 60_000, 0, gps, Looper.getMainLooper());
                Location last = lm.getLastKnownLocation(p);
                if (last != null) gps.onLocationChanged(last);
            }
        } catch (SecurityException ignored) { }
    }

    // ---------------------------------------------------------------- the buttons
    /** The app last opened from the home screen (the strip shows over the navigation app only). */
    static volatile String front = "";
    private void launch(Intent i) {
        front = i.getPackage() != null ? i.getPackage() : i.getComponent() != null ? i.getComponent().getPackageName() : "";
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { Toast.makeText(this, "لم يُفتح", Toast.LENGTH_SHORT).show(); }
    }
    private void launchPkg(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) Toast.makeText(this, "التطبيق غير مثبّت", Toast.LENGTH_SHORT).show(); else launch(i);
    }
    @Override public void youtube() { launchPkg("com.google.android.youtube"); }
    /** The screen's own «بلوتوث» app (com.tw.bt: calls, the phone's music); Android's Bluetooth settings if it is missing. */
    @Override public void bluetooth() {
        String bt = Device.btApp(this);   // this screen's own, or the one chosen in the settings
        Intent i = bt.isEmpty() ? null : getPackageManager().getLaunchIntentForPackage(bt);
        launch(i != null ? i : new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }
    @Override public void settings() { launch(new Intent(this, SettingsActivity.class)); }
    @Override public void clock() { if (HomeActivity.live != null) HomeActivity.live.showClock(); }
    @Override public void prayer() { if (HomeActivity.live != null) HomeActivity.live.showFull("prayer"); }
    @Override public void hub() { launch(new Intent(this, HubActivity.class)); }
    @Override public void apps() { launch(new Intent(this, AppsActivity.class)); }
    /** «البيت» / «العمل»: the place saved in the settings, in the chosen navigation app. */
    void goPlace(String key, String label) {
        if (Guest.on(this) && !key.equals("ahead")) { launch(new Intent(this, GuestActivity.class)); return; }   // in the home's place stands the lock
        float[] at = Prefs.spot(this, key);
        if (at == null) { Toast.makeText(this, "احفظ موقع " + label + " من الإعدادات أولًا", Toast.LENGTH_LONG).show(); return; }
        goTo(at[0], at[1], label);
    }
    /** A point, in the chosen navigation app: the home, the work, a place of the owner's, the guessed destination. */
    /** Searched by its name in the navigation app (the passenger's words, once the driver agreed). */
    void goToName(String name) {
        Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Prefs.nav(this).equals("com.waze") ? "https://waze.com/ul?q=" + android.net.Uri.encode(name) + "&navigate=yes" : "geo:0,0?q=" + android.net.Uri.encode(name)));
        front = Prefs.nav(this);
        if (!front.isEmpty()) { i.setPackage(front); if (i.resolveActivity(getPackageManager()) == null) i.setPackage(null); }
        launch(i);
    }
    /** The call to prayer, a du'a or a call is not cut by a phone: why not now, or null. */
    String busyVoice() {
        if (sound.praying()) return "الأذان أو الدعاء يُسمع الآن";
        return ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).getMode() != android.media.AudioManager.MODE_NORMAL ? "مكالمة جارية" : null;
    }
    void goTo(double la, double lo, String label) {
        way.toward(la, lo, System.currentTimeMillis());
        String nav = Prefs.nav(this);
        front = nav;
        Intent i;
        if (nav.equals("com.waze")) i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://waze.com/ul?ll=" + la + "," + lo + "&navigate=yes"));
        else if (nav.equals("com.google.android.apps.maps")) i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=" + la + "," + lo));
        else i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:" + la + "," + lo + "?q=" + la + "," + lo));
        if (!nav.isEmpty()) i.setPackage(nav);
        if (!nav.isEmpty() && i.resolveActivity(getPackageManager()) == null) {   // the chosen app takes no place from another app
            launchPkg(nav);
            Toast.makeText(this, "اختر " + label + " في " + Prefs.navName(this, nav), Toast.LENGTH_LONG).show();
            return;
        }
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { launch(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:" + la + "," + lo + "?q=" + la + "," + lo))); }
    }
    /**
     * Around each adhan (the bar's time: 30 minutes before to 20 after) while moving, the nearest mosque ahead of the car
     * from the app's own list (Mosques), every 5 seconds: «٣ كم» beside the mosque's symbol, which then leads to it.
     * Kept 20 seconds when it falls out of view for a moment; otherwise the button searches around as before.
     */
    private Mosques mosques;
    private double[] ahead;
    private long aheadAt, aheadAskedAt;
    private String mosqueAhead(long now) {
        if (day.bar(now) == null || !m.moving(now)) { ahead = null; return null; }
        if (now - aheadAskedAt >= 5000) {
            aheadAskedAt = now;
            if (mosques == null) mosques = new Mosques(this);
            double[] a = mosques.ahead(day.lat, day.lon, m.bearing);
            if (a != null) { ahead = a; aheadAt = now; }
        }
        if (ahead == null || now - aheadAt > 20_000) { ahead = null; return null; }
        double k = Day.km(day.lat, day.lon, mosques.lat((int) ahead[0]), mosques.lon((int) ahead[0]));
        return Ui.ar(String.format(java.util.Locale.US, k < 10 ? "%.1f" : "%.0f", k)) + " كم";
    }

    /** «أقرب مسجد»: a search for mosques around the car in the navigation app (Google Maps if it is there). */
    void mosque() {
        boolean jumua = jumuaTime(System.currentTimeMillis());
        // the one ahead: straight to it; before the Friday prayer only when it is a «جامع» by its name
        if (ahead != null && mosques != null && (!jumua || mosques.name((int) ahead[0]).contains("جامع"))) {
            int i = (int) ahead[0];
            float la = (float) mosques.lat(i), lo = (float) mosques.lon(i);
            Prefs.of(this).edit().putFloat("ahead_lat", la).putFloat("ahead_lon", lo).apply();
            goPlace("ahead", "المسجد");
            return;
        }
        if (jumua) searchNearby("جامع", "أقرب جامع"); else searchNearby("مسجد", "أقرب مسجد");
    }
    /** Friday from 10 in the morning until an hour after the Dhuhr adhan: the owner is on the way to the Friday prayer, held in a «جامع». */
    private boolean jumuaTime(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        if (c.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY || c.get(Calendar.HOUR_OF_DAY) < 10) return false;
        day.ensure(now);
        return now < day.at(PrayerMath.DHUHR) + 3600_000L;
    }
    /**
     * A search around the car in the navigation app chosen in the settings (Hudhud for the owner), not Google Maps: Waze
     * by its link, any other by a «geo:» search sent to that app alone. An app that takes no such search is opened as it
     * is, with a word to search in it; Google Maps only when no navigation app is chosen.
     */
    void searchNearby(String what, String label) {
        String q = android.net.Uri.encode(what), nav = Prefs.nav(this);
        Intent i;
        if (nav.equals("com.waze")) i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://waze.com/ul?q=" + q));
        else i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:" + day.lat + "," + day.lon + "?q=" + q));
        if (nav.isEmpty()) { if (Prefs.installed(this, "com.google.android.apps.maps")) i.setPackage("com.google.android.apps.maps"); launch(i); return; }
        i.setPackage(nav);
        if (i.resolveActivity(getPackageManager()) != null) { launch(i); return; }
        launchPkg(nav);   // it takes no search from another app
        Toast.makeText(this, "ابحث عن «" + what + "» في " + Prefs.navName(this, nav), Toast.LENGTH_LONG).show();
    }
    /** For the full-screen gauge: {km/h or -1 without a recent fix, bearing or -1, qibla}. */
    float[] driveNow() {
        long now = System.currentTimeMillis();
        return new float[]{m.speed(now), m.fresh(now) ? m.bearing : -1, day.qibla(), limitNow()};
    }
    /** The speed limit to show: the last one found, for 8 seconds and 150 m (a moment off the road's line keeps it); else 0. */
    int limitNow() {
        long now = System.currentTimeMillis();
        if (!Prefs.of(this).getBoolean("limit_on", true) || limit <= 0 || now - limitAt > 8_000 || limitLat > 90) return 0;
        return Day.km(limitLat, limitLon, day.lat, day.lon) < 0.15 ? limit : 0;
    }
    /** Once a second while moving: the road's limit from the app's own map (LimitMap), no server asked. */
    private LimitMap limits;
    private void askLimit(long now) {
        if (!Prefs.of(this).getBoolean("limit_on", true) || !m.fresh(now) || m.kmh < 15) return;
        if (limits == null) limits = new LimitMap(this);
        int v = limits.at(day.lat, day.lon, m.bearing);
        if (v > 0) { limit = v; limitAt = now; limitLat = day.lat; limitLon = day.lon; }
    }
    static String join(String a, String b) { return a.isEmpty() ? b : b.isEmpty() ? a : a + "  ·  " + b; }

    /** «🏠 ٣٤ كم» (the house sign, not the word) in a straight line, when the home is saved and the car more than 300 m from it. */
    String homeNow() {
        float[] at = Prefs.spot(this, "home");
        if (at == null || day.lat == 0) return "";
        double k = Day.km(day.lat, day.lon, at[0], at[1]);
        if (k < 0.3) return "";
        return "🏠 " + Ui.ar(String.format(java.util.Locale.US, k < 10 ? "%.1f" : "%.0f", k)) + " كم";
    }
    /** The bearing to the home from north, or -1 (not saved, or at home). */
    float homeBearing() {
        float[] at = Prefs.spot(this, "home");
        if (at == null || day.lat == 0 || Day.km(day.lat, day.lon, at[0], at[1]) < 0.3) return -1;
        return Day.bearing(day.lat, day.lon, at[0], at[1]);
    }

    /**
     * The sun in the driver's eyes: under 30° (the visor no longer covers it) and within 45° of the way the car goes,
     * a line for 20 seconds, then not for 20 minutes. It was 15° and 25°, which in Dammam in November meant only the
     * last hour before Maghrib: at 3 in the afternoon the sun is 20° up in the south-west (234°), 36° off a car heading
     * west, and the owner had it in his eyes without a word from the screen.
     */
    private long glareUntil, glareAt;
    private void glare(long now) {
        if (!m.fresh(now) || m.kmh < 20 || m.bearing < 0 || now - glareAt < 20 * 60_000L) return;
        double[] sn = Day.sun(day.lat, day.lon, now);
        double diff = Math.abs(((sn[1] - m.bearing) % 360 + 540) % 360 - 180);
        if (sn[0] > 0 && sn[0] < 30 && diff < 45) { glareAt = now; glareUntil = now + 20_000; Why.note(this, "alert", "ظهر تنبيه الشمس", "الشمس منخفضة في جهة السير"); }
    }

    /**
     * «مرحبًا بك في الخبر»: the city from the app's own list (Cities: GeoNames, offline, no server shared by all the
     * app's users) every 30 seconds while moving; a new name found twice in a row is the new city, and is welcomed
     * unless it was welcomed in the last three hours (the edges of Dammam, Khobar and Dhahran touch, and the daily
     * drive between them welcomed the owner each time). The home screen not in front (the navigation, YouTube …): the
     * card shows over that app (CityCard) when Android allows it; else it waits, and shows when the home screen comes
     * back within 20 minutes with the car still in that city.
     */
    static volatile String welcomeCity = "";
    static volatile long welcomeAt;
    /** The welcome that waited, once, for the home screen. */
    String takeWelcome() {
        String c = welcomeCity;
        if (c.isEmpty() || System.currentTimeMillis() - welcomeAt > 20 * 60_000L || !c.equals(Prefs.of(this).getString("city", ""))) { welcomeCity = ""; return null; }
        welcomeCity = "";
        return c;
    }
    private String cityPending = "";
    private long cityAskedAt;
    private Cities cities;
    private void askCity(long now) {
        if (!m.moving(now) || now - cityAskedAt < 30_000) return;
        cityAskedAt = now;
        if (cities == null) cities = new Cities(this);
        String at = cities.at(day.lat, day.lon);
        heardCity(at);
        if (at.isEmpty() || at.equals(Prefs.of(this).getString("city", ""))) journal.city(at, now);   // not yet sure of a new one: the last goes on
    }
    private void heardCity(String c) {
        String cur = Prefs.of(this).getString("city", "");
        if (c.isEmpty() || c.equals(cur)) { cityPending = ""; return; }
        if (!c.equals(cityPending)) { cityPending = c; return; }
        cityPending = "";
        Prefs.put(this, "city", c);
        long last = Prefs.of(this).getLong("welcomed_" + c, 0), now = System.currentTimeMillis();
        if (cur.isEmpty()) return;   // the first city ever is not «new»
        if (now - last < 3 * 3600_000L) { Why.note(this, "city", "لم يظهر ترحيب المدينة", "رُحّب بها في آخر ٣ ساعات"); return; }
        Why.note(this, "city", "ظهر ترحيب المدينة", "دخلت السيارة مدينة أخرى");
        Prefs.of(this).edit().putLong("welcomed_" + c, now).apply();
        if (HomeActivity.live != null && HomeActivity.resumed) { welcomeCity = ""; HomeActivity.live.welcome(c); }
        else if (!Updater.installing() && !DuaCard.up() && CityCard.show(this, c, themeDay(now))) welcomeCity = "";   // over the app in front
        else { welcomeCity = c; welcomeAt = now; }
    }

    /** The trip line: «📄 ١٢٫٤ كم، ٣٥ دقيقة» (a report sheet, not the word), or empty before the first trip. */
    String tripNow() {
        if (tripStart == 0 || Guest.on(this)) return "";
        return "📄 " + Ui.ar(String.format(java.util.Locale.US, tripKm < 10 ? "%.1f" : "%.0f", tripKm))
                + " كم، " + Ui.remaining((System.currentTimeMillis() - tripStart) / 1000);
    }
    /** For the full-screen quote: the hour's quote, or one some hours later («التالي»). */
    String[] quoteNow(int hoursAhead) { return quotes.at(System.currentTimeMillis() + hoursAhead * 3600_000L); }
    boolean dayNow() { return panel != null ? panel.isDay() : themeDay(System.currentTimeMillis()); }

    /** The speed card opens the chosen navigation app. */
    void openNav() {
        String nav = Prefs.nav(this);
        if (nav.isEmpty()) Toast.makeText(this, "لا يوجد تطبيق ملاحة؛ اختره من الإعدادات", Toast.LENGTH_LONG).show(); else launchPkg(nav);
    }
    @Override public void openMusic() {
        if (!NotiListener.allowed(this)) { launch(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); return; }
        MediaController mc = NotiListener.session(this);
        if (mc != null && mc.getSessionActivity() != null) { try { mc.getSessionActivity().send(); return; } catch (Exception ignored) { } }
        if (mc != null) { launchPkg(mc.getPackageName()); return; }
        String last = Prefs.of(this).getString("last_audio", "com.google.android.youtube");
        launchPkg(last);
    }
    /** The headphones: the audio library. */
    @Override public void library() { launch(new Intent(this, LibraryActivity.class)); }
    Listen libraryPlayer() { return library; }
    /** A surah from the library, now: the khatma (which keeps its place) and the radio stop. */
    void listen(String id, String name, String server, int s, String surah) {
        quietForLibrary();
        library.play(id, name, server, s, surah);
    }
    /** The khatma for a time chosen, or for the way (0). */
    void khatmaFor(long room) {
        if (Guest.hidesSound(this)) return;
        if (!khatma.on) khatma();
        else if (khatma.held() != null) khatmaGoOn();
        wird.begin(room);
    }
    /** The library's «تابع»: the last surah from the second it stopped. */
    void listenOn() { quietForLibrary(); library.resumeLast(); }
    /** A podcast's episode, now (the khatma keeps its place, the radio stops). */
    void listenEpisode(String id, String show, String url, String title) { quietForLibrary(); library.playEpisode(id, show, url, title, 0); }
    /**
     * The wheel's «next» (+1) or «previous» (-1) while the library plays: an episode, the show's next or previous one
     * (across its parts); a surah, the next or previous surah the same reciter has. At either end it stays.
     */
    void libraryStep(int dir) {
        Listen l = library;
        if (l.passing()) l.lend();
        if (l.episode()) {
            String id = l.rid.substring(4);
            org.json.JSONArray shows = PodcastActivity.load(this);
            for (int i = 0; i < shows.length(); i++) {
                java.util.List<org.json.JSONObject> all = new java.util.ArrayList<>();
                org.json.JSONArray parts = shows.optJSONObject(i).optJSONArray("parts");
                for (int p = 0; parts != null && p < parts.length(); p++) {
                    org.json.JSONArray eps = parts.optJSONObject(p).optJSONArray("episodes");
                    for (int k = 0; eps != null && k < eps.length(); k++) all.add(eps.optJSONObject(k));
                }
                for (int k = 0; k < all.size(); k++) {
                    if (!all.get(k).optString("id").equals(id)) continue;
                    int to = k + dir;
                    if (to < 0 || to >= all.size()) { Toast.makeText(this, dir > 0 ? "هذه آخر حلقة" : "هذه أول حلقة", Toast.LENGTH_SHORT).show(); return; }
                    org.json.JSONObject e = all.get(to);
                    listenEpisode(e.optString("id"), shows.optJSONObject(i).optString("name"), e.optString("url"), e.optString("title"));
                    return;
                }
            }
            return;
        }
        org.json.JSONObject r = null;
        for (int i = 0; i < khatma.reciters().length(); i++) if (khatma.reciters().optJSONObject(i).optString("id").equals(l.rid)) r = khatma.reciters().optJSONObject(i);
        if (r == null) return;
        int s = l.num + dir;
        while (s >= 1 && s <= 114 && !Khatma.has(r, s)) s += dir;   // a reciter without every surah: the next he has
        if (s < 1 || s > 114) return;
        org.json.JSONObject su = khatma.surahs().optJSONObject(s - 1);
        listen(r.optString("id"), r.optString("name"), r.optString("server"), s, su == null ? "" : su.optString("name"));
    }
    /** The khatma's media session off while the library holds the wheel's buttons, on again after (it is not playing then). */
    void khatmaKeys(boolean on) { khatma.keys(on); }
    private void quietForLibrary() {
        if (khatma.on) { khatma.stop(); khatmaPausedByStop = false; }
        sound.stopRadio();
    }

    @Override public void khatma() {
        if (Guest.hidesSound(this)) return;   // its place is the owner's: neither shown nor moved
        if (khatma.on && khatma.held() != null) { khatmaGoOn(); return; }
        if (khatma.on) { wird.off(); khatma.stop(); khatmaPausedByStop = false; return; }
        sound.stopRadio();
        library.stop();
        khatmaMoved = false;
        khatma.start();
    }
    /** The nearest stations (the rest reminder). */
    /** The navigation arrow beside the destinations: the chosen navigation app, on its guidance if one runs. */
    void navApp() {
        if (NotiListener.navigating()) { front = NotiListener.navPkg; NotiListener.openNav(this); return; }
        String nav = Prefs.nav(this);
        if (nav.isEmpty()) { Toast.makeText(this, "اختر تطبيق الملاحة من الإعدادات", Toast.LENGTH_LONG).show(); launch(new Intent(this, SettingsActivity.class)); return; }
        launchPkg(nav);
    }
    void station() { searchNearby("محطة وقود", "أقرب محطة"); }

    // ---------------------------------------------------------------- the five extras (Smart), each with its switch
    private Object[] suggest;   // the guessed destination {label, lat, lon}, for 45 seconds from the trip's start
    private long suggestUntil, nameAskedAt;
    private int nameIndex = -1;
    /** The gold line under the speed: «إلى العمل؟» when a trip starts, or, standing at a place of the owner's with no name, an offer to name it. */
    private void suggest(Shortcut.One o) { scene.suggest = o == null ? null : o.text; scene.suggestGo = o == null || o.go == null ? null : () -> { shortcut.taken(); o.go.run(); }; if (o != null) scene.suggestIcon = o.icon; }
    private void suggestLine(long now) {
        if (NotiListener.navigating()) { suggest(null); return; }   // a way is being followed: its room is the turn's
        if (suggest != null && now < suggestUntil) {
            final Object[] g = suggest;
            suggest(shortcut.pick(now, new Shortcut.One("guess", "إلى " + g[0] + "؟ اضغط لبدء المسار", Ui.Icon.NAVI, "", () -> { suggestUntil = 0; goTo((Double) g[1], (Double) g[2], (String) g[0]); }), null));
            return;
        }
        boolean still = m.standing(now);
        if (now - nameAskedAt > 10_000) {
            nameAskedAt = now;
            nameIndex = still && !Guest.on(this) && Smart.on(this, "places", true) ? Smart.toName(this, day.lat, day.lon) : -1;
        }
        final int i = nameIndex;
        suggest(shortcut.pick(now, null, i < 0 || !still ? null : new Shortcut.One("name", "تقف هنا كثيرًا: اضغط لتسميته وجهة", Ui.Icon.STAR, "مكان تتكرر زيارته بلا اسم", () -> { nameIndex = -1; if (HomeActivity.live != null) HomeActivity.live.namePlace(i); })));
    }

    /**
     * «هل ألحق الصلاة؟»: the minutes to the mosque ahead (the one beside the mosque's symbol) while moving: the road is
     * taken as a third longer than the straight line, at the car's speed (30 km/h at least). -1: none ahead.
     */
    private int mosqueMinutes(long now) {
        if (ahead == null || mosques == null || !m.moving(now)) return -1;
        double k = Day.km(day.lat, day.lon, mosques.lat((int) ahead[0]), mosques.lon((int) ahead[0]));
        return (int) Math.ceil(k * 1.3 / Math.max(m.kmh, 30) * 60);
    }

    /** Two fingers on the home screen: what plays stops, and what was stopped this way plays again. */
    private String pausedByTap = "";
    /** The app two fingers paused, played again by the next two fingers whatever else Android lists (version 100: the
     *  phone's Bluetooth session stays «playing» after the phone stops, so it was taken instead of YouTube). */
    private String tapPkg = "";
    void soundToggle() {
        MediaController mc = NotiListener.playingNotBt(this);
        if (mc == null) mc = NotiListener.session(this);
        String say;
        if (khatma.on) { khatma.stop(); khatmaPausedByStop = false; pausedByTap = "khatma"; say = "أُوقفت الختمة"; }
        else if (sound.radioOn) { sound.stopRadio(); pausedByTap = "radio"; say = "أُوقفت الإذاعة"; }
        else if (library.on()) { library.stop(); pausedByTap = "library"; say = "أُوقفت التلاوة"; }
        else if (mc != null && NotiListener.playing(mc)) { mc.getTransportControls().pause(); pausedByTap = "mc"; tapPkg = mc.getPackageName(); NotiListener.lastPlayer = tapPkg; say = "أُوقف الصوت"; }
        else if (pausedByTap.equals("khatma")) { khatma(); say = "الختمة"; }
        else if (pausedByTap.equals("radio")) { radio(); say = "الإذاعة"; }
        else if (pausedByTap.equals("library") && !Guest.hidesSound(this)) { listenOn(); say = "التلاوة"; }
        else if (pausedByTap.equals("mc") && NotiListener.of(this, tapPkg) != null) { NotiListener.resume(this, NotiListener.of(this, tapPkg)); say = "تشغيل"; }
        else if (mc != null) { NotiListener.resume(this, mc); say = "تشغيل"; }
        else if (pausedByTap.equals("mc")) { NotiListener.mediaKey(this, android.view.KeyEvent.KEYCODE_MEDIA_PLAY); say = "تشغيل"; }   // YouTube left Android's list when paused: the media key finds it
        else say = "لا صوت لتشغيله";
        Toast.makeText(this, say, Toast.LENGTH_SHORT).show();
    }
    void soundSkip(boolean next) {
        MediaController mc = NotiListener.session(this);
        if (mc == null) { Toast.makeText(this, "لا مقطع للتنقل", Toast.LENGTH_SHORT).show(); return; }
        if (next) mc.getTransportControls().skipToNext(); else mc.getTransportControls().skipToPrevious();
        Toast.makeText(this, next ? "التالي" : "السابق", Toast.LENGTH_SHORT).show();
    }
    private boolean soundPlaying() {
        MediaController mc = NotiListener.session(this);
        return khatma.on || sound.radioOn || library.on() || (mc != null && NotiListener.playing(mc));
    }

    /** The strip over the navigation app: while that app is the one opened from here and the home screen is not in front. */
    private Strip strip;
    private void strip(long now) {
        boolean may = Smart.on(this, "strip", false) && android.provider.Settings.canDrawOverlays(this) && !HomeActivity.resumed && !Updater.installing()
                && !front.equals(getPackageName());
        boolean inNav = !front.isEmpty() && (front.equals(Prefs.nav(this)) || front.equals(NotiListener.navPkg));
        // another app in front (opened from the home screen) while a guidance runs: the next step across the top
        boolean step = !inNav && !front.isEmpty() && NotiListener.navigating() && (NotiListener.navDist.length() + NotiListener.navStep.length() > 0);
        if (!may || !(inNav || step)) { if (strip != null) strip.show(false); return; }
        if (strip == null) strip = new Strip(this, () -> { front = ""; launch(new Intent(this, HomeActivity.class)); front = ""; },
                () -> NotiListener.openNav(this), this::soundToggle);
        if (step) {
            strip.updateNav(themeDay(now), NotiListener.navIcon, NotiListener.navStep.isEmpty() ? NotiListener.navEta : NotiListener.navStep,
                    NotiListener.navDist, soundPlaying());
            strip.show(true);
            return;
        }
        day.ensure(now);
        long[] n = day.next(now);
        int[] a = scene.awaitingIqama(now);
        long m = a != null ? a[1] : Math.max(1, (n[1] - now + 59_999) / 60_000L);
        String left = m >= 60 ? Ui.ar(m / 60) + " س" + (m % 60 == 0 ? "" : " " + Ui.ar(m % 60) + " د") : Ui.ar(m) + " د";
        strip.update(themeDay(now), a != null ? "إقامة " + day.name(a[0], now) : day.name((int) n[0], now), left, soundPlaying());
        strip.show(true);
    }
    /** For the welcome: {«صباح الخير» from an hour before Fajr until Dhuhr, else «مساء الخير»; the day and the Hijri date; the next prayer; the place}. */
    String[] greetInfo() {
        long now = System.currentTimeMillis();
        day.ensure(now);
        String hi = now >= day.at(PrayerMath.FAJR) - 3600_000L && now < day.at(PrayerMath.DHUHR) ? "صباح الخير" : "مساء الخير";
        long[] n = day.next(now);
        String pr = day.name((int) n[0], now) + " " + Day.clockOf(n[1]) + "، باقٍ " + Ui.remaining(Math.max(60, Math.round((n[1] - now) / 1000.0)));
        return new String[]{hi, Day.weekday(now) + "، " + Day.hijriText(now), pr, day.placeName()};
    }
    /** The settings: the strip's switch or its place changed. */
    void stripReset() { if (strip != null) { strip.show(false); strip = null; } }
    /** For the prayer's page. */
    Scene.Prayer prayerNow() { return scene == null ? null : scene.prayer(System.currentTimeMillis()); }
    /** Where the car is (the last fix): {lat, lon}. */
    /** The day for the clock's page: the five prayers' names and times, and where the moment stands among them (0 at Fajr, 4 at Isha). */
    Object[] dayPath() {
        long now = System.currentTimeMillis();
        day.ensure(now);
        String[] n = new String[5], c = new String[5];
        float pos = -.5f;
        for (int i = 0; i < 5; i++) {
            long t = day.at(Day.FIVE[i]);
            n[i] = day.name(Day.FIVE[i], now);
            String s = Day.clockOf(t);
            c[i] = s.substring(0, s.indexOf(' '));
            if (now >= t) { long b = i < 4 ? day.at(Day.FIVE[i + 1]) : 0; pos = i < 4 ? i + Math.min(1, (now - t) / (float) (b - t)) : Math.min(4.5f, 4 + (now - t) / (6 * 3600_000f) * .5f); }
        }
        if (pos < 0) pos = Math.max(-.5f, (now - day.at(Day.FIVE[0])) / (5 * 3600_000f) * .5f);
        return new Object[]{n, c, pos};
    }
    double[] here() { return new double[]{day.lat, day.lon}; }
    /** A point shown on the map, no way started: Google Maps when it is there (it names what is around), else the navigation app. */
    void showOnMap(double la, double lo) {
        String g = "com.google.android.apps.maps", app = Prefs.installed(this, g) ? g : Prefs.nav(this);
        Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(app.equals("com.waze") ? "https://waze.com/ul?ll=" + la + "," + lo + "&z=16"
                : "geo:" + la + "," + lo + "?q=" + la + "," + lo));
        if (!app.isEmpty()) {
            i.setPackage(app);
            if (i.resolveActivity(getPackageManager()) == null) i.setPackage(null);   // it takes no place: any map that does
        }
        launch(i);
    }
    Khatma khatmaPlayer() { return khatma; }

    /** FM near: the screen's radio opens and the frequency is shown (probe: com.tw.radio takes no command). Else the stream. */
    @Override public void radio() {
        if (sound.radioOn) { sound.stopRadio(); return; }
        Object[] fm = Prefs.radioSource(this).equals("fm") ? Net.fmHere(this, day.lat, day.lon) : null;
        String ra = Device.radioApp(this);   // this screen's own radio app, if it has one
        if (fm != null && !ra.isEmpty()) {
            Intent i = ra.equals("com.tw.radio") ? new Intent().setComponent(new ComponentName("com.tw.radio", "com.tw.radio.RadioActivity"))
                    : getPackageManager().getLaunchIntentForPackage(ra);
            launch(i);
            Toast.makeText(this, "اضبط الراديو على " + Ui.ar(String.format(java.util.Locale.US, "%.1f", ((Number) fm[1]).doubleValue())) + " FM، إذاعة القرآن في " + fm[0]
                    + (Boolean.TRUE.equals(fm[2]) ? "" : " (تردد غير مؤكد)"), Toast.LENGTH_LONG).show();
            return;
        }
        if (!Net.online(this)) { Toast.makeText(this, "لا إنترنت، ولا تردد FM معروف هنا", Toast.LENGTH_LONG).show(); return; }
        khatma.stop();
        library.stop();
        sound.startRadio();
    }

    /**
     * The guest's mode went on or off: the trip before it ends there (kept, if it is the owner's or a guest's that is to be
     * kept), and nothing of one is carried into the other's.
     */
    void guestChanged(boolean on) {
        if (on || Prefs.of(this).getBoolean("guest_trips", false)) {
            logTrip();
            if (Prefs.of(this).contains("leg_t")) Smart.tripStarts(this, day.lat, day.lon, System.currentTimeMillis());
        }
        Remote.end();
        wird.off(); way.over();
        journal.drop();
        Prefs.of(this).edit().remove("leg_lat").remove("leg_lon").remove("leg_t").remove("last_move").remove("trip_start").remove("trip_km").apply();
        tripStart = lastMoveAt = savedMoveAt = duaUntil = suggestUntil = 0;
        tripKm = 0; prevLat = 999; restFor = 0; homeNear = false; suggest = null; nameIndex = -1;
        khatmaPausedByStop = khatmaMoved = false; pausedByTap = "";
        if (Guest.hidesSound(this)) { khatma.stop(); library.stop(); }
        prefsChanged = true;
    }

    static void start(Context c) { c.startForegroundService(new Intent(c, PanelService.class)); }
}
