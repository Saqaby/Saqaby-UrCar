package sa.urcar.home;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * What the pages of «خدماتي» are made of, in both designs: a stage, and a bar with the way back, the page's name and its
 * buttons (at the foot in «العصري», at the head in the classic). A page that asks for reading is covered while the car
 * is being driven.
 */
abstract class PageActivity extends Activity {
    Ui.Theme th;
    float u;
    FrameLayout stage;
    Round.Page page;   // «العصري» only
    private LinearLayout bar;
    private TextView[] say;
    private View cover;
    private final Handler h = new Handler(Looper.getMainLooper());

    /** false: may stay open while driving. */
    boolean asksReading() { return true; }
    /** Everything on the page, again. */
    abstract void build();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.palette(this);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        u = unit(this);
    }
    /** The text's sizes on the pages. */
    static final float[] SIZES = {1, 1.1f, 1.2f};
    /** The pages' measure, a little larger when the owner asked for it. */
    static float unit(android.content.Context c) { return Round.u(c) * Math.max(1, Math.min(1.2f, Prefs.of(c).getFloat("page_scale", 1))); }
    @Override protected void onResume() { super.onResume(); build(); h.post(guard); }
    @Override protected void onPause() { h.removeCallbacksAndMessages(null); super.onPause(); }

    /** «رجوع». */
    void back() { finish(); }
    /** The page's frame, empty: its name and a line under it. */
    void frame(String title, String sub) {
        cover = null;
        if (Ui.youth()) {
            page = new Round.Page(this, th, this::back);
            stage = page.stage;
            say = page.say(th);
            setContentView(page);
        } else {
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            root.setBackgroundColor(th.bg);
            root.setPadding(px(4), px(2.4f), px(4), px(2));
            bar = new LinearLayout(this);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout heads = new LinearLayout(this);
            heads.setOrientation(LinearLayout.VERTICAL);
            say = new TextView[]{Ui.text(this, 4.4f * u, Ui.medium(this), th.fg), Ui.text(this, 2.7f * u, Ui.regular(this), th.muted)};
            for (TextView t : say) { t.setEllipsize(TextUtils.TruncateAt.END); heads.addView(t); }
            bar.addView(heads, new LinearLayout.LayoutParams(0, -2, 1));
            root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
            stage = new FrameLayout(this);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, 0, 1);
            l.topMargin = px(1.6f);
            root.addView(stage, l);
            setContentView(root);
            barButton("رجوع", false, this::back);
        }
        say[0].setText(title);
        say[1].setText(sub == null ? "" : sub);
        say[1].setVisibility(sub == null || sub.isEmpty() ? View.GONE : View.VISIBLE);
    }
    /** A button on the bar. */
    void act(int icon, String text, boolean strong, Runnable r) {
        if (page != null) page.word(icon, text, th, strong, r); else barButton(text, strong, r);
    }
    private void barButton(String text, boolean strong, Runnable r) {
        TextView t = Ui.text(this, 3.1f * u, Ui.medium(this), strong ? th.sandInk : th.fg);
        t.setText(text);
        t.setPadding(px(3.4f), px(1.8f), px(3.4f), px(1.8f));
        t.setBackground(strong ? Ui.box(th.sand, 0, px(2)) : Ui.box(th.panel, th.line, px(2)));
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(px(1.4f));
        bar.addView(t, bar.getChildCount() > 1 ? 1 : -1, l);   // «رجوع» stays the last
    }
    int px(float v) { return Math.round(v * u); }

    // ---------------------------------------------------------------- what goes on it
    /** A column that slides when it is longer than the stage. */
    LinearLayout column() {
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        int g = px(Ui.youth() ? 2 : 0);
        sv.setPadding(g, g, g, 0);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(list);
        stage.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        return list;
    }
    android.graphics.drawable.Drawable ground(boolean lit) { return Ui.youth() ? Ui.box(lit ? Ui.mix(th.panel, th.sand, .18f) : th.panel, 0, px(4)) : Ui.box(th.panel, lit ? th.sand : th.line, px(2.4f)); }
    TextView words(String s, float size, int color, boolean strong) {
        TextView t = Ui.text(this, size * u, strong ? Ui.medium(this) : Ui.regular(this), color);
        t.setSingleLine(false);
        t.setText(s);
        return t;
    }
    TextView pill(String text, boolean on, Runnable r) {
        TextView t = Round.pill(this, th, text, on, r);
        if (!Ui.youth()) t.setBackground(Ui.box(th.panel, on ? th.sand : th.line, px(2)));
        if (!Ui.youth()) t.setTextColor(on ? th.sand : th.fg);
        return t;
    }

    // ---------------------------------------------------------------- driving
    private final Runnable guard = new Runnable() {
        @Override public void run() {
            PanelService s = PanelService.live;
            boolean drive = asksReading() && s != null && s.m.driving(System.currentTimeMillis());
            if (drive && cover == null) {
                TextView t = words("هذه الصفحة عند الوقوف", 5, th.fg, true);
                t.setGravity(Gravity.CENTER);
                t.setBackgroundColor(th.bg);
                t.setClickable(true);   // what is under it takes no touch
                android.view.ViewGroup in = findViewById(android.R.id.content);
                FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -1);
                l.bottomMargin = Ui.youth() ? px(17.4f) : 0; l.topMargin = Ui.youth() ? 0 : px(12);   // the way back stays
                in.addView(cover = t, l);
            } else if (!drive && cover != null) { ((android.view.ViewGroup) cover.getParent()).removeView(cover); cover = null; }
            h.postDelayed(this, 1500);
        }
    };
    boolean covered() { return cover != null; }
}
