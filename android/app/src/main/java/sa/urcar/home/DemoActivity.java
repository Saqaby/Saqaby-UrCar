package sa.urcar.home;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * «العرض التجريبي»: the home screen itself, smaller, driven by Demo; beside it the scenarios, under it the speed, the
 * way and the time by hand. Its buttons are covered: nothing of the real car can be started from it. It ends when it is
 * left, when the screen restarts, and when the car really moves.
 */
public class DemoActivity extends Activity {
    /** While it is open the update's card waits. */
    static boolean on;
    private static final int MARK = 0xffe9a24b, MARK_INK = 0xff1b1408;
    private Ui.Theme th;
    private float u;
    private Demo demo;
    private Panel panel;
    private Drive drive;
    private FrameLayout root;
    private TextView note;
    private final java.util.Map<String, TextView> names = new java.util.HashMap<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            PanelService s = PanelService.live;
            if (s != null && s.m.driving(System.currentTimeMillis())) {
                Toast.makeText(DemoActivity.this, "تحركت السيارة، فأُغلق العرض التجريبي", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            demo.tick();
            demo.s.paint(panel, drive);
            h.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        PanelService s = PanelService.live;
        if (b != null || Guest.on(this) || (s != null && s.m.driving(System.currentTimeMillis()))) {   // Android opening it again after a restart: not wanted
            if (b == null && !Guest.on(this)) Toast.makeText(this, "العرض التجريبي عند الوقوف", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Ui.palette(this);
        th = new Ui.Theme(s != null && s.dayNow());
        root = new FrameLayout(this);
        root.setBackgroundColor(th.bg);
        setContentView(root);
        root.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> { if (demo == null && r > l && bt > t) root.post(this::build); });
    }
    @Override protected void onResume() { super.onResume(); on = true; if (demo != null) h.post(tick); }
    @Override protected void onPause() { on = false; h.removeCallbacksAndMessages(null); DuaCard.drop(); super.onPause(); if (!isFinishing()) finish(); }

    private int px(float v) { return Math.round(v * u); }
    private void build() {
        if (demo != null || isFinishing()) return;
        int W = root.getWidth(), H = root.getHeight();
        u = Math.min(H / 100f, W / 170f);
        int foot = px(19), edge = px(1.4f), sh = H - foot - 2 * edge, sw = Math.min(W - px(34) - 2 * edge, Math.round(sh * (W / (float) H)));
        sh = Math.min(sh, Math.round(sw * (H / (float) W)));
        demo = new Demo(this);
        Panel.Actions none = new Panel.Actions() {
            @Override public void youtube() { } @Override public void bluetooth() { } @Override public void settings() { } @Override public void apps() { } @Override public void radio() { }
            @Override public void khatma() { } @Override public void openMusic() { } @Override public void library() { } @Override public void clock() { }
        };
        Runnable no = () -> { };
        panel = new Panel(this, none, sh);
        drive = new Drive(this, sh, no, no, no, no, no, no, no, no);
        FrameLayout stage = new FrameLayout(this);
        stage.setPadding(px(.5f), px(.5f), px(.5f), px(.5f));
        stage.setBackgroundColor(MARK);
        stage.addView(HomeActivity.halves(this, panel, drive, sw, sh, none, no, no), new FrameLayout.LayoutParams(-1, -1));
        View glass = new View(this);
        glass.setClickable(true);   // every touch ends here
        stage.addView(glass, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(sw + px(1), sh + px(1), Gravity.LEFT | Gravity.TOP);
        sl.leftMargin = edge; sl.topMargin = edge;
        root.addView(stage, sl);
        TextView mark = Ui.text(this, 2.9f * u, Ui.medium(this), MARK_INK);
        mark.setText("وضع تجريبي");
        mark.setPadding(px(3), px(.4f), px(3), px(.8f));
        mark.setBackground(Ui.box(MARK, 0, px(1.6f)));
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.TOP);
        mark.measure(0, 0);
        ml.leftMargin = edge + (sw - mark.getMeasuredWidth()) / 2; ml.topMargin = edge;
        root.addView(mark, ml);

        // ---- beside it: the way out, then the scenarios
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView out = button("إنهاء العرض", this::finish);
        out.setBackground(Ui.box(MARK, 0, px(2.4f)));
        out.setTextColor(MARK_INK);
        side.addView(out, new LinearLayout.LayoutParams(-1, px(10)));
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (String[] a : Demo.ALL) {
            TextView t = button(a[1], () -> play(a[0]));
            names.put(a[0], t);
            list.addView(t, new LinearLayout.LayoutParams(-1, px(8.6f)) {{ topMargin = px(1); }});
        }
        sv.addView(list);
        side.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1) {{ topMargin = px(.6f); }});
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(W - sw - px(1) - 3 * edge, -1, Gravity.RIGHT);
        dl.setMargins(0, edge, edge, edge);
        root.addView(side, dl);

        // ---- under it: what is seen, and the car by hand
        LinearLayout low = new LinearLayout(this), hands = new LinearLayout(this);
        low.setOrientation(LinearLayout.VERTICAL);
        low.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        note = Ui.text(this, 2.9f * u, Ui.regular(this), th.fg);
        note.setEllipsize(android.text.TextUtils.TruncateAt.END);
        note.setSingleLine(false);
        note.setMaxLines(2);
        note.setGravity(Gravity.CENTER_VERTICAL);
        low.addView(note, new LinearLayout.LayoutParams(-1, 0, 1));
        Object[][] by = {{"السرعة −", (Runnable) () -> demo.faster(-10)}, {"السرعة +", (Runnable) () -> demo.faster(10)}, {"قف", (Runnable) () -> demo.faster(-200)},
                {"يسارًا", (Runnable) () -> demo.turn(-30)}, {"يمينًا", (Runnable) () -> demo.turn(30)}, {"الوقت −", (Runnable) () -> demo.later(-30)}, {"الوقت +", (Runnable) () -> demo.later(30)}, {"نهار/ليل", (Runnable) () -> demo.dayNight()}};
        for (int i = 0; i < by.length; i++) {
            Runnable r = (Runnable) by[i][1];
            TextView t = button((String) by[i][0], () -> { r.run(); demo.tick(); demo.s.paint(panel, drive); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(8.6f), 1);
            if (i > 0) l.setMarginStart(px(1));
            hands.addView(t, l);
        }
        low.addView(hands);
        FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(sw + px(1), H - sh - px(1) - 3 * edge, Gravity.LEFT | Gravity.BOTTOM);
        ll.leftMargin = edge; ll.bottomMargin = edge;
        root.addView(low, ll);

        panel.setDay(demo.s.light); drive.setDay(demo.s.light);
        panel.showLibrary(false);
        panel.showKhatma("ختمة السيارة", "٣٧٪، سورة الكهف", false);
        panel.showRadio("إذاعة القرآن", "FM ١٠٠", false);
        play("80");
        h.removeCallbacks(tick);
        h.postDelayed(tick, 1000);
    }
    private TextView button(String text, Runnable r) {
        TextView t = Ui.text(this, 2.9f * u, Ui.medium(this), th.fg);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.box(th.panel, Ui.youth() ? 0 : th.line, px(2.4f)));
        t.setOnClickListener(v -> r.run());
        return t;
    }
    private void play(String key) {
        TextView was = names.get(demo.now), is = names.get(key);
        demo.play(key);
        for (TextView t : new TextView[]{was, is}) {
            t.setTextColor(t == is ? th.sandInk : th.fg);
            t.setBackground(Ui.box(t == is ? th.sand : th.panel, Ui.youth() || t == is ? 0 : th.line, px(2.4f)));
        }
        note.setText(demo.note);
        demo.s.paint(panel, drive);
        DuaCard.drop();
        if (city != null) { root.removeView(city); city = null; }
        if (demo.card.startsWith("dua:")) {
            String[] d = DuaCard.texts(this).get(demo.card.substring(4));
            if (d != null) DuaCard.show(this, d, demo.s.light, root, 8000);
        } else if (demo.card.startsWith("city:")) {
            View c = city = CityCard.view(this, demo.card.substring(5), demo.s.light);
            c.setElevation(24);
            c.setOnClickListener(v -> root.removeView(c));
            root.addView(c, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            h.postDelayed(() -> root.removeView(c), 5000);
        }
    }
    private View city;
}
