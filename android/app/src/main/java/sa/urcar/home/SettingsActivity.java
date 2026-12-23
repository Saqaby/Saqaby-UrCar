package sa.urcar.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «الإعدادات»: what is chosen now, what could be, and what comes of it on one page (the owner's guide). Seven sections
 * (Options): the classic has them in a list at the right, «العصري» on the dock. The first page is the look's: its choices
 * at the right, and at the left the home screen itself, small, over the colours. The others are two columns of rows. Only
 * a long list, or what needs a word, opens a sheet: its choices at the right and what they come to at the left.
 */
public class SettingsActivity extends PageActivity {
    private String one = "";                                  // the thing that is open; "": none
    private final Map<String, Integer> slid = new HashMap<>();   // how far each list was slid, by its name
    private String pending = "";
    /** This page while it is in front (the du'a's card lies in it when tried from here). */
    static ViewGroup front;

    @Override boolean asksReading() { return false; }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String open = b != null ? b.getString("one", "") : getIntent().getStringExtra("open");
        one = open == null ? "" : open;
        if (b != null) pending = b.getString("pending", "");
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("one", one); b.putString("pending", pending); }
    @Override protected void onResume() { front = findViewById(android.R.id.content); super.onResume(); }
    @Override protected void onPause() { front = null; DuaCard.drop(); super.onPause(); }
    @Override void back() { if (!one.isEmpty()) { one = ""; build(); } else finish(); }
    @Override public void onBackPressed() { back(); }

    /** A setting was changed: the service takes it, and the page shows it. */
    void changed() {
        if (PanelService.live != null) PanelService.live.applyPrefs();
        Ui.palette(this);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.themeDay(System.currentTimeMillis()));   // in place: the page stays where it was
        u = unit(this);
        build();
    }
    /** A recording for that du'a. */
    void choose(String dua) {
        pending = dua;
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 7); }
        catch (Exception e) { Toast.makeText(this, "لا يوجد مدير ملفات لاختيار الصوت", Toast.LENGTH_LONG).show(); }
    }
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

    // ---------------------------------------------------------------- the page
    private void section(String id) { Prefs.put(this, "set_tab", id); one = ""; slid.clear(); build(); }
    @Override void build() {
        String tab = Prefs.of(this).getString("set_tab", "screen");
        int at = 0;
        for (int i = 0; i < Options.TABS.length; i++) if (Options.TABS[i][0].equals(tab) && Options.shown(this, tab)) at = i;
        List<Options.One> all = Options.of(this, Options.TABS[at][0]);
        Options.One open = null;
        for (Options.One o : all) if (o.key.equals(one) && o.sheet != null) open = o;
        if (open == null) one = "";
        FrameLayout body = new FrameLayout(this);
        int[] room = shell(at, open, body);
        if (open != null) sheet(open, body, room[0]);
        else if (Options.TABS[at][0].equals("screen")) look(all, body, room[0], room[1]);
        else columns(all, body, room[0]);
    }
    private void touch(Options.One o) {
        if (o.go != null) { o.go.run(); return; }
        if (o.sheet == null) return;
        slid.remove("sheet");
        one = o.key;
        build();
    }
    /** A list that slides, and stays where it was when the page is built again. */
    private ScrollView slide(String name, View in) {
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        sv.setVerticalScrollBarEnabled(name.equals("columns"));   // the others end where rows stand: a row cut short says there is more
        sv.addView(in, new FrameLayout.LayoutParams(-1, -2));
        final boolean[] put = {false};
        sv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (put[0] || b == t) return;
            put[0] = true;
            Integer y = slid.get(name);
            if (y == null) {   // first seen: the chosen one of a long list in the middle
                View on = in.findViewWithTag("chosen");
                y = 0;
                if (on != null) {
                    int top = 0;
                    for (View x = on; x != in; x = (View) x.getParent()) top += x.getTop();
                    if (top + on.getHeight() > sv.getHeight()) y = top - sv.getHeight() / 2 + on.getHeight() / 2;
                }
            }
            sv.scrollTo(0, y);
            slid.put(name, y);
        });
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> { if (put[0]) slid.put(name, y); });
        return sv;
    }
    private TextView line(String s, float size, int color, boolean strong) { TextView t = words(s, size, color, strong); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); t.setTextDirection(View.TEXT_DIRECTION_RTL); return t; }
    private TextView value(Options.One o, float size) {
        TextView t = line(o.value, size, o.alert ? 0xffe0902a : th.muted, false);
        if (o.later != null) o.later.accept(t::setText);
        return t;
    }
    private Flip flip(Options.One o) { Flip f = new Flip(this, th, o.on); f.setContentDescription(o.name + "، " + (o.on ? "يعمل" : "متوقف")); f.setOnClickListener(v -> o.flip.run()); return f; }

    // ---------------------------------------------------------------- the page's frame: the sections, the title, the way back
    /** @return the room left for the body: {width, height} */
    private int[] shell(int at, Options.One open, FrameLayout body) {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int w = m.widthPixels, h = m.heightPixels;
        View content = findViewById(android.R.id.content);
        if (content.getHeight() > 0) { w = content.getWidth(); h = content.getHeight(); }   // as it is once laid out
        w -= content.getPaddingLeft() + content.getPaddingRight(); h -= content.getPaddingTop() + content.getPaddingBottom();
        LinearLayout col = new LinearLayout(this), head = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(3), 0, px(3), 0);
        boolean y = Ui.youth();
        if (y || open != null) head.addView(new Ui.Icon(this, open != null ? open.icon : Options.SIGNS[at], th.sand), new LinearLayout.LayoutParams(px(6), px(6)) {{ setMarginEnd(px(1.8f)); }});
        head.addView(line(open != null ? open.name : Options.TABS[at][1], 4.8f, th.fg, true), new LinearLayout.LayoutParams(-2, -2));
        if (open != null) head.addView(line(Options.TABS[at][1], 2.8f, th.muted, false), new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(2)); }});
        int top = px(10.6f);
        col.addView(head, new LinearLayout.LayoutParams(-1, top));
        col.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        if (y) {
            page = new Round.Page(this, th, this::back);
            stage = page.stage;
            dock(at);
            stage.addView(col, new FrameLayout.LayoutParams(-1, -1));
            setContentView(page);
            return new int[]{w, h - Math.round(17.4f * page.u) - top};
        }
        LinearLayout root = new LinearLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        int side = Math.round(w * .23f);
        root.addView(rail(at, h), new LinearLayout.LayoutParams(side, -1));
        View rule = new View(this);
        rule.setBackgroundColor(th.line);
        root.addView(rule, new LinearLayout.LayoutParams(1, -1));
        root.addView(col, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);
        return new int[]{w - side - 1, h - top};
    }
    private void dock(int at) {
        for (int k = 0; k < Options.TABS.length; k++) {
            int i = Round.right(this) ? k : Options.TABS.length - 1 - k;   // from the right whichever side the way back is on
            final String id = Options.TABS[i][0];
            if (!Options.shown(this, id)) continue;
            boolean on = i == at;
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER);
            if (on) b.setBackground(Ui.box(Round.hue(th, i), 0, px(20)));
            float du = page.u / u;   // the dock is of one height, whatever the text's size
            b.addView(new Ui.Icon(this, Options.SIGNS[i], on ? Round.hueInk(th) : th.muted), new LinearLayout.LayoutParams(px(4.8f * du), px(4.8f * du)));
            b.addView(line(Options.TABS[i][2], 2.6f * du, on ? Round.hueInk(th) : th.fg, true), new LinearLayout.LayoutParams(-2, -2));
            b.setContentDescription(Options.TABS[i][2]);
            b.setOnClickListener(v -> section(id));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Math.round(11.6f * page.u), 1);
            l.setMarginStart(px(1));
            page.dock.addView(b, l);
        }
    }
    private View rail(int at, int h) {
        LinearLayout side = new LinearLayout(this), rail = new LinearLayout(this), back = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(px(2), 0, px(2), px(2.6f));
        TextView name = line("الإعدادات", 4.8f, th.fg, true);
        name.setGravity(Gravity.CENTER_VERTICAL);
        side.addView(name, new LinearLayout.LayoutParams(-1, px(10.6f)) {{ setMarginStart(px(1)); }});
        rail.setOrientation(LinearLayout.VERTICAL);
        int each = Math.min(px(9.4f), (h - px(10.6f + 9.4f + 3.6f)) / Options.TABS.length - px(1));   // all seven in sight, whatever the text's size
        for (int i = 0; i < Options.TABS.length; i++) {
            final String id = Options.TABS[i][0];
            if (!Options.shown(this, id)) continue;
            boolean on = i == at;
            LinearLayout b = new LinearLayout(this);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(1), 0, px(2), 0);
            b.setBackground(on ? Ui.box(th.sand, 0, px(1.8f)) : Ui.box(th.panel, th.line, px(1.8f)));
            b.addView(new Ui.Icon(this, Options.SIGNS[i], on ? th.sandInk : th.sand), new LinearLayout.LayoutParams(px(4.8f), px(4.8f)));
            b.addView(line(Options.TABS[i][2], 3.3f, on ? th.sandInk : th.fg, true), new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.8f)); }});
            b.setContentDescription(Options.TABS[i][2]);
            b.setOnClickListener(v -> section(id));
            rail.addView(b, new LinearLayout.LayoutParams(-1, each) {{ bottomMargin = px(1); }});
        }
        side.addView(slide("rail", rail), new LinearLayout.LayoutParams(-1, 0, 1));
        back.setGravity(Gravity.CENTER);
        back.setBackground(Ui.box(th.panel2, th.line, px(1.8f)));
        back.addView(new Ui.Icon(this, Ui.Icon.BACK, th.fg), new LinearLayout.LayoutParams(px(4), px(4)) {{ setMarginEnd(px(1.4f)); }});
        back.addView(line("رجوع", 3.3f, th.fg, true), new LinearLayout.LayoutParams(-2, -2));
        back.setContentDescription("رجوع");
        back.setOnClickListener(v -> back());
        side.addView(back, new LinearLayout.LayoutParams(-1, px(9.4f)) {{ topMargin = px(1); }});
        return side;
    }

    // ---------------------------------------------------------------- the look: its choices, and the home screen beside them
    private void look(List<Options.One> all, FrameLayout body, int w, int h) {
        int g = px(2.4f), gap = px(2);
        int left = w - 2 * g - gap, side = Math.max(px(34), Math.min(Math.round(left * .46f), left - px(69)));   // the narrower the screen, the smaller the picture, not the buttons
        LinearLayout both = new LinearLayout(this), list = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, px(1));
        String group = "";
        for (Options.One o : all) {
            if (!o.group.equals(group)) list.addView(words(group = o.group, 3, th.sand, true), new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(.6f); bottomMargin = px(1); setMarginStart(px(1.4f)); }});
            list.addView(row(o), new LinearLayout.LayoutParams(-1, px(group.isEmpty() ? Ui.youth() ? 15 : 17.4f : 13)) {{ bottomMargin = px(1.6f); }});
        }
        both.addView(slide("rows", list), new LinearLayout.LayoutParams(0, -1, 1) {{ setMarginStart(g); }});
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(side, -1);
        l.setMarginStart(gap); l.setMarginEnd(g); l.bottomMargin = px(Ui.youth() ? 1 : 2.6f);
        both.addView(shown(side, h - l.bottomMargin), l);
        body.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }
    private Preview seen;
    private String seenAs = "";
    /** The home screen as it is, small, and the colours under it. */
    private View shown(int w, int h) {
        LinearLayout c = new LinearLayout(this), dots = null;
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(Ui.youth() ? Ui.box(th.panel, th.sand, px(5)) : Ui.box(th.panel, th.line, px(2.4f)));
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int in = px(2), n = Options.COLORS.length, one = Math.min(px(10), (w - 2 * in) / n), rim = Math.max(2, px(.3f));
        int ph = Math.min(Math.round((w - 2 * in - 2 * rim) * (m.heightPixels / (float) m.widthPixels)), h - px(17) - one), pw = Math.round(ph * (m.widthPixels / (float) m.heightPixels));
        String as = Ui.style + Ui.palette + Prefs.side(this) + th.day + pw + "x" + ph;
        if (seen == null || !as.equals(seenAs)) { seen = new Preview(this, pw, ph).still(th.day); seenAs = as; }
        if (seen.getParent() != null) ((ViewGroup) seen.getParent()).removeView(seen);
        View air = new View(this);
        c.addView(air, new LinearLayout.LayoutParams(1, 0, 1));
        c.addView(words("معاينة", 3.3f, th.fg, true), new LinearLayout.LayoutParams(-2, -2) {{ bottomMargin = px(1); }});
        FrameLayout f = new FrameLayout(this);
        f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        f.setBackgroundColor(th.sand);
        f.setPadding(rim, rim, rim, rim);
        f.addView(seen, new FrameLayout.LayoutParams(pw, ph));
        c.addView(f, new LinearLayout.LayoutParams(pw + 2 * rim, ph + 2 * rim));
        c.addView(words("لون الواجهة", 3.3f, th.fg, true), new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(1.6f); bottomMargin = px(.6f); }});
        boolean tall = h - ph > px(46);   // room under it: two lines of colours, with their names
        if (tall) one = Math.min(px(12), (w - 2 * in) / 4);
        int at = 0;
        for (String[] o : Options.COLORS) {
            boolean on = o[0].equals(Ui.palette);
            Swatch s = new Swatch(this, Options.color(o[0]), o[0].equals("vivid"), on, th.fg);
            s.setContentDescription(o[1]);
            s.setSelected(on);
            s.setOnClickListener(v -> { if (!on) Options.look(this, Ui.style, o[0]); });
            if (at++ % (tall ? 4 : n) == 0) {
                c.addView(dots = new LinearLayout(this), new LinearLayout.LayoutParams(-2, -2));
                dots.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            }
            if (!tall) { dots.addView(s, new LinearLayout.LayoutParams(one, one)); continue; }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(s, new LinearLayout.LayoutParams(one, one));
            cell.addView(line(o[1], Math.min(2.7f, .27f * ((w - 2 * in) / 4) / u), on ? th.fg : th.muted, on), new LinearLayout.LayoutParams(-2, -2));
            dots.addView(cell, new LinearLayout.LayoutParams((w - 2 * in) / 4, -2) {{ bottomMargin = px(1); }});
        }
        c.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        return c;
    }

    // ---------------------------------------------------------------- the other sections: a column for each group
    private void columns(List<Options.One> all, FrameLayout body, int w) {
        LinearLayout both = new LinearLayout(this), col = null;
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        boolean two = w > px(125);   // else one under the other
        both.setOrientation(two ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        both.setPadding(px(2.4f), 0, px(2.4f), px(1));
        String group = null;
        for (Options.One o : all) {
            if (!o.group.equals(group)) {
                group = o.group;
                boolean first = col == null;
                col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(words(group, 3, th.sand, true), new LinearLayout.LayoutParams(-2, -2) {{ bottomMargin = px(1); setMarginStart(px(1.4f)); }});
                both.addView(col, two ? new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(first ? 0 : px(2)); }} : new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1); }});
            }
            col.addView(row(o), new LinearLayout.LayoutParams(-1, px(Ui.youth() ? 12.4f : 14)) {{ bottomMargin = px(1.4f); }});
        }
        body.addView(slide("columns", both), new FrameLayout.LayoutParams(-1, -1));
    }
    /** Its sign and name at the right, what it is set by at the left. */
    private View row(Options.One o) {
        boolean y = Ui.youth();
        LinearLayout r = new LinearLayout(this), w = new LinearLayout(this);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(1.6f), 0, px(y ? 2.6f : 2), 0);
        r.setBackground(y ? Ui.box(th.panel, 0, px(5)) : Ui.box(th.panel, th.line, px(2)));
        r.addView(new Ui.Icon(this, o.icon, o.alert ? 0xffe0902a : th.sand), new LinearLayout.LayoutParams(px(5), px(5)));
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(line(o.name, 3.3f, th.fg, true));
        if (!o.value.isEmpty() || o.later != null) w.addView(value(o, 2.7f));
        r.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.8f)); setMarginEnd(px(1)); }});
        if (o.picks != null) r.addView(segments(o), new LinearLayout.LayoutParams(-2, px(9.4f)));
        else if (o.steps) r.addView(measure(o.name, o.now, 16, o.less, o.more), new LinearLayout.LayoutParams(-2, px(9.4f)));
        else if (o.on != null) r.addView(flip(o), new LinearLayout.LayoutParams(px(10), -1));
        if (o.sheet != null || o.go != null) {
            r.addView(new Ui.Icon(this, Ui.Icon.OUT, th.muted), new LinearLayout.LayoutParams(px(3), px(3)) {{ setMarginStart(px(.8f)); }});
            r.setOnClickListener(v -> touch(o));
        }
        r.setContentDescription(o.name);
        return r;
    }
    private View trough(LinearLayout b) { b.setBackground(Ui.youth() ? Ui.box(th.bg, th.line, px(6)) : Ui.box(th.bg, th.line, px(1.8f))); b.setPadding(px(.5f), px(.5f), px(.5f), px(.5f)); b.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); return b; }
    /** Two or three short choices side by side, always in the same places, one of them lit. */
    private View segments(Options.One o) {
        LinearLayout b = new LinearLayout(this);
        float most = 0;
        android.text.TextPaint tp = words("", 3.1f, 0, true).getPaint();
        boolean signs = o.picks[0].length > 2;
        for (Object[] c : o.picks) most = Math.max(most, tp.measureText((String) c[1]));
        int w = Math.round(most) + px(signs ? 8 : 3.4f);
        for (Object[] c : o.picks) {
            boolean on = c[0].equals(o.now);
            LinearLayout s = new LinearLayout(this);
            s.setGravity(Gravity.CENTER);
            if (on) s.setBackground(Ui.box(th.sand, 0, px(Ui.youth() ? 5.6f : 1.4f)));
            if (signs) s.addView(new Ui.Icon(this, (Integer) c[2], on ? th.sandInk : th.muted), new LinearLayout.LayoutParams(px(4), px(4)) {{ setMarginEnd(px(1)); }});
            s.addView(line((String) c[1], 3.1f, on ? th.sandInk : th.fg, true), new LinearLayout.LayoutParams(-2, -2));
            s.setContentDescription((String) c[1]);
            s.setSelected(on);
            s.setOnClickListener(v -> { if (!on) o.set.accept((String) c[0]); });
            b.addView(s, new LinearLayout.LayoutParams(w, -1));
        }
        return trough(b);
    }
    /** A measure between its less and more. */
    private View measure(String name, String now, float wide, Runnable less, Runnable more) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.addView(sign("−", name + " أقل", less), new LinearLayout.LayoutParams(px(9), -1));
        TextView n = line(now, 3.3f, th.fg, true);
        n.setGravity(Gravity.CENTER);
        b.addView(n, new LinearLayout.LayoutParams(px(wide), -2));
        b.addView(sign("+", name + " أكثر", more), new LinearLayout.LayoutParams(px(9), -1));
        return trough(b);
    }
    private View sign(String s, String name, Runnable r) {
        TextView t = line(s, 4.4f, r == null ? th.muted : th.fg, true);
        t.setGravity(Gravity.CENTER);
        t.setAlpha(r == null ? .35f : 1);
        t.setBackground(Ui.box(th.panel2, 0, px(Ui.youth() ? 5.6f : 1.4f)));
        t.setContentDescription(name);
        if (r != null) t.setOnClickListener(v -> r.run()); else t.setClickable(true);   // at the end: nothing, and not the row's
        return t;
    }

    // ---------------------------------------------------------------- one thing's own sheet
    private void sheet(Options.One o, FrameLayout body, int w) {
        LinearLayout both = new LinearLayout(this), list = new LinearLayout(this), beside = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setOrientation(LinearLayout.VERTICAL);
        beside.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, px(1));
        Laid laid = new Laid(list, beside, w > px(150) ? 2 : 1);
        if (o.on != null) list.addView(wide(o), new LinearLayout.LayoutParams(-1, px(11)) {{ bottomMargin = px(1.6f); }});
        o.sheet.accept(laid);
        boolean words = beside.getChildCount() > 0, choices = list.getChildCount() > 0;
        if (choices) both.addView(laid.top == null ? slide("sheet", list) : laid.under(slide("sheet", list)), new LinearLayout.LayoutParams(0, -1, 60) {{ setMarginStart(px(2.4f)); setMarginEnd(words ? px(2) : px(2.4f)); }});
        if (words) {
            beside.setPadding(px(3), px(2.4f), px(3), px(2.4f));
            FrameLayout card = new FrameLayout(this);
            card.setBackground(Ui.youth() ? Ui.box(th.panel, 0, px(5)) : Ui.box(th.panel, th.line, px(2.4f)));
            card.addView(slide("words", beside), new FrameLayout.LayoutParams(-1, -2));
            both.addView(card, new LinearLayout.LayoutParams(0, -2, 40) {{ setMarginEnd(px(2.4f)); if (!choices) setMarginStart(px(2.4f)); bottomMargin = px(2); }});
        }
        body.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }
    /** The switch of what is open, across its sheet. */
    private View wide(Options.One o) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(1), 0, px(Ui.youth() ? 3.2f : 2), 0);
        r.setBackground(Ui.youth() ? Ui.box(th.panel, 0, px(5)) : Ui.box(th.panel, th.line, px(2)));
        r.addView(line("مفعّل", 3.3f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1));
        Flip f = flip(o);
        f.setClickable(false);
        r.addView(f, new LinearLayout.LayoutParams(px(11), -1));
        r.setOnClickListener(v -> o.flip.run());
        return r;
    }
    /** The choices at the right, what they come to at the left. */
    private final class Laid implements Options.Sheet {
        private final LinearLayout col, beside;
        private final int across;
        private LinearLayout line;
        private int in;
        View top;   // stays over the list while it slides
        Laid(LinearLayout col, LinearLayout beside, int across) { this.col = col; this.beside = beside; this.across = across; }
        View under(View list) {
            LinearLayout c = new LinearLayout(SettingsActivity.this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.addView(top, new LinearLayout.LayoutParams(-1, px(10)) {{ bottomMargin = px(1.4f); }});
            c.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
            return c;
        }
        private void cell(LinearLayout col, View v, float h) {
            if (line == null || in == across) {
                col.addView(line = new LinearLayout(SettingsActivity.this), new LinearLayout.LayoutParams(-1, px(h)) {{ bottomMargin = px(1.2f); }});
                in = 0;
                for (int i = 0; i < across; i++) { final int k = i; line.addView(new View(SettingsActivity.this), new LinearLayout.LayoutParams(0, -1, 1) {{ setMarginStart(k > 0 ? px(1.4f) : 0); }}); }
            }
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) line.getChildAt(in).getLayoutParams();
            line.removeViewAt(in);
            line.addView(v, in++, l);
        }
        private View choice(String name, String under, boolean on, Runnable r) {
            LinearLayout b = new LinearLayout(SettingsActivity.this), w = new LinearLayout(SettingsActivity.this);
            boolean y = Ui.youth();
            int ink = on ? th.sandInk : th.fg;
            b.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(2.4f), 0, px(2.4f), 0);
            b.setBackground(Ui.box(on ? th.sand : th.panel, y || on ? 0 : th.line, px(y ? 5 : 2)));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(line(name, 3.2f, ink, true));
            if (!under.isEmpty()) w.addView(line(under, 2.6f, on ? Ui.alpha(th.sandInk, .8f) : th.muted, false));
            b.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            if (on) { b.addView(new Ui.Icon(SettingsActivity.this, Ui.Icon.DONE, ink), new LinearLayout.LayoutParams(px(4.4f), px(4.4f)) {{ setMarginStart(px(1)); }}); b.setTag("chosen"); }
            b.setContentDescription(name);
            b.setSelected(on);
            b.setOnClickListener(v -> r.run());
            return b;
        }
        @Override public void pick(String name, String under, boolean on, Runnable r) { cell(col, choice(name, under, on, r), under.isEmpty() ? 10 : 12); }
        @Override public void list(String hint, String[] names, int now, java.util.function.IntConsumer r) {
            EditText in = edit(hint, android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            top = in;
            Runnable fill = () -> {
                String q = bare(in.getText().toString());
                col.removeAllViews();
                line = null;
                for (int i = 0; i < names.length; i++) { final int k = i; if (bare(names[i]).contains(q)) cell(col, choice(names[i], "", i == now, () -> { if (k != now) r.accept(k); }), 10); }
                if (line == null) col.addView(words("لا أحد بهذا الاسم", 3.1f, th.muted, false));
            };
            fill.run();
            in.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable e) { fill.run(); }
            });
        }
        @Override public void press(String name, boolean strong, Runnable r) {
            TextView t = line(name, 3.2f, strong ? th.sandInk : th.fg, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(2), 0, px(2), 0);
            t.setBackground(strong ? Ui.box(th.sand, 0, px(Ui.youth() ? 5 : 2)) : Ui.box(th.panel2, Ui.youth() ? 0 : th.line, px(Ui.youth() ? 5 : 2)));
            t.setOnClickListener(v -> r.run());
            cell(col, t, 10);
        }
        @Override public void step(String name, String value, Runnable less, Runnable more) {
            LinearLayout b = new LinearLayout(SettingsActivity.this);
            b.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(1), 0, px(Ui.youth() ? 3.2f : 2), 0);
            b.setBackground(Ui.youth() ? Ui.box(th.panel, 0, px(5)) : Ui.box(th.panel, th.line, px(2)));
            b.addView(line(name, 3.3f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1));
            b.addView(measure(name, value, 13, less, more), new LinearLayout.LayoutParams(-2, px(9)));
            line = null;   // each on a line of its own
            col.addView(b, new LinearLayout.LayoutParams(-1, px(11)) {{ bottomMargin = px(1.2f); }});
        }
        @Override public void show(String s) { beside.addView(words(s, 3.5f, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.6f); }}); }
        @Override public void say(String s) { beside.addView(words(s, 3, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }}); }
        @Override public void put(View v, int w, int h) {
            line = null;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h);
            l.gravity = Gravity.CENTER_HORIZONTAL;
            l.bottomMargin = px(1.4f);
            col.addView(v, l);
        }
        @Override public View raw(String s) {
            TextView t = words(s, 2.4f, th.fg, false);
            t.setTextDirection(View.TEXT_DIRECTION_LTR);
            t.setPadding(px(2), px(1.4f), px(2), px(1.4f));
            t.setBackground(ground(false));
            return t;
        }
        private EditText edit(String hint, int type) {
            EditText in = new EditText(SettingsActivity.this);
            in.setInputType(type);
            in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            in.setHint(hint);
            in.setSingleLine(true);
            in.setTypeface(Ui.medium(SettingsActivity.this));
            in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 3.1f * u);
            in.setTextDirection(View.TEXT_DIRECTION_RTL);
            in.setTextColor(th.fg);
            in.setHintTextColor(th.muted);
            in.setPadding(px(2.6f), 0, px(2.6f), 0);
            in.setBackground(Ui.box(th.panel, th.line, px(Ui.youth() ? 5 : 2)));
            return in;
        }
        @Override public EditText field(String hint) {
            EditText in = edit(hint, android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            cell(col, in, 10);
            return in;
        }
    }
    /** A name as it is sought: the letters written in two ways as one, without spaces. */
    private static String bare(String s) { return s.replaceAll("[أإآ]", "ا").replace('ة', 'ه').replace('ى', 'ي').replaceAll("[\\s\\u064B-\\u0652\\u0640]", ""); }

    // ---------------------------------------------------------------- what is drawn
    /** On or off, seen from the seat: a filled track with its knob at the end, or an empty one. */
    static final class Flip extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Ui.Theme th;
        private final boolean on;
        Flip(Context c, Ui.Theme th, boolean on) { super(c); this.th = th; this.on = on; }
        @Override protected void onDraw(Canvas c) {
            float w = Math.min(getWidth() * .8f, getHeight() * 1.2f), h = w * .56f, x = (getWidth() - w) / 2, y = (getHeight() - h) / 2, r = h * .37f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? th.sand : Ui.mix(th.panel, th.fg, .16f));
            c.drawRoundRect(new RectF(x, y, x + w, y + h), h / 2, h / 2, p);
            p.setColor(on ? th.sandInk : th.muted);
            c.drawCircle(on ? x + h / 2 : x + w - h / 2, y + h / 2, r, p);   // right to left: on is at the left
        }
    }
    /** A colour of the look: a disc; «الزاهي» all of them round; the chosen one ringed and ticked. */
    static final class Swatch extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color, rim; private final boolean many, on;
        Swatch(Context c, int color, boolean many, boolean on, int rim) { super(c); this.color = color; this.many = many; this.on = on; this.rim = rim; }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * .74f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            if (many) p.setShader(new android.graphics.SweepGradient(x, y, new int[]{0xffff5a5a, 0xffffc93d, 0xffc8ff2e, 0xff2fe3a0, 0xff3d8bff, 0xffa04dff, 0xffff5a5a}, null));
            c.drawCircle(x, y, r, p);
            p.setShader(null);
            if (!on) return;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * .11f); p.setColor(rim);
            c.drawCircle(x, y, r * 1.2f, p);
            p.setStrokeWidth(r * .17f); p.setColor(0xff101614);
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            android.graphics.Path t = new android.graphics.Path();
            t.moveTo(x - r * .38f, y + r * .02f); t.lineTo(x - r * .1f, y + r * .3f); t.lineTo(x + r * .4f, y - r * .28f);
            c.drawPath(t, p);
        }
    }
}
