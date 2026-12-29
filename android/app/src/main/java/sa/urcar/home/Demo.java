package sa.urcar.home;

import android.content.Context;

import java.util.Calendar;
import java.util.Map;

/**
 * The play behind the demonstration: a car that is not there. It has its own clock, day and road, and fills a Scene of
 * its own; it never touches PanelService, the settings, the trips, the khatma or the network, so nothing needs undoing.
 */
final class Demo {
    /** key, name. */
    static final String[][] ALL = {{"60", "سرعة ٦٠"}, {"80", "سرعة ٨٠"}, {"120", "سرعة ١٢٠"}, {"over", "تجاوز السرعة"}, {"stand", "وقوف ٢٠ ثانية"},
            {"prayer", "قرب الصلاة"}, {"iqama", "انتظار الإقامة"}, {"mosque", "مسجد أمامك"}, {"start", "بداية رحلة"}, {"travel", "السفر"}, {"city", "دخول مدينة"}, {"home", "الوصول إلى البيت"},
            {"nav", "منعطف الملاحة"}, {"turn", "تغيّر الاتجاه"}, {"guess", "اقتراح وجهة"}, {"remind", "تذكير حان"}, {"park", "حفظ مكان السيارة"}, {"care", "صيانة حان موعدها"}, {"rider", "اقتراح من الراكب"}, {"fuel", "عند محطة الوقود"}, {"lost", "انقطاع GPS"}, {"back", "عودة GPS"}, {"offline", "انقطاع الإنترنت"},
            {"day", "النهار"}, {"night", "الليل"}, {"clear", "صحو"}, {"cloud", "غائم"}, {"rain", "مطر"}, {"dust", "غبار"}, {"glare", "شمس أمامك"}, {"rest", "تنبيه الراحة"}};

    final Scene s;
    private final Day day = new Day();
    private final Quotes quotes;
    private final Map<String, String[]> duas;
    private long shift;             // the play's clock against the real one
    float target, heading;          // where the speed and the way are going
    private boolean lost;
    private long tripAt;
    private double km;
    String now = "", note = "";     // the scenario, and what it shows
    String card = "";               // a card to put up once: «dua:riding», «city:الخبر»

    Demo(Context c) {
        day.lat = 26.3927; day.lon = 49.9777;   // Dammam, whoever's screen it is
        s = new Scene(c, day);
        s.keep = false;
        quotes = new Quotes(c);
        duas = DuaCard.texts(c);
        play("80");
    }

