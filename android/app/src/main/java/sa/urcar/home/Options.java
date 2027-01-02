package sa.urcar.home;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * What the settings hold, apart from how they are shown (SettingsActivity shows them, each design its own way): sections,
 * and in each a few things with their value now. A few short choices stand in the row itself, a measure between its less
 * and more, a switch where it is; a long list opens its own sheet, and what takes steps another page.
 */
final class Options {
    /** Where a thing's choices are laid. */
    interface Sheet {
        void pick(String name, String line, boolean on, Runnable r);
        void press(String name, boolean strong, Runnable r);
        void step(String name, String value, Runnable less, Runnable more);
        void say(String words);
        void put(View v, int w, int h);
        /** What the choice comes to, in an example, beside it. */
        void show(String words);
        /** A long list with a search over it. */
        void list(String hint, String[] names, int now, java.util.function.IntConsumer r);
        EditText field(String hint);
        View raw(String text);
    }
    static final class One {
        final String key, name; final int icon;
        String value = "", group = "";
        Boolean on; Runnable flip;                  // a switch
        Object[][] picks; String now; Consumer<String> set;   // {id, name, icon}: chosen in the row
        Runnable less, more; boolean steps;         // a measure
        Consumer<Sheet> sheet;                      // its choices, or a word about it
        Runnable go;                                // another page
        Consumer<Consumer<String>> later;           // its value takes a look at the book of trips
        boolean alert;                              // it lacks something
        One(String key, int icon, String name) { this.key = key; this.icon = icon; this.name = name; }
        One is(String v) { value = v; return this; }
        One sheet(Consumer<Sheet> s) { sheet = s; return this; }
        One go(Runnable r) { go = r; return this; }
        One flip(boolean now, Runnable r) { on = now; flip = r; return this; }   // the switch says it
        One picks(Object[][] of, String now, Consumer<String> set) { picks = of; this.now = now; this.set = set; return this; }
        One steps(String v, Runnable less, Runnable more) { steps = true; now = v; this.less = less; this.more = more; return this; }
        One alert(boolean a) { alert = a; return this; }
    }
    /** {id, name, short name}. */
    static final String[][] TABS = {{"screen", "مظهر الشاشة", "الشاشة"}, {"road", "الطريق والملاحة", "الطريق"}, {"places", "الأماكن والرحلات", "الأماكن"}, {"prayer", "الصلاة والأذان", "الصلاة"},
            {"quran", "القرآن والأذكار", "القرآن"}, {"device", "الجهاز", "الجهاز"}, {"about", "التحديث والدعم", "الدعم"}};
    static final int[] SIGNS = {Ui.Icon.SCREEN, Ui.Icon.ROAD, Ui.Icon.PIN, Ui.Icon.MOSQUE, Ui.Icon.BOOK, Ui.Icon.GEAR, Ui.Icon.INFO};
    private static final String[][] DUAS = {{"riding", "ذكر الركوب"}, {"travel", "دعاء السفر"}, {"home", "دعاء دخول المنزل"}, {"leave", "دعاء الخروج من المنزل"}};
    static final String[][] COLORS = {{"gold", "الذهبي"}, {"silver", "الفضي"}, {"copper", "النحاسي"}, {"burgundy", "العنابي"}, {"green", "الأخضر"}, {"blue", "الأزرق"}, {"vivid", "الزاهي"}};

    /** A look's own colour, as by night. */
    static int color(String palette) {
        String now = Ui.palette;
        Ui.palette = palette;
        int c = new Ui.Theme(false).sand;
        Ui.palette = now;
        return c;
    }

    private final SettingsActivity a;
    private final List<One> all = new ArrayList<>();
    private String group = "";
    private Options(SettingsActivity a) { this.a = a; }

    /** A guest finds the look and the fault report; the rest tells of the owner, or changes what is his. */
    static boolean shown(SettingsActivity a, String tab) { return !Guest.on(a) || tab.equals("screen") || tab.equals("about"); }
    static List<One> of(SettingsActivity a, String tab) {
        Options o = new Options(a);
        switch (tab) {
            case "road": o.road(); break;
            case "places": o.places(); break;
            case "prayer": o.prayer(); break;
            case "quran": o.quran(); break;
            case "device": o.device(); break;
            case "about": o.about(); break;
            default: o.screen();
        }
        return o.all;
    }

