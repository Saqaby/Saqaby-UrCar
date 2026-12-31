package sa.urcar.home;

import android.content.Context;
import android.media.session.MediaController;

import java.util.Calendar;

/**
 * All that the home screen says in a moment, and the saying of it. The service fills it from the car (PanelService.draw),
 * the demonstration from its own play (Demo): the views never know which, and nothing of the play passes by the service.
 */
final class Scene {
    final Context c;
    Day day;
    boolean keep = true;   // false: nothing of it is remembered (the demonstration)
    Scene(Context c, Day day) { this.c = c; this.day = day; }

    // ---- filled each second
    long now;
    boolean light;                      // the day's look
    float speed = -1, bearing = -1;     // km/h and degrees; -1: not known
    boolean moving;                     // 10 km/h or more, heard now
    int limit;
    long stoodAt;                       // since when the car stands; 0: it does not, or is lost
    double[] wx;                        // {°C, code, visibility}
    long wxAt, dustAt;
    double dust = -1;
    String radar;                       // the road alert of another app
    boolean glare;
    int restHours;                      // a reminder to rest after so many hours; 0: none
    Runnable restGo, mosqueGo;
    int mosqueMin = -1;                 // the minutes to the mosque ahead, moving; -1: none
    String mosqueKm;
    String suggest; Runnable suggestGo; int suggestIcon = Ui.Icon.NAVI;
    boolean guest;
    String trip = "";
    float home = -1;                    // the bearing to it; -1: not said
    boolean nav; String navDist = "", navStep = "", navEta = ""; android.graphics.Bitmap navIcon;
    String[] quote;
    MediaController media; String mediaApp = "", mediaTitle = "", mediaBy = ""; boolean mediaOn;