    private void hour(int h, int m) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0);
        to(c.getTimeInMillis());
    }
    private void to(long t) { shift = t - System.currentTimeMillis(); s.now = t; day.ensure(t); }
    private void near(int prayer, int minutes) { hour(12, 0); to(day.at(prayer) + minutes * 60_000L); }

    void play(String key) {
        now = key; note = ""; card = "";
        // the road again as it was: a clear morning at 80
        hour(10, 20);
        lost = false; target = 80; heading = 40; s.limit = 80;
        s.wx = new double[]{29, 0, 10000}; s.wxAt = s.dustAt = s.now; s.dust = 20;
        s.radar = null; s.glare = false; s.restHours = 0; s.mosqueKm = null; s.mosqueMin = -1; s.suggest = null; s.suggestIcon = Ui.Icon.NAVI; s.nav = false;
        s.home = 215; km = 12.4; tripAt = s.now - 16 * 60_000L; s.stoodAt = 0;
        s.quote = null;
        switch (key) {
            case "60": target = 60; s.limit = 60; note = "السرعة من GPS، وبجانبها حد الطريق."; break;
            case "80": note = "السرعة من GPS، وبجانبها حد الطريق."; break;
            case "120": target = 120; s.limit = 120; note = "الطريق السريع: الحد من خرائط OpenStreetMap المحفوظة في التطبيق."; break;
            case "over": target = 97; note = "تجاوزت حد الطريق فتحمرّ السرعة، بلا صوت."; break;
            case "stand": target = s.speed = 0; s.stoodAt = s.now - 16_000; note = Ui.youth() ? "بعد ٢٠ ثانية من الوقوف تتحول الدائرة من السرعة إلى الصلاة، وتعود مع الحركة." : "الوقوف في الكلاسيكي: تبقى السرعة صفرًا. التحول إلى الصلاة في «العصري»."; break;
            case "prayer": near(PrayerMath.ASR, -12); note = "قبل الأذان بنصف ساعة يظهر شريط الصلاة ويبرز زر المسجد."; break;
            case "iqama": near(PrayerMath.ASR, 6); target = s.speed = 0; s.stoodAt = s.now - 60_000; note = "بعد الأذان يُعدّ وقت الإقامة بحسب مسجدك في الإعدادات. الأذان نفسه لا يُرفع هنا."; break;
            case "mosque": near(PrayerMath.ASR, 5); target = 60; s.limit = 60; s.mosqueKm = "٢٫١ كم"; s.mosqueMin = 3; note = "مسجد أمامك في طريقك قرب الصلاة، والوقتان بلا حكم: القرار لك."; break;
            case "start": target = 35; s.speed = 0; km = 0; tripAt = s.now; s.quote = duas.get("riding"); card = "dua:riding"; note = "حين تبلغ السرعة ٢٠ كم/س بعد وقوف ٢٥ دقيقة: ذكر الركوب. صوته لا يُشغّل هنا."; break;
            case "travel": target = 120; s.limit = 120; km = 41; tripAt = s.now - 31 * 60_000L; s.quote = duas.get("travel"); card = "dua:travel"; note = "مرة واحدة حين تبتعد ٤٠ كم عن البيت."; break;
            case "city": target = 90; s.limit = 100; card = "city:الخبر"; note = "ترحيب بالمدينة عند دخولها، مرة كل ٣ ساعات على الأكثر."; break;
            case "home": target = 0; s.speed = 20; s.home = -1; card = "dua:home"; note = "دعاء دخول المنزل حين تقف عند البيت بعد رحلة."; break;
            case "nav": target = 60; s.limit = 60; s.nav = true; s.navDist = "٣٠٠ م"; s.navStep = "انعطف يمينًا إلى طريق الخليج"; s.navEta = "الوصول ١٠:٤٢، ١٢ دقيقة"; s.navIcon = arrow(s.navStep); note = "المنعطف القادم وسهمه من إشعار تطبيق الملاحة."; break;
            case "turn": heading = 175; target = 50; s.limit = 60; note = "الإطار يدور مع اتجاه السيارة، والقبلة معه."; break;
            case "guess": target = 25; s.limit = 40; s.suggest = "إلى العمل؟ اضغط لبدء المسار"; note = "توقع الوجهة من رحلاتك السابقة، ٤٥ ثانية في أول الرحلة."; break;
            case "remind": target = 60; s.suggestIcon = Ui.Icon.CLOCK; s.suggest = "تذكير: خذ الملف من المكتب"; note = "وأنت تسير: سطر قصير فقط. وحين تقف تظهر بطاقته بزري «تم» و«بعد نصف ساعة»."; break;
            case "park": target = s.speed = 0; s.stoodAt = s.now - 90_000; s.suggestIcon = Ui.Icon.PIN; s.suggest = "احفظ مكان السيارة"; note = "بعد دقيقة ونصف من الوقوف في آخر رحلة، بعيدًا عن البيت والعمل."; break;
            case "care": target = s.speed = 0; s.stoodAt = s.now - 30_000; s.suggestIcon = Ui.Icon.CAR; s.suggest = "زيت المحرك: بقي نحو ٣٠٠ كم"; note = "مرة في اليوم لكل بند، وأنت واقف. الموعد ما تكتبه أنت في «الصيانة»."; break;
            case "fuel": target = s.speed = 0; s.stoodAt = s.now - 90_000; s.suggestIcon = Ui.Icon.FUEL; s.suggest = "هل عبّأت الوقود؟"; note = "عند محطة سجّلت منها تعبئة من قبل، بعد دقيقة من الوقوف. ولا يُكتب شيء وحده."; break;
            case "rider": target = 80; s.suggestIcon = Ui.Icon.NAVI; s.suggest = "الراكب يقترح: الواجهة البحرية"; note = "يكتبها الراكب في جواله، ولا يبدأ المسار إلا بلمستك."; break;
            case "lost": lost = true; s.limit = 0; note = "انقطاع GPS ليس وقوفًا: تظهر «—» ولا تتوقف الختمة، كما في الأنفاق."; break;
            case "back": s.speed = -1; note = "عادت الإشارة فعادت السرعة والاتجاه."; break;
            case "offline": s.wxAt = s.now - 4 * 3600_000L; note = "بلا إنترنت: يبهت الطقس القديم، ويعمل ما عداه: السرعة وحدها والمواقيت والقبلة والمساجد."; break;
            case "day": note = "المظهر النهاري من الشروق إلى المغرب."; break;
            case "night": near(PrayerMath.ISHA, 75); tripAt = s.now - 16 * 60_000L; note = "المظهر الليلي، وتخف دائرة السرعة بعد العشاء."; break;
            case "clear": note = "صحو."; break;
            case "cloud": s.wx = new double[]{24, 3, 9000}; note = "غائم."; break;
            case "rain": s.wx = new double[]{19, 63, 4000}; target = 60; note = "المطر في أيقونة الطقس. ولا يُقال «غبار» والسبب مطر."; break;
            case "dust": s.wx = new double[]{33, 1, 800}; s.dust = 420; target = 60; note = "الغبار لا يُذكر إلا إذا ارتفع وقلّت الرؤية بلا مطر."; break;
            case "glare": near(PrayerMath.MAGHRIB, -50); heading = 262; s.glare = true; note = "الشمس منخفضة في جهة سيرك."; break;
            case "rest": s.restHours = 2; km = 190; tripAt = s.now - 2 * 3600_000L; target = 120; s.limit = 120; note = "كل ساعتين من الرحلة. لمسه يبحث عن أقرب محطة."; break;
        }
        tick();
    }
    private static android.graphics.Bitmap arrow(String step) {
        String was = Turn.made;   // the report's word about the real one
        android.graphics.Bitmap b = Turn.arrow(null, step);
        Turn.made = was;
        return b;
    }

    /** A second of the play. */
    void tick() {
        s.now = System.currentTimeMillis() + shift;
        day.ensure(s.now);
        float v = Math.max(0, s.speed);
        v += Math.max(-14, Math.min(11, target - v));
        km += v / 3600;
        s.speed = lost ? -1 : v;
        s.moving = !lost && v >= 10;
        float b = s.bearing < 0 ? heading : s.bearing, d = ((heading - b) % 360 + 540) % 360 - 180;
        s.bearing = lost ? -1 : ((b + Math.max(-20, Math.min(20, d))) % 360 + 360) % 360;
        if (lost || v >= 4) s.stoodAt = 0; else if (s.stoodAt == 0) s.stoodAt = s.now;
        s.light = !day.night(s.now);
        s.trip = PanelService.join("📄 " + Ui.ar(String.format(java.util.Locale.US, km < 10 ? "%.1f" : "%.0f", km)) + " كم، " + Ui.remaining(Math.max(0, s.now - tripAt) / 1000), s.home < 0 ? "" : "🏠 ١٤ كم");
        if (s.quote == null) s.quote = quotes.at(s.now);
    }

    // ---------------------------------------------------------------- by hand
    void faster(int by) { target = Math.max(0, Math.min(160, target + by)); lost = false; }
    void turn(int by) { heading = ((heading + by) % 360 + 360) % 360; }
    void later(int minutes) { long old = s.now; to(s.now + minutes * 60_000L); keepAges(s.now - old); }
    void dayNight() { long old = s.now; if (day.night(s.now)) hour(10, 20); else { hour(12, 0); to(day.at(PrayerMath.ISHA) + 75 * 60_000L); } keepAges(s.now - old); }
    /** The clock jumped, not the time that has gone. */
    private void keepAges(long d) { s.wxAt += d; s.dustAt += d; tripAt += d; if (s.stoodAt > 0) s.stoodAt += d; }
}
