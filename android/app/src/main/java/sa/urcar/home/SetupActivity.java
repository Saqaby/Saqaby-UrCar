package sa.urcar.home;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The first run, twelve short steps: each may be passed over, none asks for a permission by itself, and where it was left
 * it goes on. A screen in use before it is never sent here; it opens from the settings («أعد الإعداد»).
 */
public class SetupActivity extends PageActivity {
    static final int STEPS = 12;
    private int step, only = -1;   // only: one step alone, from the settings
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView live, under;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Guest.on(this)) { finish(); return; }
        only = getIntent().getIntExtra("only", -1);
        step = Math.max(0, Math.min(STEPS - 1, only >= 0 ? only : Prefs.of(this).getInt("setup_step", 0)));
    }
    @Override protected void onPause() { h.removeCallbacksAndMessages(null); super.onPause(); }
    @Override public void onBackPressed() { if (only < 0 && step > 0) go(step - 1); else super.onBackPressed(); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (PanelService.live != null) PanelService.live.startLocation(); build(); }

    private void go(int to) { step = to; Prefs.of(this).edit().putInt("setup_step", to).apply(); build(); }
    /** The end: the home screen, built anew. */
    private void done() {
        Prefs.of(this).edit().putBoolean("setup_done", true).remove("setup_step").apply();
        PanelService.prefsChanged = true;
        startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }
    private boolean located() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == 0; }
    private void open(Intent i) { try { startActivity(i); } catch (Exception e) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { } } }
    private Uri us() { return Uri.parse("package:" + getPackageName()); }

    @Override void build() {
        h.removeCallbacksAndMessages(null);
        live = under = null;
        String[] names = {"أهلًا بك في سيارتك", "شاشتك", "جهة السائق", "حدود الشاشة", "حجم الصفحات", "التصميم واللون", "الموقع", "تطبيق الملاحة", "الإشعارات والبطاقات", "الصوت", "الأذان والختمة", "المراجعة"};
        frame(names[step], only >= 0 ? "" : "الخطوة " + Ui.ar(step + 1) + " من " + Ui.ar(STEPS));
        if (only >= 0) act(Ui.Icon.DONE, "تم", true, () -> { PanelService.prefsChanged = true; finish(); });
        else {
        if (step < STEPS - 1) act(Ui.Icon.DONE, step == 0 ? "ابدأ" : "التالي", true, () -> go(step + 1)); else act(Ui.Icon.DONE, "ابدأ القيادة", true, this::done);
        if (step > 0) act(Ui.Icon.BACK, "السابق", false, () -> go(step - 1));
        if (step == 0) act(Ui.Icon.NEXTUP, "تخطَّ الإعداد", false, () -> go(STEPS - 1));
        }
        switch (step) {
            case 0: welcome(); break;
            case 1: screen(); break;
            case 2: side(); break;
            case 3: edges(); break;
            case 4: size(); break;
            case 5: look(); break;
            case 6: place(); break;
            case 7: nav(); break;
            case 8: notices(); break;
            case 9: sound(); break;
            case 10: faith(); break;
            default: review();
        }
    }

    // ---------------------------------------------------------------- what a step is made of
    /** The words and choices on the right; on the left the home screen as it will be. */
    private LinearLayout beside() {
        LinearLayout both = new LinearLayout(this), col = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        both.setGravity(Gravity.CENTER_VERTICAL);
        int g = px(2);
        both.setPadding(g, 0, g, 0);
        col.setOrientation(LinearLayout.VERTICAL);
        both.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int w = Math.round(m.widthPixels * .55f), hh = Math.min(Math.round(w * (m.heightPixels / (float) m.widthPixels)), Math.round(m.heightPixels * .7f));
        w = Math.round(hh * (m.widthPixels / (float) m.heightPixels));
        Preview p = new Preview(this, w, hh);
        p.demo.s.speed = 78; p.demo.s.bearing = 40; p.demo.s.moving = true;
        p.paint();
        FrameLayout rim = new FrameLayout(this);
        rim.setBackgroundColor(th.muted);
        rim.setPadding(px(.4f), px(.4f), px(.4f), px(.4f));
        rim.addView(p, new FrameLayout.LayoutParams(-1, -1));
        rim.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        both.addView(rim, new LinearLayout.LayoutParams(w + 2 * px(.4f), hh + 2 * px(.4f)) {{ setMarginStart(px(3)); }});
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
        return col;
    }
    private LinearLayout middle() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        c.setPadding(px(8), 0, px(8), 0);
        stage.addView(c, new FrameLayout.LayoutParams(-1, -1));
        return c;
    }
    private TextView say(LinearLayout to, String s, float size, int color, boolean strong) {
        TextView t = words(s, size, color, strong);
        if (to.getGravity() == Gravity.CENTER || (to.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL) t.setGravity(Gravity.CENTER);
        to.addView(t, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
        return t;
    }
    /** Pills, folding onto new lines. */
    private void pills(LinearLayout to, Object[][] all) {
        if ((to.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK) != Gravity.CENTER_HORIZONTAL) {
            Round.Flow f = new Round.Flow(this);
            for (Object[] o : all) f.addView(pill((String) o[0], (Boolean) o[1], (Runnable) o[2]));
            to.addView(f, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2.4f); }});
            return;
        }
        LinearLayout row = null;   // in the middle: four on a line
        for (int i = 0; i < all.length; i++) {
            if (i % 4 == 0) to.addView(row = new LinearLayout(this), new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(2.4f); }});
            row.addView(pill((String) all[i][0], (Boolean) all[i][1], (Runnable) all[i][2]));
            if (i % 4 == 3 || i == all.length - 1) ((LinearLayout.LayoutParams) row.getChildAt(row.getChildCount() - 1).getLayoutParams()).setMarginEnd(0);
        }
    }
    private Object[] opt(String name, boolean on, Runnable r) { return new Object[]{name, on, r}; }
    private void every(Runnable r) { r.run(); h.postDelayed(() -> every(r), 1000); }

    // ---------------------------------------------------------------- the steps
    private void welcome() {
        LinearLayout c = middle();
        c.addView(new Ui.Icon(this, Ui.Icon.CAR, th.sand), new LinearLayout.LayoutParams(px(16), px(16)));
        say(c, "دقيقتان لضبط شاشتك: جهتك، وشكلها، وما يلزمها لتعمل.", 4.2f, th.fg, true);
        say(c, "كل خطوة تُتخطّى، وتعود إليها متى شئت من الإعدادات. لا تحتاج حسابًا، وما تتعلمه الشاشة يبقى عليها.", 3.2f, th.muted, false);
    }
    private void screen() {
        LinearLayout c = middle();
        for (Diag.Row r : Diag.look(this)) if (r.key.equals("size") || r.key.equals("android") || r.key.equals("ram") || r.key.equals("disk")) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(px(3), px(1.6f), px(3), px(1.6f));
            row.setBackground(ground(false));
            row.addView(words(r.name, 3.4f, th.muted, false), new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(words(r.said, 3.4f, th.fg, true));
            c.addView(row, new LinearLayout.LayoutParams(px(100), -2) {{ topMargin = px(1.4f); }});
        }
        say(c, "قرأها التطبيق من الشاشة نفسها، ويضبط قياساته عليها وحده.", 3, th.muted, false);
    }
    private void side() {
        LinearLayout c = beside();
        boolean right = Prefs.side(this).equals("right");
        say(c, "أين يجلس السائق؟", 4.2f, th.fg, true);
        say(c, "ما تنظر إليه كثيرًا يكون في جهتك.", 3, th.muted, false);
        pills(c, new Object[][]{opt("اليسار", !right, () -> { Prefs.put(this, "side", "left"); changed(); }), opt("اليمين", right, () -> { Prefs.put(this, "side", "right"); changed(); })});
    }
    private void changed() { PanelService.prefsChanged = true; Ui.palette(this); th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow()); build(); }

    /** The frame at the very edge: what of it the dashboard hides is given up, edge by edge. */
    private void edges() {
        LinearLayout c = middle();
        View line = new View(this);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setStroke(Math.max(4, px(.7f)), 0xffe9a24b);
        line.setBackground(d);
        ((android.view.ViewGroup) findViewById(android.R.id.content)).addView(line, new FrameLayout.LayoutParams(-1, -1));
        say(c, "هل ترى الإطار البرتقالي كاملًا؟", 4.2f, th.fg, true);
        say(c, "إن أخفى طرف اللوحة جزءًا منه فقرّب تلك الجهة حتى يظهر. إن ظهر كله فلا تغيّر شيئًا.", 3, th.muted, false);
        String[] n = {"اليسار", "الأعلى", "اليمين", "الأسفل"};
        LinearLayout rows = new LinearLayout(this);
        for (int i : new int[]{2, 0, 1, 3}) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setGravity(Gravity.CENTER);
            r.addView(words(n[i] + " " + Ui.ar(Safe.of(this, i) / Safe.STEP), 3.2f, th.fg, true));
            LinearLayout b = new LinearLayout(this);
            b.addView(pill("−", false, () -> edge(i, -Safe.STEP)));
            b.addView(pill("+", false, () -> edge(i, Safe.STEP)));
            r.addView(b, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(1); }});
            rows.addView(r, new LinearLayout.LayoutParams(-2, -2) {{ setMargins(px(2.4f), px(3), px(2.4f), 0); }});
        }
        c.addView(rows, new LinearLayout.LayoutParams(-2, -2));
    }
    private void edge(int i, int by) {
        Prefs.of(this).edit().putInt(Safe.EDGES[i], Math.max(0, Math.min(Safe.MOST, Safe.of(this, i) + by))).apply();
        PanelService.prefsChanged = true;
        Safe.apply(this);
        build();
    }
    private void size() {
        LinearLayout c = middle();
        float now = Prefs.of(this).getFloat("page_scale", 1);
        say(c, "هل تقرأ هذا بسهولة من مقعدك؟", 4.2f, th.fg, true);
        say(c, "يكبّر صفحات «خدماتي» وأزرارها. الشاشة الرئيسية تملأ مكانها أصلًا فلا تتغير.", 3, th.muted, false);
        pills(c, new Object[][]{opt("متوسط", now < 1.05f, () -> scale(1)), opt("كبير", now >= 1.05f && now < 1.15f, () -> scale(1.1f)), opt("أكبر", now >= 1.15f, () -> scale(1.2f))});
    }
    private void scale(float v) { Prefs.of(this).edit().putFloat("page_scale", v).apply(); u = PageActivity.unit(this); build(); }
    private void look() {
        LinearLayout c = beside();
        say(c, "اختر الشكل، وتراه بجانبك.", 3.6f, th.fg, true);
        pills(c, new Object[][]{style("classic", "الكلاسيكي"), style("youth", "العصري")});
        pills(c, colors());
        say(c, "بالنهار يفتح لونها وبالليل يغمق وحدها.", 2.8f, th.muted, false);
    }
    private Object[] style(String k, String n) { return opt(n, Ui.style.equals(k), () -> { Prefs.of(this).edit().putString("style", k).putString("palette", Ui.palette).apply(); changed(); }); }
    private Object[][] colors() {
        Object[][] c = new Object[Options.COLORS.length][];
        for (int i = 0; i < c.length; i++) c[i] = color(Options.COLORS[i][0], Options.COLORS[i][1]);
        return c;
    }
    private Object[] color(String k, String n) { return opt(n, Ui.palette.equals(k), () -> { Prefs.of(this).edit().putString("style", Ui.style).putString("palette", k).apply(); changed(); }); }

    private void place() {
        LinearLayout c = middle();
        c.addView(new Ui.Icon(this, Ui.Icon.PIN, th.sand), new LinearLayout.LayoutParams(px(11), px(11)));
        live = say(c, "", 5, th.fg, true);
        under = say(c, "", 3.1f, th.muted, false);
        boolean home = Prefs.of(this).getFloat("home_lat", 999) < 90;
        if (!located()) pills(c, new Object[][]{opt("اسمح بالموقع", true, () -> requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1))});
        else pills(c, new Object[][]{opt(home ? "البيت محفوظ" : "أنا عند البيت الآن، احفظه", home, () -> {
            Parked p = PanelService.live == null ? null : PanelService.live.placeHere();
            if (p == null || p.old() || p.wide()) { android.widget.Toast.makeText(this, "انتظر حتى يثبت الموقع", android.widget.Toast.LENGTH_LONG).show(); return; }
            if (home) { new android.app.AlertDialog.Builder(this).setMessage("استبدال موقع البيت المحفوظ بمكان السيارة الآن؟").setPositiveButton("استبدل", (d, w) -> home(p)).setNegativeButton("لا", null).show(); return; }
            home(p);
        })});
        every(this::fix);
    }
    private void home(Parked p) { Prefs.of(this).edit().putFloat("home_lat", (float) p.lat).putFloat("home_lon", (float) p.lon).apply(); build(); }
    private void fix() {
        if (live == null) return;
        PanelService s = PanelService.live;
        Parked p = s == null ? null : s.placeHere();
        if (!located()) { live.setText("لم يُسمح بالموقع بعد"); under.setText("للسرعة والاتجاه ومواقيت الصلاة في مكانك. لا يغادر موقعك الشاشة إلا إلى خدمة الطقس لمعرفة حرارة مكانك."); }
        else if (p == null) { live.setText("أبحث عن الأقمار…"); under.setText("يحتاج سماءً مكشوفة، وأول مرة قد تطول دقائق. تابع الإعداد، فهو يبحث وحده."); }
        else if (p.old()) { live.setText("آخر موقع " + Diag.ago(p.at - p.fixAt)); under.setText("انقطعت الإشارة، وتعود في مكان مكشوف."); }
        else { live.setText("وصل الموقع" + (p.acc > 0 ? "، الدقة ±" + Ui.ar(Math.round(p.acc)) + " م" : "")); under.setText(p.wide() ? "الدقة ضعيفة الآن، وتتحسن وحدها." : "السرعة والاتجاه جاهزان."); }
    }
    private void nav() {
        LinearLayout c = middle();
        String now = Prefs.nav(this), hud = Prefs.hudhud(this);
        java.util.List<Object[]> all = new java.util.ArrayList<>();
        for (String[] n : Prefs.NAV) if (Prefs.installed(this, n[0])) all.add(opt(n[1], n[0].equals(now), () -> { Prefs.put(this, "nav", n[0]); build(); }));
        if (!hud.isEmpty()) all.add(opt("هدهد", hud.equals(now), () -> { Prefs.put(this, "nav", hud); build(); }));
        say(c, all.isEmpty() ? "لا تطبيق ملاحة على الشاشة" : "بأي تطبيق تصل إلى وجهتك؟", 4.2f, th.fg, true);
        say(c, all.isEmpty() ? "ثبّت خرائط Google أو Waze من المتجر، ثم اختره من الإعدادات." : "يفتحه زر السهم، وإليه تذهب «البيت» و«العمل» و«أقرب مسجد».", 3, th.muted, false);
        if (!all.isEmpty()) pills(c, all.toArray(new Object[0][]));
    }
    private void notices() {
        LinearLayout c = middle();
        permit(c, "الوصول إلى الإشعارات", "ليظهر المنعطف القادم واسم المقطع وتنبيهات الطريق. تُقرأ على الشاشة ولا تُرسل.", NotiListener.allowed(this), new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        permit(c, "العرض فوق التطبيقات", "لتظهر بطاقة الدعاء والتذكير فوق الخرائط.", Settings.canDrawOverlays(this), new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, us()));
        if (NotiListener.allowed(this)) {
            live = say(c, "", 3.1f, th.sand, true);
            every(() -> { if (live != null) live.setText(NotiListener.navigating() ? "إشعار الملاحة يصل: " + (NotiListener.navStep.isEmpty() ? NotiListener.navDist : NotiListener.navStep) : "للتجربة: ابدأ مسارًا في الملاحة ثم ارجع هنا."); });
        }
    }
    private void permit(LinearLayout c, String name, String why, boolean on, Intent go) {
        LinearLayout row = new LinearLayout(this), w = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(3), px(2), px(2), px(2));
        row.setBackground(ground(false));
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(words(name, 3.6f, th.fg, true));
        w.addView(words(why, 2.8f, th.muted, false));
        row.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        if (on) row.addView(new Ui.Icon(this, Ui.Icon.DONE, th.sand), new LinearLayout.LayoutParams(px(7), px(7))); else row.addView(pill("افتح الإذن", true, () -> open(go)));
        c.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.8f); }});
    }
    private void sound() {
        LinearLayout c = middle();
        android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        int v = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC), most = Math.max(1, am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC));
        say(c, "صوت الشاشة الآن " + Ui.ar(v * 100 / most) + "٪", 4.2f, th.fg, true);
        say(c, "«سيارتك» لا يغيّر مستوى الصوت أبدًا. اسمع ذكر الركوب بمستواك الحالي، وعدّله من زر السيارة.", 3, th.muted, false);
        pills(c, new Object[][]{opt("اسمع", true, () -> { if (PanelService.live != null) PanelService.live.testDua("riding"); })});
    }
    private void faith() {
        LinearLayout c = middle();
        String a = Prefs.of(this).getString("adhan", "full");
        boolean k = Prefs.of(this).getBoolean("khatma_auto", true);
        String who = PanelService.live == null ? "" : PanelService.live.khatmaPlayer().reciterName();
        say(c, "الأذان في السيارة", 3.6f, th.sand, true);
        pills(c, new Object[][]{opt("كاملًا", a.equals("full"), () -> { Prefs.put(this, "adhan", "full"); build(); }), opt("التكبير الأول", a.equals("takbir"), () -> { Prefs.put(this, "adhan", "takbir"); build(); }), opt("بلا صوت", a.equals("silent"), () -> { Prefs.put(this, "adhan", "silent"); build(); })});
        say(c, "ختمة السيارة" + (who.isEmpty() ? "" : "، بصوت " + who), 3.6f, th.sand, true);
        pills(c, new Object[][]{opt("تبدأ مع الرحلة", k, () -> { Prefs.of(this).edit().putBoolean("khatma_auto", true).apply(); build(); }), opt("بالزر فقط", !k, () -> { Prefs.of(this).edit().putBoolean("khatma_auto", false).apply(); build(); }),
                opt("غيّر القارئ", false, () -> { Prefs.put(this, "set_tab", "quran"); open(new Intent(this, SettingsActivity.class).putExtra("open", "reciter")); })});
    }
    private void review() {
        LinearLayout c = middle();
        boolean inst = getPackageManager().canRequestPackageInstalls();
        Object[][] all = {{"الموقع", located(), 6}, {"تطبيق الملاحة", !Prefs.nav(this).isEmpty(), 7}, {"الإشعارات", NotiListener.allowed(this), 8}, {"البطاقات فوق التطبيقات", Settings.canDrawOverlays(this), 8}, {"تثبيت التحديثات", inst, -1}};
        int no = 0;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (Object[] o : all) {
            boolean ok = (Boolean) o[1];
            if (!ok) no++;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px(3), px(1.3f), px(3), px(1.3f));
            row.setBackground(ground(false));
            row.addView(new Ui.Icon(this, ok ? Ui.Icon.DONE : Ui.Icon.INFO, ok ? th.sand : 0xffe9a24b), new LinearLayout.LayoutParams(px(5), px(5)));
            row.addView(words((String) o[0], 3.4f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(2)); }});
            row.addView(words(ok ? "جاهز" : "اضغط لإكماله", 3, ok ? th.muted : th.fg, false));
            if (!ok) row.setOnClickListener(v -> { if ((Integer) o[2] < 0) open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, us())); else go((Integer) o[2]); });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.2f); }});
        }
        say(c, no == 0 ? "كل شيء جاهز" : "تستطيع البدء الآن، وإكمال الباقي لاحقًا", 4, th.fg, true);
        c.addView(list, new LinearLayout.LayoutParams(px(110), -2) {{ topMargin = px(1); }});
    }
}