    void paint(Panel panel, Drive drive) {
        day.ensure(now);
        boolean d = light;
        if (d != panel.isDay()) { panel.setDay(d); if (drive != null) drive.setDay(d); }
        Calendar k0 = Calendar.getInstance();
        k0.setTimeInMillis(now);
        int hh = k0.get(Calendar.HOUR_OF_DAY), h12 = hh % 12 == 0 ? 12 : hh % 12;
        panel.showTime(Ui.ar(h12 + ":" + Ui.pad(k0.get(Calendar.MINUTE))), Ui.ar(Ui.pad(k0.get(Calendar.SECOND))), hh < 12 ? "ص" : "م", Day.hijriText(now), Day.gregText(now));
        panel.showPlace(day.placeName());
        if (wx != null) {
            int icon = Ui.wxIcon((int) wx[1], day.night(now));
            panel.showWeather(Ui.ar(Math.round(wx[0])) + "°", icon, now - wxAt > 3 * 3600_000L);
        } else panel.showWeather("", Ui.Icon.SUN, false);
        String iq = iqamaBar(now);
        panel.showBar(iq != null ? iq : day.bar(now));
        int cur = day.current(now);
        if (cur >= 0) {
            int since = (int) ((now - day.at(cur)) / 60_000L);
            panel.showPrayer(since < 1 ? "حان الآن" : "الصلاة الحالية", day.name(cur, now), Day.clockOf(day.at(cur)),
                    since < 1 ? "وقت الأذان" : "مضى على الأذان " + Ui.minutes(since), day.ramadan(now), day.ramadanDays(now), true);
            panel.showWay(way = -1);
        } else {
            long[] n = day.next(now);
            panel.showPrayer("الصلاة القادمة", day.name((int) n[0], now), Day.clockOf(n[1]),
                    "باقٍ " + Ui.remaining(Math.max(60, Math.round((n[1] - now) / 1000.0))), day.ramadan(now), day.ramadanDays(now), false);
            panel.showWay(way = gone(now, n[1]));
            // half an hour before an adhan the card turns back to the prayer, once
            String key = n[0] + "@" + n[1];
            if (n[1] - now <= Day.BEFORE_MIN * 60_000L && !key.equals(turnedFor)) { turnedFor = key; panel.showPage("p", keep); }
        }
        String[] dn = new String[5], dc = new String[5];
        int hot = cur;
        if (hot < 0) { long[] n = day.next(now); hot = n[1] == day.at((int) n[0]) ? (int) n[0] : -1; }   // tomorrow's Fajr: none of today's
        int hotAt = -1;
        for (int i = 0; i < 5; i++) {
            int k = Day.FIVE[i];
            dn[i] = day.name(k, now);
            String t = Day.clockOf(day.at(k));
            dc[i] = t.substring(0, t.indexOf(' '));
            if (k == hot) hotAt = i;
        }
        panel.showDay(dn, dc, hotAt);
        panel.showMusic(media, mediaApp, mediaTitle, mediaBy, mediaOn);
        if (drive == null) return;
        drive.showGuest(guest);
        drive.showParked(Ui.youth() && stoodAt > 0 && now - stoodAt >= STILL_MS ? parkedNow(now, cur) : null, Math.max(0, way));
        drive.showDim(d ? 0 : lateNow(now));
        drive.showSpeed(Math.round(speed), bearing, limit);
        drive.showQibla(day.qibla());
        // Radarbot first; else the sun, the rest, the dust, the prayer to be caught: one line
        String alert = radar;
        Runnable tap = null;
        if (alert == null && glare) alert = "🕶 الشمس أمامك مباشرة";
        if (alert == null && restHours > 0) { alert = "قدت " + Ui.hours(restHours) + "، قف للراحة. اضغط لأقرب محطة"; tap = restGo; }
        if (alert == null && dustNow(now)) alert = wx[2] < 1000 ? "غبار كثيف في موقعك: خفّف السرعة وأشعل الأنوار" : "غبار في موقعك";
        if (alert == null) { alert = catchPrayer(now); if (alert != null) tap = mosqueGo; }
        drive.setAlertAction(tap);
        drive.showAlert(alert);
        drive.showSuggest(suggest, suggestGo, suggestIcon);
        drive.setMosqueHot(day.bar(now) != null);
        drive.setMosqueAhead(mosqueKm);
        drive.showTrip(trip);
        drive.showHome(home);
        drive.showNav(nav, navDist, navStep, navEta, navIcon);
        drive.showRemind(day.remind(now));
        drive.showQuote(quote, moving);   // one text the whole hour: v7 took a short one while moving, so each stop changed it
    }
    private String turnedFor = "";
    /** Standing this long, the wheel of «العصري» turns from the speed to the prayer; not at a short stop. */
    static final long STILL_MS = 20_000;
    private float way = -1;
    /** What the wheel says while the car stands: the iqama awaited, the time since the adhan, or the wait to the next one. */
    String[] parkedNow(long now, int cur) {
        int[] a = awaitingIqama(now);
        if (cur >= 0 && now - day.at(cur) < 60_000L) return new String[]{"حان الآن أذان", day.name(cur, now)};
        if (a != null) return new String[]{"إقامة " + day.name(a[0], now) + " بعد", span(a[1])};
        if (cur >= 0) { int m = (int) ((now - day.at(cur)) / 60_000L); return new String[]{"منذ أذان " + day.name(cur, now), span(m)}; }
        long[] n = day.next(now);
        long s = Math.max(60, Math.round((n[1] - now) / 1000.0));
        return new String[]{"باقٍ على " + day.name((int) n[0], now), span((int) (s / 60))};
    }
    /** How much of the wait for the next adhan has gone (0 to 1), from the adhan before it; -1: not known. */
    private float gone(long now, long next) {
        long before = day.at(PrayerMath.ISHA) - 24 * 3600_000L;   // before the Fajr: last night's Isha, near enough
        for (int k : Day.FIVE) if (day.at(k) <= now) before = Math.max(before, day.at(k));
        return next > before ? (now - before) / (float) (next - before) : -1;
    }
    /** The prayer's page (Prayers): the words over and under the great numerals, the next adhan while an iqama is awaited, and the day's five. */
    static final class Prayer {
        String over, big, under, then = "", date, line;
        final String[] names = new String[5], times = new String[5];
        int hot = -1, past;   // the one it speaks of; how many before it are over
        float way, late;
    }
    Prayer prayer(long now) {
        day.ensure(now);
        Prayer r = new Prayer();
        int cur = day.current(now);
        int[] iq = awaitingIqama(now);
        long[] n = day.next(now);
        String[] w = parkedNow(now, cur);
        r.over = w[0]; r.big = w[1];
        int k0 = iq != null ? iq[0] : cur;
        boolean tomorrow = n[1] != day.at((int) n[0]);
        if (k0 >= 0) {
            r.under = "الأذان " + Day.clockOf(day.at(k0));
            r.then = day.name((int) n[0], now) + " بعد " + Ui.remaining(Math.max(60, Math.round((n[1] - now) / 1000.0)));
            r.way = Math.min(1, (now - day.at(k0)) / 60_000f / Math.max(1, iq != null ? Smart.iqama(c, k0) : Day.AFTER_MIN));
        } else {
            r.under = "الأذان " + Day.clockOf(n[1]);
            r.way = Math.max(0, gone(now, n[1]));
        }
        for (int i = 0; i < 5; i++) {
            int k = Day.FIVE[i];
            boolean next = k0 < 0 && tomorrow && i == 0;   // after the Isha: the Fajr that comes
            r.names[i] = next ? "الفجر غدًا" : day.name(k, now);
            r.times[i] = Day.clockOf(next ? n[1] : day.at(k));
            if (next || k == (k0 >= 0 ? k0 : tomorrow ? -1 : (int) n[0])) r.hot = i;
            if (day.at(k) <= now) r.past = i + 1;
        }
        String in = day.placeName(), ram = day.ramadan(now);
        r.date = Day.weekday(now) + "، " + Day.hijriText(now);
        r.line = day.ramadanDays(now) < 0 ? ram : "الشروق " + Day.clockOf(day.at(PrayerMath.SUNRISE)) + (in.isEmpty() ? "" : "، " + in);
        r.late = lateNow(now);
        return r;
    }
    /** «٣:٥٩», and the minutes alone under an hour («٠:٠٨» is a heap of dots): no word under it (the owner). */
    private static String span(int m) { return Ui.ar(m < 60 ? "" + m : m / 60 + ":" + Ui.pad(m % 60)); }
    /** From Isha on, over an hour, the light wheel dims (0 to 1); whole until the sunrise. */
    float lateNow(long now) {
        if (!Smart.on(c, "dimwheel", true)) return 0;
        long isha = day.at(PrayerMath.ISHA);
        return now >= isha ? Math.min(1, (now - isha) / 3600_000f) : now < day.at(PrayerMath.SUNRISE) ? 1 : 0;
    }

