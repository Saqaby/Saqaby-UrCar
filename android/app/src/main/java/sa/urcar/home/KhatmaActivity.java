package sa.urcar.home;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import java.io.File;

/** «الختمة على قدر الطريق»: how long the way is, and how far the khatma goes in it (Wird, Timings, TripTime). */
public class KhatmaActivity extends FormPage {
    private int minutes = -1;   // chosen by hand; 0: the way's own; -1: not chosen yet
    private static final int[] HAND = {10, 15, 20, 30, 45, 60, 90};

    @Override void build() {
        PanelService s = PanelService.live;
        if (s == null || Guest.on(this)) { finish(); return; }
        Khatma k = s.khatmaPlayer();
        long now = System.currentTimeMillis(), left = s.way.left(now);
        if (minutes < 0 || (minutes == 0 && left < 0)) minutes = left > 0 ? 0 : 30;
        String id = k.reciterId();
        int[] at = s.wird.from();
        int ayah = k.times.ayahAt(id, at[0], at[1]);
        frame("الختمة على قدر الطريق", k.reciterName() + "، وصلت إلى " + Ui.ar(k.percent()) + "٪");
        LinearLayout[] two = halves(1, 1);

        LinearLayout a = two[0];
        a.addView(words("مدة الطريق", 3.2f, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
        if (left > 0) a.addView(pick("طريقك الآن، نحو " + Ui.remaining(left / 1000), 0), below(1.2f));
        LinearLayout row = null;
        for (int i = 0; i < HAND.length; i++) {
            if (i % 4 == 0) a.addView(row = new LinearLayout(this), below(1.2f));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, px(9));
            if (i % 4 > 0) l.setMarginStart(px(1.4f));
            row.addView(pick(Ui.ar(HAND[i]), HAND[i]), l);
        }
        a.addView(words(left > 0 ? TripTime.how(s.way.kind(now)) + ". أو اختر المدة بالدقائق." : "بالدقائق. وإن بدأت الملاحة، أو كنت على طريق سلكته من قبل، تُعرف المدة وحدها.", 2.8f, th.muted, false), below(1));

        LinearLayout b = two[1], card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(3), px(2.4f), px(3), px(2.4f));
        card.setBackground(ground(true));
        long room = minutes == 0 ? left : minutes * 60_000L;
        Timings.End e = s.wird.see(room);
        String from = k.name(at[0]) + (ayah > 1 ? "، الآية " + Ui.ar(ayah) : "");
        card.addView(words("من " + from, 3.8f, th.fg, true));
        if (e == null) {
            int len = k.times.length(id, at[0]);
            card.addView(words(len > 0 ? "السورة أطول من هذه المدة: بقي منها نحو " + Ui.remaining(Math.max(60, (len - at[1]) / 1000)) + ". تكمل الختمة كعادتها وتحفظ موضعها." : "مدة هذه التلاوة غير معروفة، فتكمل الختمة كعادتها.", 3, th.muted, false), below(1));
        } else {
            card.addView(words("إلى " + (e.khatma && e.ms < 0 ? "آخر الناس، وتتم ختمتك" : e.ms < 0 ? "آخر سورة " + k.name(e.surah) : k.name(e.surah) + "، الآية " + Ui.ar(e.ayah)), 4.6f, th.sand, true), below(.6f));
            card.addView(words("نحو " + Ui.remaining(e.takes / 1000) + " بصوت القارئ وسرعته", 3, th.muted, false), below(.8f));
        }
        b.addView(card, below(0));
        int[] have = kept(k, id, at[0], e == null ? at[0] : e.surah);
        StringBuilder n = new StringBuilder(have[0] == have[1] ? "محفوظ على الشاشة، فيعمل بلا إنترنت." : have[0] == 0 ? "يحتاج إنترنت." : "محفوظ منه " + Ui.ar(have[0]) + " من " + Ui.ar(have[1]) + " سور، والباقي يحتاج إنترنت.");
        if (!k.times.timed(id)) n.append(" ولا توقيت لآيات هذا القارئ، فيقف عند آخر السورة.");
        b.addView(words(n.toString(), 2.8f, th.muted, false), below(1.2f));
        boolean auto = Wird.auto(this);
        View t = pill(auto ? "وحدها في كل رحلة: نعم" : "وحدها في كل رحلة: لا", auto, () -> { Prefs.of(this).edit().putBoolean("wird_auto", !auto).apply(); if (auto) s.wird.off(); build(); });
        b.addView(t, new LinearLayout.LayoutParams(-2, px(9)) {{ topMargin = px(1.6f); }});
        ((android.widget.TextView) t).setGravity(Gravity.CENTER);
        b.addView(words("تقف عند آخر آية قبل الوصول، بدل أن تنقطع وسطها. تُعرف المدة من الملاحة أو رحلاتك، وإلا تعمل كعادتها.", 2.8f, th.muted, false), below(1));

        act(Ui.Icon.PLAY, "ابدأ", true, () -> { s.khatmaFor(minutes == 0 ? 0 : minutes * 60_000L); finish(); });
    }
    private View pick(String text, int m) { android.widget.TextView t = pill(text, minutes == m, () -> { minutes = m; build(); }); t.setGravity(Gravity.CENTER); t.setMinHeight(px(9)); return t; }
    private LinearLayout.LayoutParams below(float top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(top); return l; }
    /** {how many of these surahs are on the screen, of how many}. */
    private int[] kept(Khatma k, String id, int a, int b) {
        int n = 0;
        for (int s = a; s <= b; s++) if (LibStore.has(this, id, s) || new File(getCacheDir(), "k_" + id + "_" + s + ".mp3").length() > 0) n++;
        return new int[]{n, b - a + 1};
    }
}