    // ---------------------------------------------------------------- the words these are written with
    private One one(String key, int icon, String name) { One o = new One(key, icon, name); o.group = group; all.add(o); return o; }
    private void group(String name) { group = name; }
    private android.content.SharedPreferences p() { return Prefs.of(a); }
    private void put(String k, String v) { Prefs.put(a, k, v); a.changed(); }
    private void put(String k, boolean v) { p().edit().putBoolean(k, v).apply(); a.changed(); }
    private One bool(One o, String key, boolean def) { boolean now = p().getBoolean(key, def); return o.flip(now, () -> put(key, !now)); }
    private One smart(One o, String key, boolean def, Runnable after) { boolean now = Smart.on(a, key, def); return o.flip(now, () -> { Smart.set(a, key, !now); if (after != null) after.run(); a.changed(); }); }
    private Runnable to(Class<?> page) { return () -> a.startActivity(new Intent(a, page)); }
    private void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
    private void sure(String what, String yes, Runnable r) { new android.app.AlertDialog.Builder(a).setMessage(what).setPositiveButton(yes, (d, w) -> r.run()).setNegativeButton("لا", null).show(); }
    private static String named(String[][] of, String id) { for (String[] o : of) if (o[0].equals(id)) return o[1]; return ""; }
    private void overlays() {
        try { a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.getPackageName()))); }
        catch (Exception e) { toast("فعّل «العرض فوق التطبيقات» لسيارتك من إعدادات أندرويد"); }
    }

    // ---------------------------------------------------------------- the sections
    private void screen() {
        boolean guest = Guest.on(a);
        if (guest) one("guest", Ui.Icon.LOCK, "وضع الضيف").is("يعمل، اضغط لإنهائه").go(to(GuestActivity.class));
        one("style", Ui.Icon.GRID, "التصميم").picks(new Object[][]{{"classic", "الكلاسيكي"}, {"youth", "العصري"}}, Ui.style, v -> look(a, v, Ui.palette));
        one("theme", Ui.Icon.SUN, "الوضع").picks(new Object[][]{{"light", "نهاري", Ui.Icon.SUN}, {"dark", "ليلي", Ui.Icon.CRESCENT}, {"auto", "تلقائي", Ui.Icon.AUTO}}, Prefs.theme(a), v -> put("theme", v));
        one("side", Ui.Icon.CAR, "جهة السائق").picks(new Object[][]{{"right", "يمين"}, {"left", "يسار"}}, Prefs.side(a), v -> put("side", v));
        int size = 0;
        for (int i = 0; i < PageActivity.SIZES.length; i++) if (Math.abs(p().getFloat("page_scale", 1) - PageActivity.SIZES[i]) < .01) size = i;
        final int at = size;
        one("size", Ui.Icon.LETTERS, "حجم النص").is("في الصفحات").steps(new String[]{"متوسط", "كبير", "أكبر"}[at], at == 0 ? null : () -> size(at - 1), at == PageActivity.SIZES.length - 1 ? null : () -> size(at + 1));
        group("الشاشة الرئيسية");
        bool(one("greet", Ui.Icon.PLAY, "الترحيب عند التشغيل"), "greet", true).sheet(s -> {
            s.press("اعرضه الآن", true, () -> { PanelService.greetDue = true; a.finish(); });
            s.say("التحية والتاريخ ودعاء الركوب، ست ثوانٍ، حين تعمل الشاشة أو تستيقظ بعد ١٠ دقائق. لمسها يتخطاها.");
        });
        if (Ui.youth()) smart(one("dimwheel", Ui.Icon.CRESCENT, "تخفيف الدائرة ليلًا"), "dimwheel", true, null)
                .sheet(s -> s.say("تغمق دائرة السرعة قليلًا بالتدريج خلال ساعة من أذان العشاء، وتبقى كذلك حتى الشروق، فلا تبهر العين."));
        if (guest) return;
        String mode = Shortcut.mode(a);
        String[][] modes = new String[Shortcut.PINS.length + 2][];
        modes[0] = new String[]{"auto", "يتغير بحسب اللحظة", "حفظ الموقف، الوقود، الصيانة…"};
        System.arraycopy(Shortcut.PINS, 0, modes, 1, Shortcut.PINS.length);
        modes[modes.length - 1] = new String[]{"off", "لا يظهر"};
        one("short", Ui.Icon.BOLT, "الاختصار المتغير").is(named(modes, mode)).sheet(s -> { s.say("سطر واحد تحت السرعة وأنت واقف. توقع الوجهة والتذكيرات تظهر فيه في كل حال."); for (String[] o : modes) s.pick(o[1], o.length > 2 ? o[2] : "", o[0].equals(mode), () -> put("short", o[0])); });
        smart(one("gestures", Ui.Icon.PAUSE, "إيماءات الصوت"), "gestures", true, null)
                .sheet(s -> s.say("بإصبعين معًا في أي مكان من الشاشة الرئيسية:\nلمسة توقف الصوت أو تعيده.\nسحبة إلى اليسار للمقطع التالي، وإلى اليمين للسابق."));
        smart(one("freeze", Ui.Icon.LOCK, "تجميد الشاشة"), "freeze", true, null)
                .sheet(s -> s.say("بإصبعين معًا على الشاشة الرئيسية:\nسحبة إلى الأسفل تجمّدها على ما هي عليه، اللوحة أو البوصلة أو الساعة، فلا تستجيب للمس.\nسحبة إلى الأعلى تحررها.\nالوقت والسرعة والملاحة والصوت تستمر. ولا يشمل التطبيقات الأخرى ولا أزرار السيارة، وإعادة تشغيل الشاشة تحررها."));
        one("edges", Ui.Icon.SCREEN, "حدود الشاشة").is("إن غطّى الإطار شيئًا").go(() -> a.startActivity(new Intent(a, SetupActivity.class).putExtra("only", 3)));
    }
    private void size(int i) { p().edit().putFloat("page_scale", PageActivity.SIZES[i]).apply(); a.changed(); }
    static void look(SettingsActivity a, String style, String palette) { Prefs.of(a).edit().putString("style", style).putString("palette", palette).apply(); Ui.palette(a); a.changed(); }

    private void road() {
        group("الملاحة");
        String nav = Prefs.nav(a), hud = Prefs.hudhud(a);
        List<String[]> apps = new ArrayList<>();
        for (String[] n : Prefs.NAV) if (Prefs.installed(a, n[0])) apps.add(n);
        if (!hud.isEmpty()) apps.add(new String[]{hud, "هدهد"});   // found by its name on the screen
        String[][] navs = apps.toArray(new String[0][]);
        String now = named(navs, nav);
        One n = one("nav", Ui.Icon.NAVI, "تطبيق الملاحة").is(now.isEmpty() ? navs.length == 0 ? "لا تطبيق مثبت" : "لم يُختر" : now).alert(now.isEmpty());
        n.sheet(s -> {
            for (String[] o : navs) s.pick(o[1], "", o[0].equals(nav), () -> put("nav", o[0]));
            if (navs.length == 0) s.say("ثبّت خرائط Google أو Waze أو هدهد على الشاشة، ثم ارجع هنا.");
        });
        boolean hears = NotiListener.allowed(a);
        String seen;
        synchronized (NotiListener.navSeen) { seen = String.join("\n", NotiListener.navSeen); }
        One al = one("alerts", Ui.Icon.INFO, "إشعارات الملاحة").is(!hears ? "ينقصها إذن، اضغط لفتحه" : seen.isEmpty() ? "الإذن ممنوح، لم يصل شيء بعد" : "الإذن ممنوح، وتصل").alert(!hears);
        if (!hears) al.go((() -> { try { a.startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); } catch (Exception e) { toast("فعّل وصول «سيارتك» إلى الإشعارات من إعدادات أندرويد"); } }));
        else al.sheet(s -> s.say("المنعطف والكاميرا والمطب وغيرها تظهر إن كتبها تطبيق الملاحة في إشعاراته.\n" + (seen.isEmpty() ? "لم يصل شيء بعد: شغّل الملاحة إلى وجهة ثم ارجع هنا." : "آخر ما وصل:\n" + seen)));
        smart(one("predict", Ui.Icon.WHY, "توقّع الوجهة"), "predict", true, null).sheet(s -> s.say("عند بدء الرحلة يظهر تحت السرعة: «إلى العمل؟»، وضغطة واحدة تبدأ المسار. يختفي بعد ٤٥ ثانية.\nيتعلم من رحلتين متشابهتين أو أكثر. وقبل ذلك: صباح أيام العمل إلى العمل، وبعد الظهر إلى البيت."));
        boolean may = Settings.canDrawOverlays(a), strip = Smart.on(a, "strip", false);
        One st = smart(one("strip", Ui.Icon.SCREEN, "الشريط فوق الملاحة"), "strip", false, () -> { if (PanelService.live != null) PanelService.live.stripReset(); if (Smart.on(a, "strip", false) && !Settings.canDrawOverlays(a)) overlays(); });
        if (strip && !may) st.is("ينقصه إذن").alert(true);
        st.sheet(s -> {
            if (strip && !may) s.press("امنح إذن العرض فوق التطبيقات", true, this::overlays);
            s.press("أعده إلى مكانه الأول", false, () -> { Strip.resetPlace(a); if (PanelService.live != null) PanelService.live.stripReset(); toast("أُعيد"); });
            s.say("شريط صغير فوق تطبيق الملاحة: السرعة وحدّها، والصلاة، وزر الصوت. لمسه يرجع إلى الشاشة الرئيسية، وسحبه ينقله.");
        });
        group("السرعة");
        bool(one("limit", Ui.Icon.ROAD, "حد السرعة"), "limit_on", true).sheet(s -> s.say("لوحة بجانب السرعة، وتحمرّ السرعة إذا تجاوزتها. من خرائط OpenStreetMap للطرق الرئيسية في الخليج، وتعمل بلا إنترنت.\nليست كل الطرق فيها حدودها، وقد لا تطابق الواقع: المرجع لوحات الطريق."));
    }

    private void places() {
        group("الوجهات");
        for (String[] d : new String[][]{{"home", "البيت"}, {"work", "العمل"}}) {
            boolean saved = p().getFloat(d[0] + "_lat", 999) < 90;
            Runnable here = () -> {
                PanelService.placeNow();
                p().edit().putFloat(d[0] + "_lat", p().getFloat("lat", 999)).putFloat(d[0] + "_lon", p().getFloat("lon", 999)).apply();
                toast("حُفظ " + d[1] + " على موقع السيارة الآن");
                a.changed();
            };
            one(d[0], d[0].equals("home") ? Ui.Icon.HOUSE : Ui.Icon.BRIEFCASE, d[1]).is(saved ? "محفوظ" : "غير محفوظ").alert(!saved).sheet(s -> {
                if (saved) s.press("عدّل النقطة على الخريطة", true, () -> a.startActivity(PinActivity.of(a, d[0])));
                s.press(saved ? "استبدله بموقعي الآن" : "احفظ موقعي الآن", !saved, () -> { if (saved) sure("استبدال موقع " + d[1] + " بموقع السيارة الآن؟", "استبدله", here); else here.run(); });
                s.say("قف عند " + d[1] + " ثم احفظه، فيؤخذ موقع السيارة من GPS.");
            });
        }
        int n = Smart.places(a).size();
        smart(one("places", Ui.Icon.STAR, "الأماكن المتكررة"), "places", true, null).sheet(s -> {
            s.press(n == 0 ? "افتح أماكني" : "افتح أماكني (" + Ui.ar(n) + ")", true, to(PlacesActivity.class));
            s.say("المكان الذي تقف عنده ٥ مرات أو أكثر يصير وجهة في «أماكني»، وهناك تسمّيه أو تعدّله أو تحذفه. يبقى على الشاشة فقط.");
        });
        if (p().getFloat("home_lat", 999) < 90) {
            int r = Smart.ring(a);
            one("ring", Ui.Icon.PIN, "النطاق حول البيت").is(r == 0 ? "بلا نطاق" : Ui.ar(r) + " كم").sheet(s -> {
                for (int km : new int[]{0, 1, 2, 3, 4, 5}) s.pick(km == 0 ? "بلا نطاق" : Ui.ar(km) + " كم", "", r == km, () -> { p().edit().putInt("places_ring", km).apply(); a.changed(); });
                s.say("ما حول البيت لا يُحفظ ولا يُقترح ضمن هذا النطاق، إلا ما سمّيته أو أضفته أنت.");
            });
        }
        group("الرحلات");
        One t = one("trips", Ui.Icon.ROAD, "رحلاتي").is("…").go(to(TripsActivity.class));
        t.later = say -> Store.read(a, d -> Journal.month(d, 0), m -> say.accept(m == null || m[0] == 0 ? "لا رحلات هذا الشهر" : "هذا الشهر " + TripsActivity.trips((int) m[0]) + "، " + Odo.text(a, m[1])));
        one("passport", Ui.Icon.MAP, "جواز السفر").is("المدن التي زرتها").go(to(PassportActivity.class));
    }

    private void prayer() {
        group("المواقيت");
        String cm = p().getString("calc", "isna");
        one("calc", Ui.Icon.CLOCK, "طريقة الحساب").is(cm.equals("umm") ? "الفجر ١٨٫٥°" : "الفجر ١٥°")
                .picks(new Object[][]{{"umm", "أم القرى"}, {"isna", "ISNA"}}, cm, v -> put("calc", v));
        smart(one("iqama", Ui.Icon.MOSQUE, "اللحاق بالإقامة"), "iqama", true, null).sheet(s -> {
            for (int i = 0; i < 5; i++) {
                final int k = Day.FIVE[i], m = Smart.iqama(a, k);
                s.step(Day.NAMES[k], Ui.ar(m), m <= 5 ? null : () -> iqama(k, m - 5), m >= 30 ? null : () -> iqama(k, m + 5));
            }
            Day d = new Day();
            d.lat = p().getFloat("lat", 24.7136f); d.lon = p().getFloat("lon", 46.6753f);
            d.ensure(System.currentTimeMillis());
            int k = Math.max(0, Math.min(Day.FIVE.length - 1, p().getInt("iqama_seen", 3)));
            long t = d.at(Day.FIVE[k]);
            s.show(Day.NAMES[Day.FIVE[k]] + " بعد الأذان بـ" + Ui.ar(Smart.iqama(a, Day.FIVE[k])) + " دقيقة\nالأذان " + Ui.ar(Day.clockOf(t)) + "، والإقامة " + Ui.ar(Day.clockOf(t + Smart.iqama(a, Day.FIVE[k]) * 60_000L)));
            s.say("الدقائق بين الأذان والإقامة في مسجدك. بعد الأذان يظهر ما بقي على الإقامة، وأثناء السير بُعد المسجد الذي أمامك. تقدير تقريبي، ولا يُحسب للجمعة.");
        });
        group("الأذان");
        one("adhan", Ui.Icon.PLAY, "الأذان").picks(new Object[][]{{"full", "كامل"}, {"takbir", "التكبير"}, {"silent", "صامت"}}, p().getString("adhan", "full"), v -> put("adhan", v));
        float av = p().getFloat("adhan_vol", 1f);
        one("adhan_vol", Ui.Icon.SOUND, "الصوت").is("مع الأذكار").picks(new Object[][]{{"0.35", "منخفض"}, {"0.65", "متوسط"}, {"1", "عالٍ"}}, av < .5f ? "0.35" : av < .8f ? "0.65" : "1",
                v -> { p().edit().putFloat("adhan_vol", Float.parseFloat(v)).apply(); a.changed(); });
    }
    private void iqama(int prayer, int m) {
        int seen = 0;
        for (int i = 0; i < Day.FIVE.length; i++) if (Day.FIVE[i] == prayer) seen = i;
        p().edit().putInt("iqama_" + prayer, m).putInt("iqama_seen", seen).apply();   // the example is of the one just set
        a.changed();
    }

    private void quran() {
        group("القرآن");
        Khatma k = PanelService.live != null ? PanelService.live.khatmaPlayer() : new Khatma(a);
        org.json.JSONArray rs = k.complete();   // a khatma needs all 114 surahs
        one("reciter", Ui.Icon.MIC, "قارئ الختمة").is(k.reciterName()).sheet(s -> {
            String[] names = new String[rs.length()];
            int now = -1;
            for (int i = 0; i < names.length; i++) { names[i] = rs.optJSONObject(i).optString("name"); if (rs.optJSONObject(i).optString("id").equals(k.reciterId())) now = i; }
            s.list("ابحث عن قارئ", names, now, i -> { k.setReciter(rs.optJSONObject(i).optString("id")); a.changed(); });
        });
        String err = p().getString("k_err", "");
        bool(one("khatma", Ui.Icon.PLAY, "الختمة مع الرحلة"), "khatma_auto", true).is(p().getBoolean("khatma_auto", true) ? "تبدأ وحدها" : "تبدأ بالزر").sheet(s -> {
            s.say("وصلت إلى " + Ui.ar(k.percent()) + "٪، سورة " + k.surahName() + (k.done() > 0 ? "، وأتممت " + Ui.ar(k.done()) + " ختمة" : "") + ".");
            s.press("ابدأ من الفاتحة", false, () -> sure("يضيع موضعك الحالي في سورة " + k.surahName() + ". نبدأ من الفاتحة؟", "ابدأ", () -> { k.restart(); a.changed(); }));
            s.say("تبدأ إن لم يكن صوت آخر يعمل، وتتوقف بعد ٣ دقائق من الوقوف ثم تكمل. وتقف للمكالمة وأي صوت آخر وتكمل بعده. التلاوات من mp3quran.net وتحتاج إنترنت." + (err.isEmpty() ? "" : "\nآخر ما أوقفها: " + err));
        });
        one("wird", Ui.Icon.ROAD, "ورد الطريق").is(Wird.auto(a) ? "وحده في كل رحلة" : "ختمة بقدر رحلتك").go(to(KhatmaActivity.class));
        String src = Prefs.radioSource(a);
        float lat = p().getFloat("lat", 24.7136f), lon = p().getFloat("lon", 46.6753f);
        Object[] fm = Net.fmHere(a, lat, lon);
        String freq = fm == null ? "" : Ui.ar(String.format(Locale.US, "%.1f", ((Number) fm[1]).doubleValue()));
        one("radio", Ui.Icon.RADIO, "إذاعة القرآن").is(src.equals("net") ? "عبر الإنترنت" : freq.isEmpty() ? "FM" : "FM " + freq).sheet(s -> {
            s.pick("FM من راديو الشاشة", freq.isEmpty() ? "لا تردد معروف قربك" : fm[0] + " " + freq + (Boolean.TRUE.equals(fm[2]) ? "" : "، غير مؤكد"), src.equals("fm"), () -> put("radio", "fm"));
            s.pick("عبر الإنترنت", "", src.equals("net"), () -> put("radio", "net"));
            EditText in = s.field("تردد آخر هنا، مثل 100.0");
            s.press("احفظ التردد", false, () -> {
                double v = FormPage.num(in.getText().toString());
                if (v < 87.5 || v > 108) { toast("التردد بين 87.5 و108"); return; }
                Day here = new Day();
                here.lat = lat; here.lon = lon;
                String city = here.placeName().isEmpty() ? (fm != null ? (String) fm[0] : "موقعك") : here.placeName();
                Net.saveMine(a, city, lat, lon, (float) v);   // kept for this place (80 km around it), table or not
                toast("حُفظ " + Ui.ar(v) + " لـ" + city);
                a.changed();
            });
        });
        group("الأذكار");
        boolean snd = p().getBoolean("dua_sound", true);
        bool(one("dua_sound", Ui.Icon.PHONES, "صوت الأذكار"), "dua_sound", true).is(snd ? "صوت ونص" : "النص فقط").sheet(s -> {
            if (!Settings.canDrawOverlays(a)) s.press("أظهر البطاقة فوق التطبيقات أيضًا", false, this::overlays);
            s.say("يظهر النص في بطاقة كبيرة تذهب بانتهاء الصوت أو بلمسة. وأثناء إرشاد الملاحة تبقى ٨ ثوانٍ فقط. الصوت بمستوى صوت الأذان.");
        });
        String[] when = {"عند بدء الرحلة.", "مرة واحدة حين تبتعد ٤٠ كم عن البيت، ولا يعاد حتى ترجع ثم تبتعد من جديد.", "عند الوصول إلى البيت.", "حين تغادر البيت بعد ٥ دقائق أو أكثر فيه."};
        for (int i = 0; i < 4; i++) {
            String[] d = DUAS[i]; String at = when[i]; int icon = new int[]{Ui.Icon.CAR, Ui.Icon.MAP, Ui.Icon.HOUSE, Ui.Icon.DOOR}[i];
            boolean have = Sound.duaFile(a, d[0]).exists(), mute = !have && !Sound.hasDua(a, d[0]);
            one("dua_" + d[0], icon, d[1]).is(have ? "صوتك" : mute ? "بلا صوت" : "الصوت الأساسي").sheet(s -> {
                s.press("جرّبه الآن", true, () -> { if (PanelService.live != null) PanelService.live.testDua(d[0]); });
                s.press(have ? "استبدل تسجيلك" : mute ? "أضف صوتك" : "ضع تسجيلك مكانه", false, () -> a.choose(d[0]));
                if (have) s.press("احذف تسجيلك", false, () -> { Sound.duaFile(a, d[0]).delete(); a.changed(); });
                s.say(at + (!have && !mute ? " الصوت من elevenlabs.io." : "") + " تسجيلك يُحفظ داخل التطبيق ولا يُرفع إلى أي مكان.");
            });
        }
    }

    private void device() {
        group("التطبيقات");
        for (String[] d : new String[][]{{"bt_app", "تطبيق البلوتوث", "بلا تطبيق تُفتح إعدادات البلوتوث."}, {"radio_app", "تطبيق الراديو", "بلا تطبيق تُشغَّل الإذاعة عبر الإنترنت."}}) {
            boolean mine = !p().getString(d[0], "").isEmpty();
            one(d[0], d[0].equals("bt_app") ? Ui.Icon.BT : Ui.Icon.RADIO, d[1]).is(Device.label(a, d[0].equals("bt_app") ? Device.btApp(a) : Device.radioApp(a))).sheet(s -> {
                s.pick("تلقائي", "بحسب الشاشة", !mine, () -> { p().edit().remove(d[0]).apply(); a.changed(); });
                s.pick("تطبيق أختاره", mine ? Device.label(a, p().getString(d[0], "")) : "", mine, () -> a.startActivity(new Intent(a, AppsActivity.class).putExtra("pick", d[0])));
                s.say(d[2]);
            });
        }
        group("النظام");
        boolean may = Settings.canDrawOverlays(a);
        one("overlay", Ui.Icon.SHOW, "العرض فوق التطبيقات").is(may ? "ممنوح" : "ينقصه إذن").alert(!may).go(this::overlays);
        one("android", Ui.Icon.GEAR, "إعدادات أندرويد").is("الشبكة والصوت").go(() -> a.startActivity(new Intent(Settings.ACTION_SETTINGS)));
        one("launcher", Ui.Icon.APPS, "الواجهة الأصلية").is("تغيير شاشة البداية").go(() -> { try { a.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Exception e) { a.startActivity(new Intent(Settings.ACTION_SETTINGS)); } });
        one("guest", Ui.Icon.LOCK, "وضع الضيف").is("للورشة والمواقف").go(to(GuestActivity.class));
    }

    private void about() {
        boolean guest = Guest.on(a);
        String v;
        try { v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (Exception e) { v = "?"; }
        final String ver = v;
        if (!guest) {
            group("التحديث");
            String last = p().getString("upd_last", "");
            one("update", Ui.Icon.DOWNLOAD, "تحديث التطبيق").is("الإصدار " + ver).sheet(s -> {
                s.press("ابحث عن تحديث الآن", true, () -> new Thread(() -> Updater.check(a, true)).start());
                s.say("الإصدار " + ver + "." + (last.isEmpty() ? "" : "\nآخر محاولة: " + last));
            });
            if (Updater.unlocked(a)) {
                String ch = Updater.test(a) ? "test" : "stable";
                one("channel", Ui.Icon.PULSE, "قناة التحديث").is(ch.equals("test") ? "كل تعديل فور بنائه" : "ما جُرِّب واعتُمد").picks(new Object[][]{{"stable", "المستقرة"}, {"test", "التجريبية"}}, ch, x -> put("channel", x));
            } else one("channel", Ui.Icon.LOCK, "النسخة التجريبية").is("خاصة برقم سري").sheet(s -> {
                EditText n = s.field("الرقم السري");
                boolean[] busy = {false};
                s.press("افتح", true, () -> {
                    if (busy[0]) return;
                    if (Sealed.digits(n.getText().toString()).length() < Sealed.LEAST) { toast("الرقم غير مكتمل"); return; }
                    busy[0] = true;
                    toast("يُتحقق من الرقم، قد يأخذ ثواني…");
                    Updater.unlock(a, n.getText().toString(), ok -> {
                        busy[0] = false;
                        if (a.isDestroyed()) return;
                        if (ok) a.changed(); else toast("الرقم غير صحيح");
                    });
                });
                s.say("نسخة تصل قبل اعتمادها، ولا تُفتح إلا برقم صاحب التطبيق. يُكتب مرة واحدة على هذه الشاشة.");
            });
        }
        group("الدعم");
        String crash = guest ? "" : Crash.last(a);
        if (!crash.isEmpty()) one("crash", Ui.Icon.INFO, "آخر عطل").is("صوّره وأرسله").alert(true).sheet(s -> {
            s.press("امسح العطل", false, () -> { Crash.file(a).delete(); a.changed(); });
            s.put(s.raw(crash), -1, -2);
        });
        one("report", Ui.Icon.EDIT, "أبلغ عن مشكلة").is("رمز لجوالك").sheet(s -> {
            s.say("صوّر الرمز بجوالك، فيفتح واتساب برسالة جاهزة. اكتب ما حدث ثم اختر لمن ترسلها.");
            try { int q = a.px(44); s.put(new Qr.Look(a, new Qr(Report.link(a).getBytes("UTF-8")), q), -2, -2); } catch (Exception e) { s.say("تعذر رسم الرمز: صوّر السطور أدناه."); }
            s.put(s.raw(Report.text(a)), -1, -2);
            s.say("لا يرسل التطبيق شيئًا من نفسه، وليس في الرسالة موقعك ولا رقم جهازك.");
        });
        one("diag", Ui.Icon.PULSE, "التشخيص").is("ما يعمل وما تعطل").go(to(DiagActivity.class));
        if (!guest) {
            one("why", Ui.Icon.WHY, "لماذا حدث؟").is("القرارات وأسبابها").go(to(WhyActivity.class));
            one("setup", Ui.Icon.SCREEN, "أعد إعداد الشاشة").is("خطوة بخطوة").go(() -> { p().edit().putInt("setup_step", 1).apply(); to(SetupActivity.class).run(); });
        }
        one("about", Ui.Icon.CAR, "عن سيارتك").is("الحقوق والمصادر").sheet(s -> s.say("الإصدار " + ver + ". التحديثات من github.com/Saqaby/Saqaby-UrCar\n© ٢٠٢٦ سلمان الصقعبي. جميع الحقوق محفوظة.\nالطقس Open-Meteo.com، حدود السرعة والخريطة © OpenStreetMap، المدن GeoNames.org، الخط IBM Plex Sans Arabic، التلاوات mp3quran.net."));
    }
}