    /**
     * Dust only when it is seen: the modelled dust (Open-Meteo's air quality, a forecast for a wide square) at 150 µg/m³
     * or more, and the visibility under 5 km, with no rain, drizzle or fog to explain it (weather code 0-3). The owner
     * saw «غبار» on a clear day (the model at 200, the visibility 17 km) and «غبار كثيف» under rain clouds (the
     * visibility 2 km from the rain). Dense: under 1 km.
     */
    boolean dustNow(long now) {
        if (dust < 150 || now - dustAt > 3 * 3600_000L || now - wxAt > 3600_000L || wx == null || wx.length < 3) return false;
        double vis = wx[2];
        int code = (int) wx[1];
        return vis >= 0 && vis < 5000 && code <= 3;
    }

    /** The prayer whose adhan has been called and whose iqama has not: {prayer, minutes left}, or null. Not Friday's. */
    int[] awaitingIqama(long now) {
        if (!Smart.on(c, "iqama", true)) return null;
        for (int k : Day.FIVE) {
            long t = day.at(k), iq = t + Smart.iqama(c, k) * 60_000L;
            if (now >= t && now < iq && !day.name(k, now).equals("الجمعة")) return new int[]{k, (int) Math.ceil((iq - now) / 60_000.0)};
        }
        return null;
    }
    /** The adhan bar while the iqama is awaited: «العصر: الإقامة بعد ٨ دقائق». */
    private String iqamaBar(long now) {
        int[] a = awaitingIqama(now);
        return a == null || now - day.at(a[0]) < 60_000 ? null : day.name(a[0], now) + ": الإقامة بعد " + Ui.minutes(a[1]);
    }
    /**
     * «هل ألحق الصلاة؟»: while moving with a mosque ahead (the one beside the mosque's symbol), the minutes to it against
     * the minutes to the iqama. The road is taken as a third longer than the straight line, at the car's speed (30 km/h at
     * least). The two times only: the car knows neither the road nor its traffic, so it does not say «تلحق».
     */
    private String catchPrayer(long now) {
        int[] a = awaitingIqama(now);
        return a == null || mosqueMin < 0 ? null : "الإقامة بعد " + Ui.minutes(a[1]) + "، والمسجد على نحو " + Ui.minutes(Math.max(1, mosqueMin));
    }
}
