package sa.urcar.home;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** «الإعدادات»: the navigation app, the driver's side, day/night, the Quran radio, Android's settings, the update. */
public class SettingsActivity extends Activity {
    private LinearLayout list, side, content;
    private ScrollView body;
    private Ui.Theme th;
    private Round.Page page;
    private Round.Masonry cards;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.palette(this);
        th = new Ui.Theme(false);
        if (Ui.youth()) {   // «العصري»: the sections on the dock, the chosen one's cards in two columns over it
            page = new Round.Page(this, th, this::finish);
            body = new ScrollView(this);
            int g = Math.round(2 * page.u);
            body.setPadding(g, g, g, 0);
            body.setClipToPadding(false);
            cards = new Round.Masonry(this, g);
            body.addView(cards, new FrameLayout.LayoutParams(-1, -2));
            page.stage.addView(body, new FrameLayout.LayoutParams(-1, -1));
            setContentView(page);
            return;
        }
        // the sections down the side (the start, RTL), the chosen one's cards beside them
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(28, 32, 28, 28);
        // the sections in a column that scrolls when the screen is too short for them all (a colleague's small screen
        // showed three, and «الجهاز والتطبيقات» could not be reached); on a tall one it fills it as before, «رجوع» at its foot
        ScrollView sideScroll = new ScrollView(this);
        sideScroll.setFillViewport(true);
        sideScroll.setBackgroundColor(th.panel);
        sideScroll.addView(side, new FrameLayout.LayoutParams(-1, -2));
        root.addView(sideScroll, new LinearLayout.LayoutParams(300, -1));
        body = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(32, 12, 32, 40);
        body.addView(content);
        root.addView(body, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);
    }
    /** This page while it is in front (the du'a's card lies in it when tried from here). */
    static android.view.ViewGroup front;
    @Override protected void onResume() { super.onResume(); front = findViewById(android.R.id.content); build(); }
    @Override protected void onPause() { front = null; DuaCard.drop(); super.onPause(); }

    private String pending = "";
    /** The chosen recording is copied into the app, so it plays without the file or the flash drive. */
    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != 7 || result != RESULT_OK || data == null || data.getData() == null || pending.isEmpty()) return;
        java.io.File to = Sound.duaFile(this, pending);
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData());
             java.io.OutputStream out = new java.io.FileOutputStream(to)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            Toast.makeText(this, "حُفظ الصوت", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            to.delete();
            Toast.makeText(this, "لم يُحفظ: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
        build();
    }

    /** The sections, each a tab of the side list: what the driver sees, the road, the Quran and the sounds, the screen, about. */
    private static final String[][] TABS = {{"screen", "الشاشة"}, {"road", "الملاحة والطريق"}, {"quran", "القرآن والأذكار"}, {"smart", "المزايا الذكية"}, {"device", "الجهاز والتطبيقات"}, {"about", "عن التطبيق"}};

    private void build() {
        String tab = Prefs.of(this).getString("set_tab", "screen");
        if (!shown(tab)) tab = "screen";
        if (page != null) tabs(tab); else {
        side.removeAllViews();
        TextView title = Ui.text(this, 32, Ui.display(this), th.fg);
        title.setText("الإعدادات");
        side.addView(title, new LinearLayout.LayoutParams(-2, -2) {{ bottomMargin = 24; }});
        for (String[] t : TABS) {
            if (!shown(t[0])) continue;
            boolean on = t[0].equals(tab);
            TextView b = Ui.text(this, 24, Ui.medium(this), on ? th.sandInk : th.fg);
            b.setText(t[1]);
            b.setPadding(24, 18, 24, 18);
            b.setBackground(on ? Ui.box(th.sand, 0, 14) : null);
            b.setOnClickListener(v -> { Prefs.put(this, "set_tab", t[0]); body.scrollTo(0, 0); build(); });
            side.addView(b, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = 6; }});
        }
        side.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1));
        TextView back = chip("رجوع", false, this::finish);
        back.setGravity(android.view.Gravity.CENTER);
        side.addView(back, new LinearLayout.LayoutParams(-1, -2));

        content.removeAllViews();
        }
        switch (tab) {
            case "road": road(); break;
            case "quran": quran(); break;
            case "smart": smart(); break;
            case "device": device(); break;
            case "about": about(); break;
            default: screen();
        }
    }

    /** A guest finds the look and the fault report; the rest tells of the owner, or changes what is his. */
    private boolean shown(String tab) { return !Guest.on(this) || tab.equals("screen") || tab.equals("about"); }

    private void screen() {
        if (Guest.on(this)) {
            head("وضع الضيف يعمل");
            LinearLayout gu = grid();
            gu.addView(chip("أنهِه برمزك", true, () -> startActivity(new Intent(this, GuestActivity.class))));
            list.addView(gu);
            list.addView(note("بقية الإعدادات تعود بعد إنهائه."));
        }
        head("التصميم");
        LinearLayout st = grid();
        for (String[] o : new String[][]{{"classic", "الكلاسيكي"}, {"youth", "العصري"}})
            st.addView(chip(o[1], Ui.style.equals(o[0]), () -> { Prefs.of(this).edit().putString("style", o[0]).putString("palette", Ui.palette).apply(); Ui.palette(this); changed(); recreate(); }));
        list.addView(st);
        list.addView(note("بناء الشاشة. الكلاسيكي: بطاقات في عمودين. العصري: السرعة دائرة كبيرة في الوسط والبوصلة إطارها، وحولها البطاقات، والأزرار شريط في الأسفل."));

        head("الألوان");
        LinearLayout pal = grid();
        String pc = Ui.palette;
        for (String[] o : new String[][]{{"gold", "الذهبي"}, {"silver", "الفضي"}, {"copper", "النحاسي"}, {"burgundy", "العنابي"}, {"green", "الأخضر"}, {"vivid", "الزاهي"}})
            pal.addView(chip(o[1], pc.equals(o[0]), () -> { Prefs.of(this).edit().putString("style", Ui.style).putString("palette", o[0]).apply(); Ui.palette(this); changed(); recreate(); }));
        list.addView(pal);
        list.addView(note("ألوان الواجهة كلها: الخلفية والبطاقات واللون البارز، في النهار والليل. وكلها تصلح للتصميمين. «الزاهي»: لكل بطاقة لونها."));

        head("جهة السائق");
        LinearLayout side = grid();
        String s = Prefs.side(this);
        side.addView(chip("يسار", s.equals("left"), () -> { Prefs.put(this, "side", "left"); changed(); }));
        side.addView(chip("يمين", s.equals("right"), () -> { Prefs.put(this, "side", "right"); changed(); }));
        list.addView(side);

        head("الترحيب عند التشغيل");
        boolean gr = Prefs.of(this).getBoolean("greet", true);
        LinearLayout gg = grid();
        gg.addView(chip("يظهر", gr, () -> { Prefs.of(this).edit().putBoolean("greet", true).apply(); build(); }));
        gg.addView(chip("لا يظهر", !gr, () -> { Prefs.of(this).edit().putBoolean("greet", false).apply(); build(); }));
        gg.addView(chip("اعرضه الآن", false, () -> { PanelService.greetDue = true; finish(); }));
        list.addView(gg);
        list.addView(note("شاشة «سيارتك»: التحية والتاريخ ودعاء الركوب والصلاة القادمة، ست ثوانٍ، حين تعمل الشاشة أو تستيقظ بعد ١٠ دقائق من السكون. لمسها يتخطاها."));

        head("المظهر");
        LinearLayout look = grid();
        String t = Prefs.theme(this);
        look.addView(chip("تلقائي (نهاري من الشروق إلى المغرب)", t.equals("auto"), () -> { Prefs.put(this, "theme", "auto"); changed(); }));
        look.addView(chip("نهاري", t.equals("light"), () -> { Prefs.put(this, "theme", "light"); changed(); }));
        look.addView(chip("ليلي", t.equals("dark"), () -> { Prefs.put(this, "theme", "dark"); changed(); }));
        list.addView(look);

        if (Ui.youth()) {
            head("تخفيف الدائرة بعد العشاء");
            toggle("dimwheel", true, null);
            list.addView(note("في الوضع الليلي تغمق دائرة السرعة قليلًا بالتدريج خلال ساعة من أذان العشاء، وتبقى كذلك حتى الشروق، فلا تبهر العين في الطريق المظلم."));
        }
    }

    private void road() {
        head("تطبيق الملاحة");
        LinearLayout navRow = grid();
        String nav = Prefs.nav(this);
        for (String[] n : Prefs.NAV) {
            if (!Prefs.installed(this, n[0])) continue;
            navRow.addView(chip(n[1], n[0].equals(nav), () -> { Prefs.put(this, "nav", n[0]); changed(); }));
        }
        final String hud = Prefs.hudhud(this);   // found by its name on the screen
        if (!hud.isEmpty()) navRow.addView(chip("هدهد", hud.equals(nav), () -> { Prefs.put(this, "nav", hud); changed(); }));
        list.addView(navRow);

        String seen;
        synchronized (NotiListener.navSeen) { seen = String.join("\n", NotiListener.navSeen); }
        list.addView(note("تنبيهات الطريق من تطبيق الملاحة (كاميرا، سرعة، مطب…) تظهر في السطر البرتقالي إن كتبها في إشعاراته. آخر ما أرسله:\n"
                + (seen.isEmpty() ? "لا شيء بعد: شغّل الملاحة إلى وجهة ثم ارجع هنا." : seen)));

        head("الوجهات السريعة");
        LinearLayout dest = grid();
        for (String[] d : new String[][]{{"home", "البيت"}, {"work", "العمل"}}) {
            boolean saved = Prefs.of(this).getFloat(d[0] + "_lat", 999) < 90;
            dest.addView(chip("احفظ موقعي الآن كـ" + d[1] + (saved ? " (محفوظ)" : ""), saved, () -> {
                PanelService.placeNow();
                Prefs.of(this).edit().putFloat(d[0] + "_lat", Prefs.of(this).getFloat("lat", 999)).putFloat(d[0] + "_lon", Prefs.of(this).getFloat("lon", 999)).apply();
                Toast.makeText(this, "حُفظ " + d[1] + " على موقع السيارة الآن", Toast.LENGTH_SHORT).show();
                build();
            }));
            if (saved && !Guest.on(this)) dest.addView(chip("عدّل نقطة " + d[1], false, () -> startActivity(PinActivity.of(this, d[0]))));
        }
        list.addView(dest);
        list.addView(note("قف عند البيت أو العمل واضغط الزر، فيُحفظ موقع السيارة من GPS."));

        head("حد السرعة للطريق");
        boolean limOn = Prefs.of(this).getBoolean("limit_on", true);
        LinearLayout lr = grid();
        lr.addView(chip("يظهر", limOn, () -> { Prefs.of(this).edit().putBoolean("limit_on", true).apply(); build(); }));
        lr.addView(chip("لا يظهر", !limOn, () -> { Prefs.of(this).edit().putBoolean("limit_on", false).apply(); build(); }));
        list.addView(lr);
        list.addView(note("لوحة بجانب السرعة، وتحمرّ السرعة إذا تجاوزتها. من خرائط OpenStreetMap للطرق الرئيسية في الخليج، محفوظة في التطبيق وتعمل بلا إنترنت، وتُحدَّث شهريًا. ليست كل الطرق فيها حدودها، وقد لا تطابق اللوحات: المرجع لوحات الطريق."));

        head("رحلاتي");
        TextView log = note("…");
        list.addView(log);
        tripLog(log);
        if (!Guest.on(this)) {
            LinearLayout lg = grid();
            lg.addView(chip("رحلاتي", false, () -> startActivity(new Intent(this, TripsActivity.class))));
            lg.addView(chip("جواز السفر", false, () -> startActivity(new Intent(this, PassportActivity.class))));
            list.addView(lg, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 8; }});
        }

    }

    private void quran() {
        head("إذاعة القرآن");
        LinearLayout radio = grid();
        String r = Prefs.radioSource(this);
        radio.addView(chip("FM من راديو الشاشة", r.equals("fm"), () -> { Prefs.put(this, "radio", "fm"); changed(); }));
        radio.addView(chip("عبر الإنترنت", r.equals("net"), () -> { Prefs.put(this, "radio", "net"); changed(); }));
        list.addView(radio);
        float lat = Prefs.of(this).getFloat("lat", 24.7136f), lon = Prefs.of(this).getFloat("lon", 46.6753f);
        Object[] fm = Net.fmHere(this, lat, lon);
        TextView fmInfo = note(fm == null ? "لا تردد معروف قرب موقعك؛ الزر يشغّل الإذاعة عبر الإنترنت. اكتب التردد هنا ليُحفظ لهذا المكان:"
                : "التردد هنا (" + fm[0] + "): " + Ui.ar(String.format(java.util.Locale.US, "%.1f", ((Number) fm[1]).doubleValue()))
                + (Boolean.TRUE.equals(fm[2]) ? "" : "، غير مؤكد. صحّحه إن لم يكن الإذاعة:"));
        list.addView(fmInfo);
        LinearLayout fix = grid();
        EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        in.setHint("مثل 100.0");
        in.setTextSize(24);
        fix.addView(in, new LinearLayout.LayoutParams(260, -2));
        fix.addView(chip("حفظ", false, () -> {
            float v;
            try { v = Float.parseFloat(in.getText().toString().replace('٫', '.')); } catch (Exception e) { v = 0; }
            if (v < 87.5f || v > 108f) { Toast.makeText(this, "التردد بين 87.5 و108", Toast.LENGTH_SHORT).show(); return; }
            Day here = new Day();
            here.lat = lat; here.lon = lon;
            String city = here.placeName().isEmpty() ? (fm != null ? (String) fm[0] : "موقعك") : here.placeName();
            Net.saveMine(this, city, lat, lon, v);   // kept for this place (80 km around it), table or not
            Toast.makeText(this, "حُفظ " + Ui.ar(v) + " لـ" + city, Toast.LENGTH_SHORT).show();
            changed();
        }));
        list.addView(fix);

        head("ختمة السيارة");
        Khatma k = PanelService.live != null ? PanelService.live.khatmaPlayer() : new Khatma(this);
        list.addView(note("وصلت إلى " + Ui.ar(k.percent()) + "٪، سورة " + k.surahName() + (k.done() > 0 ? "، وأتممت " + Ui.ar(k.done()) + " ختمة" : "") + ". القارئ: " + k.reciterName() + "."));
        LinearLayout kr = grid();
        kr.addView(chip("تغيير القارئ", false, () -> {
            org.json.JSONArray rs = k.complete();   // a khatma needs all 114 surahs
            String[] names = new String[rs.length()];
            for (int i = 0; i < rs.length(); i++) names[i] = rs.optJSONObject(i).optString("name");
            new android.app.AlertDialog.Builder(this).setTitle("القارئ").setItems(names, (d, i) -> { k.setReciter(rs.optJSONObject(i).optString("id")); build(); }).show();
        }));
        boolean ka = Prefs.of(this).getBoolean("khatma_auto", true);
        kr.addView(chip("تبدأ وحدها مع الرحلة", ka, () -> { Prefs.of(this).edit().putBoolean("khatma_auto", true).apply(); build(); }));
        kr.addView(chip("بالزر فقط", !ka, () -> { Prefs.of(this).edit().putBoolean("khatma_auto", false).apply(); build(); }));
        list.addView(kr);
        LinearLayout kr2 = grid();
        if (!Guest.on(this)) kr2.addView(chip("على قدر الطريق", Wird.auto(this), () -> startActivity(new Intent(this, KhatmaActivity.class))));
        kr2.addView(chip("ابدأ من الفاتحة", false, () -> { k.restart(); build(); }));
        list.addView(kr2, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});
        String kerr = Prefs.of(this).getString("k_err", "");
        if (!kerr.isEmpty()) list.addView(note("آخر ما أوقف الختمة: " + kerr));
        list.addView(note("تبدأ مع الرحلة إن لم يكن صوت آخر يعمل، وتتوقف بعد ٣ دقائق من الوقوف، وتكمل حين تتحرك. تقف مع المكالمة أو أي صوت آخر (مقطع، موسيقى الجوال، إشعار) وتكمل وحدها بعد انتهائه، راجعةً ٣ ثوانٍ. وإن بقيت تنتظر فزرها يكملها. التلاوات من mp3quran.net وتحتاج إنترنت."));

        head("طريقة حساب المواقيت");
        LinearLayout calc = grid();
        String cm = Prefs.of(this).getString("calc", "isna");
        calc.addView(chip("الجمعية الإسلامية لأمريكا الشمالية (ISNA)", cm.equals("isna"), () -> { Prefs.put(this, "calc", "isna"); changed(); }));
        calc.addView(chip("تقويم أم القرى", cm.equals("umm"), () -> { Prefs.put(this, "calc", "umm"); changed(); }));
        list.addView(calc);
        list.addView(note(cm.equals("umm") ? "أم القرى: الفجر والشمس ١٨٫٥° تحت الأفق، والعشاء بعد المغرب بـ٩٠ دقيقة (وفي رمضان ١٢٠). المعتمد في السعودية."
                : "ISNA: الفجر والعشاء والشمس ١٥° تحت الأفق. الظهر والعصر والمغرب واحدة في الطريقتين."));

        head("الأذان في السيارة");
        LinearLayout ad = grid();
        String am = Prefs.of(this).getString("adhan", "full");
        ad.addView(chip("كاملًا", am.equals("full"), () -> { Prefs.put(this, "adhan", "full"); build(); }));
        ad.addView(chip("التكبير الأول فقط", am.equals("takbir"), () -> { Prefs.put(this, "adhan", "takbir"); build(); }));
        ad.addView(chip("بلا صوت (الشريط فقط)", am.equals("silent"), () -> { Prefs.put(this, "adhan", "silent"); build(); }));
        list.addView(ad);
        LinearLayout vol = grid();
        float av = Prefs.of(this).getFloat("adhan_vol", 1f);
        for (Object[] v : new Object[][]{{"منخفض", .35f}, {"متوسط", .65f}, {"عالٍ", 1f}}) {
            float f = (Float) v[1];
            vol.addView(chip("الصوت " + v[0], Math.abs(av - f) < .01, () -> { Prefs.of(this).edit().putFloat("adhan_vol", f).apply(); build(); }));
        }
        list.addView(vol, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});

        head("أصوات الأذكار");
        list.addView(note("ذكر الركوب عند بدء الرحلة، ودعاء السفر مرة واحدة حين تبتعد ٤٠ كم عن البيت (ولا يُعاد حتى ترجع دون ٤٠ كم ثم تبتعد من جديد)، ودعاء دخول المنزل عند الوصول إليه، ودعاء الخروج منه حين تغادره بعد ٥ دقائق أو أكثر (بطاقة بلا صوت ١٣ ثانية، ما لم تضف صوتك). ومع الصوت يظهر النص في بطاقة كبيرة تذهب بانتهائه أو بلمسة. وأثناء إرشاد الملاحة تبقى ٨ ثوانٍ فقط."));
        if (!Settings.canDrawOverlays(this)) {
            LinearLayout ov = grid();
            ov.addView(chip("أظهر البطاقة فوق التطبيقات الأخرى أيضًا (إذن)", false, () -> {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); }
                catch (Exception e) { Toast.makeText(this, "فعّل «العرض فوق التطبيقات» لسيارتك من إعدادات أندرويد", Toast.LENGTH_LONG).show(); }
            }));
            list.addView(ov);
        }
        LinearLayout du = grid();
        for (String[] d : new String[][]{{"riding", "ذكر الركوب"}, {"travel", "دعاء السفر"}, {"home", "دعاء دخول المنزل"}, {"leave", "دعاء الخروج من المنزل"}}) {
            boolean have = Sound.duaFile(this, d[0]).exists();
            du.addView(chip(have ? d[1] + ": صوتك (استبدله)" : d[1] + (d[0].equals("leave") ? ": بلا صوت (أضف صوتك)" : ": الصوت الأساسي (استبدله بصوتك)"), have, () -> {
                pending = d[0];
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
                try { startActivityForResult(i, 7); } catch (Exception e) { Toast.makeText(this, "لا يوجد مدير ملفات لاختيار الصوت", Toast.LENGTH_LONG).show(); }
            }));
        }
        list.addView(du);
        LinearLayout du2 = grid();
        boolean on = Prefs.of(this).getBoolean("dua_sound", true);
        du2.addView(chip("الصوت يعمل", on, () -> { Prefs.of(this).edit().putBoolean("dua_sound", true).apply(); build(); }));
        du2.addView(chip("بلا صوت (النص فقط)", !on, () -> { Prefs.of(this).edit().putBoolean("dua_sound", false).apply(); build(); }));
        for (String[] d : new String[][]{{"riding", "ذكر الركوب"}, {"travel", "دعاء السفر"}, {"home", "دعاء دخول المنزل"}, {"leave", "دعاء الخروج من المنزل"}})
            du2.addView(chip("جرّب " + d[1], false, () -> { if (PanelService.live != null) PanelService.live.testDua(d[0]); }));
        list.addView(du2, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});
        LinearLayout du3 = grid();
        for (String[] d : new String[][]{{"riding", "ذكر الركوب"}, {"travel", "دعاء السفر"}, {"home", "دعاء دخول المنزل"}, {"leave", "دعاء الخروج من المنزل"}})
            if (Sound.duaFile(this, d[0]).exists())
                du3.addView(chip(d[0].equals("leave") ? "احذف صوت " + d[1] : "أرجع " + d[1] + " إلى الصوت الأساسي", false, () -> { Sound.duaFile(this, d[0]).delete(); build(); }));
        if (du3.getChildCount() > 0) list.addView(du3, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});
        list.addView(note("في التطبيق ثلاثة أصوات أساسية. ولك أن تستبدل أيًّا منها بتسجيل على الشاشة، فيُحفظ داخل التطبيق ولا يُرفع إلى أي مكان. الصوت بمستوى صوت الأذان."));

    }

    /** يعمل / متوقف for one of the five extras. */
    private void toggle(String key, boolean def, Runnable after) {
        boolean on = Smart.on(this, key, def);
        LinearLayout g = grid();
        g.addView(chip("يعمل", on, () -> { Smart.set(this, key, true); if (after != null) after.run(); build(); }));
        g.addView(chip("متوقف", !on, () -> { Smart.set(this, key, false); if (after != null) after.run(); build(); }));
        list.addView(g);
    }

    private void smart() {
        head("توقّع الوجهة");
        toggle("predict", true, null);
        list.addView(note("عند بدء الرحلة يظهر سطر ذهبي تحت السرعة: «إلى العمل؟»، وضغطة واحدة تبدأ المسار في تطبيق الملاحة. التوقع من رحلاتك السابقة من المكان نفسه في مثل هذا اليوم والساعة، ويحتاج رحلتين متشابهتين على الأقل. قبل ذلك: من البيت صباح أيام العمل إلى العمل، ومن العمل بعد الظهر إلى البيت. يختفي السطر بعد ٤٥ ثانية."));

        head("الاختصار المتغير");
        LinearLayout sh = grid();
        String mode = Shortcut.mode(this);
        sh.addView(chip("يتغير بحسب اللحظة", mode.equals("auto"), () -> { Prefs.put(this, "short", "auto"); build(); }));
        for (String[] p : Shortcut.PINS) sh.addView(chip(p[1], mode.equals(p[0]), () -> { Prefs.put(this, "short", p[0]); build(); }));
        sh.addView(chip("لا يظهر", mode.equals("off"), () -> { Prefs.put(this, "short", "off"); build(); }));
        list.addView(sh);
        list.addView(note("السطر الذهبي نفسه: يعرض اختصارًا واحدًا يناسب وقوفك، مثل حفظ مكان السيارة بعد رحلة، أو المحفوظ من التلاوات عند انقطاع الإنترنت. أو ثبّت مكانه ما تختاره، فيظهر وأنت واقف. توقّع الوجهة والتذكيرات يظهران فيه في كل حال."));

        head("أماكني المتكررة");
        toggle("places", true, null);
        java.util.List<Object[]> ps = Smart.places(this);
        if (!ps.isEmpty()) {
            LinearLayout g = grid();
            for (Object[] pl : ps) {
                final int idx = (Integer) pl[0];
                g.addView(chip(Smart.placeLabel(pl) + " (" + Ui.ar(pl[2]) + ")", !((String) pl[1]).isEmpty(), () -> {
                    EditText in = new EditText(this);
                    in.setText((String) pl[1]);
                    in.setHint("مثل: النادي، بيت الوالد");
                    in.setTextSize(26);
                    new android.app.AlertDialog.Builder(this).setTitle("اسم المكان").setView(in)
                            .setPositiveButton("حفظ", (d, w) -> { Smart.edit(this, idx, in.getText().toString(), false, false); build(); })
                            .setNegativeButton("احذفه", (d, w) -> { Smart.edit(this, idx, null, true, false); build(); }).show();
                }));
            }
            list.addView(g, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 12; }});
        }
        if (Prefs.of(this).getFloat("home_lat", 999) < 90 && !Guest.on(this)) {
            LinearLayout ring = grid();
            for (int km : new int[]{0, 1, 2, 3, 4, 5})
                ring.addView(chip(km == 0 ? "احفظ الكل" : Ui.ar(km) + " كم", Smart.ring(this) == km, () -> { Prefs.of(this).edit().putInt("places_ring", km).apply(); build(); }));
            list.addView(note("ما حول البيت لا يُحفظ ولا يُقترح، ضمن:"));
            list.addView(ring);
        }
        list.addView(note("المكان الذي تقف عنده ٥ مرات أو أكثر (غير البيت والعمل) يصير وجهة: تظهر نجمة بجانب الوجهات تفتح قائمتها، وتسألك الشاشة عن اسمه مرة واحدة وأنت واقف عنده. اضغط مكانًا هنا لتسميته أو حذفه. المكان الذي سمّيته يبقى ولو كان قرب البيت. الأماكن والرحلات تبقى على الشاشة فقط."
                + (ps.isEmpty() ? " لا أماكن بعد." : "")));

        head("اللحاق بالصلاة");
        toggle("iqama", true, null);
        LinearLayout iq = grid();
        for (int i = 0; i < 5; i++) {
            final int k = Day.FIVE[i];
            final int m = Smart.iqama(this, k);
            iq.addView(chip(Day.NAMES[k] + " " + Ui.ar(m), false, () -> { Prefs.of(this).edit().putInt("iqama_" + k, m >= 30 ? 5 : m + 5).apply(); build(); }));
        }
        list.addView(iq, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 12; }});
        list.addView(note("بعد الأذان يصير الشريط: «العصر: الإقامة بعد ٨ دقائق». وإن كنت تسير وأمامك مسجد يظهر: «الإقامة بعد ٨ دقائق، والمسجد على نحو ٤ دقائق». الأرقام أعلاه دقائق الانتظار بين الأذان والإقامة: اضغط الصلاة لتغييرها بحسب مسجدك (من ٥ إلى ٣٠). التقدير تقريبي، ولا يُحسب للجمعة."));

        head("إيماءات الصوت");
        toggle("gestures", true, null);
        list.addView(note("في الشاشة الرئيسية بإصبعين معًا في أي مكان: لمسة توقف الصوت أو تعيده (الختمة، الإذاعة، التلاوة، أو تطبيق الصوت)، وسحبة إلى اليسار للمقطع التالي وإلى اليمين للسابق. لا تحتاج النظر إلى الشاشة."));

        head("الشريط العائم فوق الملاحة");
        boolean may = Settings.canDrawOverlays(this);
        toggle("strip", false, () -> {
            if (PanelService.live != null) PanelService.live.stripReset();
            if (Smart.on(this, "strip", false) && !Settings.canDrawOverlays(this))
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); }
                catch (Exception e) { Toast.makeText(this, "فعّل «العرض فوق التطبيقات» لسيارتك من إعدادات أندرويد", Toast.LENGTH_LONG).show(); }
        });
        LinearLayout sg = grid();
        sg.addView(chip("أعده إلى مكانه الأول", false, () -> { Strip.resetPlace(this); if (PanelService.live != null) PanelService.live.stripReset(); Toast.makeText(this, "أُعيد", Toast.LENGTH_SHORT).show(); }));
        list.addView(sg, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 12; }});
        list.addView(note((Smart.on(this, "strip", false) && !may ? "ينقصه إذن «العرض فوق التطبيقات»: اضغط «يعمل» مرة أخرى لفتح صفحته. " : "")
                + "حين تفتح تطبيق الملاحة من الشاشة الرئيسية يبقى فوقه شريط صغير: السرعة وحدّها، والصلاة القادمة، وزر الصوت. لمسه يرجع إلى الشاشة الرئيسية، وسحبه ينقله إلى حيث لا يغطي شيئًا."));
    }

    private void device() {
        head("تطبيقا البلوتوث والراديو");
        LinearLayout ap = grid();
        for (String[] d : new String[][]{{"bt_app", "البلوتوث"}, {"radio_app", "الراديو"}}) {
            String now = d[0].equals("bt_app") ? Device.btApp(this) : Device.radioApp(this);
            ap.addView(chip(d[1] + ": " + Device.label(this, now) + " (غيّره)", false,
                    () -> startActivity(new Intent(this, AppsActivity.class).putExtra("pick", d[0]))));
        }
        list.addView(ap);
        if (!Prefs.of(this).getString("bt_app", "").isEmpty() || !Prefs.of(this).getString("radio_app", "").isEmpty()) {
            LinearLayout ap2 = grid();
            ap2.addView(chip("ارجع للاختيار التلقائي", false, () -> { Prefs.of(this).edit().remove("bt_app").remove("radio_app").apply(); build(); }));
            list.addView(ap2, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});
        }
        list.addView(note("يُختاران تلقائيًا بحسب الشاشة، فإن أخطأ الاختيار فاختر التطبيق الصحيح. بلا تطبيق بلوتوث تُفتح إعدادات البلوتوث، وبلا راديو تُشغَّل الإذاعة عبر الإنترنت."));

        head("الجهاز والتحديثات");
        LinearLayout dev = grid();
        dev.addView(chip("إعدادات أندرويد", false, () -> startActivity(new Intent(Settings.ACTION_SETTINGS))));
        dev.addView(chip("الواجهة الأصلية", false, () -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
        dev.addView(chip("تحديث الآن", false, () -> new Thread(() -> Updater.check(this, true)).start()));
        list.addView(dev);
        boolean test = Prefs.of(this).getString("channel", "stable").equals("test");
        LinearLayout ch = grid();
        ch.addView(chip("التحديثات: المستقرة", !test, () -> { Prefs.put(this, "channel", "stable"); build(); }));
        ch.addView(chip("التحديثات: التجريبية", test, () -> { Prefs.put(this, "channel", "test"); build(); }));
        list.addView(ch, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 12; }});
        list.addView(note(test ? "التجريبية: كل تعديل يصل فور بنائه، للتجربة قبل الجميع." : "المستقرة: لا يصل إلا ما جُرِّب واعتُمد."));
        String upd = Prefs.of(this).getString("upd_last", "");
        if (!upd.isEmpty()) list.addView(note("آخر محاولة تحديث: " + upd));
        String crash = Crash.last(this);
        if (!crash.isEmpty()) {
            list.addView(note("آخر عطل أوقف التطبيق (صوّره وأرسله لصاحب التطبيق):"));
            TextView cr = Ui.text(this, 15, Ui.regular(this), th.fg);
            cr.setSingleLine(false);
            cr.setTextDirection(View.TEXT_DIRECTION_LTR);
            cr.setText(crash);
            cr.setPadding(16, 12, 16, 12);
            cr.setBackground(Ui.box(th.panel, th.line, 12));
            list.addView(cr, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout cl = grid();
            cl.addView(chip("امسح العطل", false, () -> { Crash.file(this).delete(); build(); }));
            list.addView(cl, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 8; }});
        }
    }

    private void about() {
        head("خدماتي");
        LinearLayout hub = grid();
        hub.addView(chip("التشخيص", false, () -> startActivity(new Intent(this, DiagActivity.class))));
        if (!Guest.on(this)) hub.addView(chip("لماذا حدث هذا؟", false, () -> startActivity(new Intent(this, WhyActivity.class))));
        if (!Guest.on(this)) hub.addView(chip("أعد إعداد الشاشة", false, () -> { Prefs.of(this).edit().putInt("setup_step", 1).apply(); startActivity(new Intent(this, SetupActivity.class)); }));
        hub.addView(chip("كل الخدمات", false, () -> startActivity(new Intent(this, HubActivity.class))));
        list.addView(hub);

        head("أبلغ عن مشكلة");
        try {
            LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(-2, -2);
            ql.gravity = android.view.Gravity.CENTER_HORIZONTAL; ql.topMargin = 8; ql.bottomMargin = 8;
            list.addView(new Qr.Look(this, new Qr(Report.link(this).getBytes("UTF-8")), Math.min(430, Math.round(getResources().getDisplayMetrics().widthPixels * .38f))), ql);
        } catch (Exception e) { list.addView(note("تعذر رسم الرمز: صوّر السطور أدناه.")); }
        list.addView(note("صوّر الرمز بكاميرا جوالك: يفتح واتساب برسالة جاهزة فيها السطور أدناه. اكتب فيها ما حدث، ثم اختر لمن ترسلها."));
        TextView what = Ui.text(this, 17, Ui.regular(this), th.fg);
        what.setSingleLine(false);
        what.setTextDirection(View.TEXT_DIRECTION_LTR);
        what.setText(Report.text(this));
        list.addView(what, new LinearLayout.LayoutParams(-1, -2));
        list.addView(note("لا يرسل التطبيق شيئًا من نفسه، وليس في الرسالة موقعك ولا رحلاتك ولا رقم جهازك."));

        head("عن التطبيق");
        String v;
        try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { v = "?"; }
        list.addView(note("الإصدار " + v + ". التحديثات من github.com/Saqaby/Saqaby-UrCar"));
        list.addView(note("© ٢٠٢٦ سلمان الصقعبي. جميع الحقوق محفوظة."));
        list.addView(note("الطقس Open-Meteo.com، حدود السرعة والخريطة © OpenStreetMap، المدن GeoNames.org، الخط IBM Plex Sans Arabic، التلاوات mp3quran.net."));
    }

    /** «هذا الشهر: ٤٢ رحلة، ١٢٣٠ كم، ٣١ ساعة» and the month before, from the trips kept on the screen. */
    private void tripLog(TextView into) {
        if (Guest.on(this)) { into.setText("لا تظهر في وضع الضيف."); return; }
        Store.read(this, d -> new double[][]{Journal.month(d, 0), Journal.month(d, 1)}, r -> {
            String[] lbl = {"هذا الشهر", "الشهر الماضي"};
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < 2; k++) {
                if (k > 0) b.append("\n");
                b.append(lbl[k]).append(": ");
                if (r == null || r[k][0] == 0) b.append("لا رحلات بعد");
                else b.append(TripsActivity.trips((int) r[k][0])).append("، ").append(Odo.text(this, r[k][1])).append("، ").append(Ui.remaining((long) r[k][2] / 1000));
            }
            into.setText(b.append("\nتنتهي الرحلة بوقوف ٢٥ دقيقة أو أكثر، وتبقى على الشاشة فقط."));
        });
    }

    private void changed() {
        if (PanelService.live != null) PanelService.live.applyPrefs();
        build();
    }

    /** A section: a card of its own with its title; what follows goes into it. */
    private static final int[] SIGNS = {Ui.Icon.SCREEN, Ui.Icon.NAVI, Ui.Icon.BOOK, Ui.Icon.STAR, Ui.Icon.CAR, Ui.Icon.INFO};
    private static final String[] SHORT = {"الشاشة", "الطريق", "القرآن", "الذكية", "الجهاز", "عن التطبيق"};
    private void tabs(String tab) {
        cards.removeAllViews();
        page.dress(th, this::finish);
        float u = page.u;
        for (int k = 0; k < TABS.length; k++) {
            int i = Round.right(this) ? k : TABS.length - 1 - k;   // from the right whichever side the way back is on
            final String id = TABS[i][0];
            if (!shown(id)) continue;
            boolean on = id.equals(tab);
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(android.view.Gravity.CENTER);
            if (on) b.setBackground(Ui.box(Round.hue(th, i), 0, 20 * u));
            b.addView(new Ui.Icon(this, SIGNS[i], on ? Round.hueInk(th) : th.muted), new LinearLayout.LayoutParams(Math.round(5 * u), Math.round(5 * u)));
            TextView t = Ui.text(this, 2.6f * u, Ui.medium(this), on ? Round.hueInk(th) : th.fg);
            t.setText(SHORT[i]);
            b.addView(t, new LinearLayout.LayoutParams(-2, -2));
            b.setContentDescription(TABS[i][1]);
            b.setOnClickListener(v -> { Prefs.put(this, "set_tab", id); body.scrollTo(0, 0); build(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Math.round(11.6f * u), 1);
            l.setMarginStart(Math.round(1.2f * u));
            page.dock.addView(b, l);
        }
    }
    /** A card of «العصري»: its name a coloured tab on its corner. */
    private void roundHead(String t) {
        float u = page.u;
        int i = cards.getChildCount();
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(Math.round(3.4f * u), Math.round(3 * u), Math.round(3.4f * u), Math.round(3 * u));
        list.setBackground(Ui.box(th.panel, 0, 4 * u));
        TextView h = Ui.text(this, 3.3f * u, Ui.medium(this), Round.hueInk(th));
        h.setText(t);
        h.setPadding(Math.round(3 * u), Math.round(.9f * u), Math.round(3 * u), Math.round(.9f * u));
        h.setBackground(Ui.box(Round.hue(th, i), 0, 6 * u));
        list.addView(h, new LinearLayout.LayoutParams(-2, -2) {{ bottomMargin = Math.round(2.2f * page.u); }});
        cards.addView(list, new android.view.ViewGroup.LayoutParams(-1, -2));
    }
    private void head(String t) {
        if (page != null) { roundHead(t); return; }
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(28, 22, 28, 26);
        list.setBackground(Ui.box(th.panel, th.line, 18));
        TextView h = Ui.text(this, 25, Ui.medium(this), th.sand);
        h.setText(t);
        list.addView(h, new LinearLayout.LayoutParams(-2, -2) {{ bottomMargin = 14; }});
        content.addView(list, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 20; }});
    }
    private TextView note(String t) {
        TextView n = Ui.text(this, 19, Ui.regular(this), th.muted);
        n.setSingleLine(false);
        n.setText(t);
        n.setPadding(0, 12, 0, 8);
        return n;
    }
    /** A row of chips that wraps to the next line when it runs out of room. */
    private LinearLayout grid() { return new Flow(this); }
    static final class Flow extends LinearLayout {
        Flow(android.content.Context c) { super(c); }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                measureChild(ch, MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = ch.getMeasuredWidth() + 14;
                if (x > 0 && x + cw - 14 > w) { x = 0; y += rowH + 12; rowH = 0; }
                x += cw; rowH = Math.max(rowH, ch.getMeasuredHeight());
            }
            setMeasuredDimension(w, y + rowH);
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw + 14 > w + 14) { x = 0; y += rowH + 12; rowH = 0; }
                ch.layout(w - x - cw, y, w - x, y + chh);   // right to left
                x += cw + 14; rowH = Math.max(rowH, chh);
            }
        }
    }
    private TextView chip(String text, boolean on, Runnable r) {
        TextView c = Ui.text(this, 24, Ui.medium(this), on ? th.sand : th.fg);
        c.setText(text);
        c.setPadding(28, 20, 28, 20);
        c.setBackground(Ui.box(th.panel, on ? th.sand : th.line, 14));
        if (page != null) {   // a pill, the chosen one filled
            c.setTextColor(on ? th.sandInk : th.fg);
            c.setBackground(Ui.box(on ? th.sand : Ui.mix(th.panel2, th.fg, .06f), 0, 60));
        }
        c.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(14);
        c.setLayoutParams(lp);
        return c;
    }
}
