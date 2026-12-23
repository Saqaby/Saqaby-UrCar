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
 * «الإعدادات»: each thing with its value now, in seven sections (Options); its choices and its few words only when it is
 * touched. The classic: the sections, the section's things and the chosen one's choices side by side, nothing to go
 * into and come back from. «العصري»: the sections on the dock, the things as large tiles over it, and a tile opens into
 * the whole stage.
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
    @Override void back() { if (Ui.youth() && !one.isEmpty()) { one = ""; build(); } else finish(); }
    @Override public void onBackPressed() { back(); }

    /** A setting was changed: the service takes it, and the page shows it. */
    void changed() {
        if (PanelService.live != null) PanelService.live.applyPrefs();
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
        if (Ui.youth()) { if (open == null) { one = ""; tiles(at, all); } else whole(at, open, all.indexOf(open)); }
        else {
            if (open == null) for (Options.One o : all) if (open == null && o.sheet != null) open = o;
            one = open == null ? "" : open.key;
            panes(at, all, open);
        }
    }
    private void touch(Options.One o) {
        if (o.go != null) { o.go.run(); return; }
        slid.remove("sheet");
        one = o.key;
        build();
    }
    /** A list that slides, and stays where it was when the page is built again. */
    private ScrollView slide(String name, View in) {
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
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

    // ---------------------------------------------------------------- the classic: three side by side
    private void panes(int at, List<Options.One> all, Options.One open) {
        LinearLayout root = new LinearLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);

        LinearLayout side = new LinearLayout(this), rail = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackgroundColor(th.panel);
        side.setPadding(px(2.2f), px(2.6f), px(2.2f), px(2.4f));
        side.addView(words("الإعدادات", 4.6f, th.fg, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.8f); setMarginStart(px(1.6f)); }});
        rail.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < Options.TABS.length; i++) {
            final String id = Options.TABS[i][0];
            if (!Options.shown(this, id)) continue;
            boolean on = i == at;
            LinearLayout b = new LinearLayout(this);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(1), 0, px(1.6f), 0);
            if (on) b.setBackground(Ui.box(th.sand, 0, px(2)));
            b.addView(new Ui.Icon(this, Options.SIGNS[i], on ? th.sandInk : th.sand), new LinearLayout.LayoutParams(px(4.6f), px(4.6f)));
            b.addView(line(Options.TABS[i][1], 3.1f, on ? th.sandInk : th.fg, true), new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.4f)); }});
            b.setContentDescription(Options.TABS[i][1]);
            b.setOnClickListener(v -> section(id));
            rail.addView(b, new LinearLayout.LayoutParams(-1, px(9.4f)) {{ bottomMargin = px(.6f); }});
        }
        side.addView(slide("rail", rail), new LinearLayout.LayoutParams(-1, 0, 1));
        TextView back = line("رجوع", 3.1f, th.fg, true);
        back.setGravity(Gravity.CENTER);
        back.setBackground(Ui.box(th.panel2, th.line, px(2)));
        back.setOnClickListener(v -> back());
        side.addView(back, new LinearLayout.LayoutParams(-1, px(9)) {{ topMargin = px(1); }});
        root.addView(side, new LinearLayout.LayoutParams(0, -1, 25));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(px(2.4f), px(2), px(2.4f), px(3));
        String group = null;
        LinearLayout box = null;
        for (Options.One o : all) {
            if (!o.group.equals(group)) {
                group = o.group;
                if (!group.isEmpty()) mid.addView(words(group, 2.8f, th.sand, true), new LinearLayout.LayoutParams(-2, -2) {{ topMargin = px(1); bottomMargin = px(.8f); setMarginStart(px(1.4f)); }});
                box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setBackground(Ui.box(th.panel, th.line, px(2.4f)));
                box.setPadding(px(.7f), px(.7f), px(.7f), px(.7f));
                mid.addView(box, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.4f); }});
            }
            box.addView(row(o, open != null && o.key.equals(open.key)), new LinearLayout.LayoutParams(-1, px(10.4f)));
        }
        root.addView(slide("rows", mid), new LinearLayout.LayoutParams(0, -1, 39));

        View rule = new View(this);
        rule.setBackgroundColor(th.line);
        root.addView(rule, new LinearLayout.LayoutParams(1, -1));
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(px(3), px(.6f), px(3), px(3));
        LinearLayout last = new LinearLayout(this);   // the name stays while the choices slide
        last.setOrientation(LinearLayout.VERTICAL);
        if (open != null) {
            last.addView(words(open.name, 4.4f, th.fg, true), new LinearLayout.LayoutParams(-1, -2) {{ setMargins(px(3), px(2.4f), px(3), px(1.2f)); }});
            if (open.on != null) sheet.addView(wide(open), new LinearLayout.LayoutParams(-1, px(10)) {{ bottomMargin = px(1.4f); }});
            open.sheet.accept(new Laid(sheet, 1));
        }
        last.addView(slide("sheet", sheet), new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(last, new LinearLayout.LayoutParams(0, -1, 36));
        setContentView(root);
    }
    private View row(Options.One o, boolean open) {
        LinearLayout r = new LinearLayout(this), w = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(1), 0, px(1.6f), 0);
        if (open) r.setBackground(Ui.box(Ui.alpha(th.sand, .14f), Ui.alpha(th.sand, .6f), px(1.8f)));
        r.addView(new Ui.Icon(this, o.icon, th.sand), new LinearLayout.LayoutParams(px(4.4f), px(4.4f)));
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(line(o.name, 3.2f, th.fg, true));
        w.addView(value(o, 2.6f));
        r.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.6f)); }});
        if (o.on != null) r.addView(flip(o), new LinearLayout.LayoutParams(px(10), -1));
        else if (o.go != null) r.addView(new Ui.Icon(this, Ui.Icon.OUT, th.muted), new LinearLayout.LayoutParams(px(3), px(3)) {{ setMarginEnd(px(1)); }});
        r.setContentDescription(o.name);
        r.setOnClickListener(v -> touch(o));
        return r;
    }
    /** The switch of what is open, across its sheet. */
    private View wide(Options.One o) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(1), 0, px(Ui.youth() ? 3.4f : 2), 0);
        r.setBackground(ground(o.on));
        r.addView(line(o.on ? "يعمل" : "متوقف", 3.4f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1));
        Flip f = flip(o);
        f.setClickable(false);
        r.addView(f, new LinearLayout.LayoutParams(px(11), -1));
        r.setOnClickListener(v -> o.flip.run());
        return r;
    }

    // ---------------------------------------------------------------- «العصري»: tiles, and one over the whole stage
    private void tiles(int at, List<Options.One> all) {
        page = new Round.Page(this, th, this::back);
        stage = page.stage;
        for (int k = 0; k < Options.TABS.length; k++) {
            int i = Round.right(this) ? k : Options.TABS.length - 1 - k;   // from the right whichever side the way back is on
            final String id = Options.TABS[i][0];
            if (!Options.shown(this, id)) continue;
            boolean on = i == at;
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER);
            if (on) b.setBackground(Ui.box(Round.hue(th, i), 0, px(20)));
            b.addView(new Ui.Icon(this, Options.SIGNS[i], on ? Round.hueInk(th) : th.muted), new LinearLayout.LayoutParams(px(4.8f), px(4.8f)));
            TextView t = line(Options.TABS[i][2], 2.6f, on ? Round.hueInk(th) : th.fg, true);
            b.addView(t, new LinearLayout.LayoutParams(-2, -2));
            b.setContentDescription(Options.TABS[i][1]);
            b.setOnClickListener(v -> section(id));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Math.round(11.6f * page.u), 1);
            l.setMarginStart(px(1));
            page.dock.addView(b, l);
        }
        LinearLayout col = new LinearLayout(this), line = null;
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(px(2), px(1.6f), px(2), px(1));
        int across = getResources().getDisplayMetrics().widthPixels > 210 * u ? 4 : 3, in = 0, n = 0;
        String group = null;
        for (Options.One o : all) {
            if (!o.group.equals(group)) {
                fill(line, across - in);
                group = o.group; in = 0; line = null;
                if (!group.isEmpty()) col.addView(words(group, 3, th.sand, true), new LinearLayout.LayoutParams(-2, -2) {{ setMarginStart(px(2)); bottomMargin = px(.8f); topMargin = px(.4f); }});
            }
            if (line == null || in == across) { col.addView(line = new LinearLayout(this), new LinearLayout.LayoutParams(-1, px(15.6f)) {{ bottomMargin = px(1.4f); }}); in = 0; }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            if (in > 0) l.setMarginStart(px(1.4f));
            line.addView(tile(o, n++), l);
            in++;
        }
        fill(line, across - in);
        stage.addView(slide("rows", col), new FrameLayout.LayoutParams(-1, -1));
        setContentView(page);
    }
    private void fill(LinearLayout line, int room) { for (int i = 0; line != null && i < room; i++) line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1) {{ setMarginStart(px(1.4f)); }}); }
    private View tile(Options.One o, int i) {
        LinearLayout t = new LinearLayout(this), w = new LinearLayout(this);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(1.8f), 0, px(1.4f), 0);
        t.setBackground(Ui.box(th.panel, 0, px(8)));
        boolean dim = o.on != null && !o.on;   // what is off is seen to be, before it is read
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.box(dim ? th.panel2 : Round.hue(th, i), 0, px(6)));
        b.addView(new Ui.Icon(this, o.icon, dim ? th.muted : Round.hueInk(th)), new FrameLayout.LayoutParams(px(5.2f), px(5.2f), Gravity.CENTER));
        t.addView(b, new LinearLayout.LayoutParams(px(9.6f), px(9.6f)));
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(line(o.name, 3.2f, th.fg, true));
        w.addView(value(o, 2.7f));
        t.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(1.6f)); }});
        if (o.on != null) t.addView(flip(o), new LinearLayout.LayoutParams(px(10), -1));
        t.setContentDescription(o.name);
        t.setOnClickListener(v -> touch(o));
        return t;
    }
    private void whole(int at, Options.One o, int i) {
        frame(o.name, Options.TABS[at][1]);
        LinearLayout both = new LinearLayout(this), hero = new LinearLayout(this), list = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(px(2.4f), px(1), px(2.4f), px(1));
        hero.setBackground(Ui.box(th.panel, 0, px(8)));
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.box(Round.hue(th, i), 0, px(20)));
        b.addView(new Ui.Icon(this, o.icon, Round.hueInk(th)), new FrameLayout.LayoutParams(px(12), px(12), Gravity.CENTER));
        hero.addView(b, new LinearLayout.LayoutParams(px(24), px(24)));
        TextView v = words(o.value, 4.2f, o.alert ? 0xffe0902a : th.fg, true);   // its name is on the dock
        v.setGravity(Gravity.CENTER);
        hero.addView(v, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2.6f); }});
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(0, -1, 26);
        hl.setMargins(px(2), px(2), px(2), 0);
        both.addView(hero, hl);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(2), px(2), 0, px(1));
        if (o.on != null) list.addView(wide(o), new LinearLayout.LayoutParams(-1, px(12)) {{ bottomMargin = px(1.6f); }});
        o.sheet.accept(new Laid(list, 2));
        both.addView(slide("sheet", list), new LinearLayout.LayoutParams(0, -1, 74));
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
    }

    // ---------------------------------------------------------------- the choices
    /** One under another in the classic; in «العصري» two side by side, larger. */
    private final class Laid implements Options.Sheet {
        private final LinearLayout col;
        private final int across;
        private LinearLayout line;
        private int in;
        Laid(LinearLayout col, int across) { this.col = col; this.across = across; }
        private void cell(View v, float h) {
            if (line == null || in == across) {
                col.addView(line = new LinearLayout(SettingsActivity.this), new LinearLayout.LayoutParams(-1, px(h)) {{ bottomMargin = px(1.2f); }});
                in = 0;
                for (int i = 0; i < across; i++) line.addView(new View(SettingsActivity.this), new LinearLayout.LayoutParams(0, -1, 1) {{ setMarginStart(line.getChildCount() > 0 ? px(1.4f) : 0); }});
            }
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) line.getChildAt(in).getLayoutParams();
            line.removeViewAt(in);
            line.addView(v, in++, l);
        }
        @Override public void pick(String name, String under, boolean on, View art, Runnable r) {
            LinearLayout b = new LinearLayout(SettingsActivity.this), w = new LinearLayout(SettingsActivity.this);
            boolean y = Ui.youth(), full = y && on;
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(y ? 2.6f : 1.8f), 0, px(y ? 2.6f : 1.8f), 0);
            b.setBackground(y ? Ui.box(on ? th.sand : th.panel, 0, px(8)) : Ui.box(on ? Ui.alpha(th.sand, .14f) : th.panel, on ? th.sand : th.line, px(2)));
            if (art != null) b.addView(art, new LinearLayout.LayoutParams(px(art instanceof Sketch ? 16 : 11), px(9)) {{ setMarginEnd(px(1.8f)); }});
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(line(name, 3.2f, full ? th.sandInk : th.fg, true));
            if (!under.isEmpty()) w.addView(line(under, 2.6f, full ? Ui.alpha(th.sandInk, .8f) : th.muted, false));
            b.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            if (on) { b.addView(new Ui.Icon(SettingsActivity.this, Ui.Icon.DONE, full ? th.sandInk : th.sand), new LinearLayout.LayoutParams(px(4.4f), px(4.4f)) {{ setMarginStart(px(1)); }}); b.setTag("chosen"); }
            b.setContentDescription(name);
            b.setSelected(on);
            b.setOnClickListener(v -> { if (!on || name.startsWith("تطبيق أختاره")) r.run(); });
            cell(b, art != null || !under.isEmpty() || y ? 12.6f : 9.4f);
        }
        @Override public void press(String name, boolean strong, Runnable r) {
            TextView t = line(name, 3.2f, strong ? th.sandInk : th.fg, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(2), 0, px(2), 0);
            t.setBackground(strong ? Ui.box(th.sand, 0, px(Ui.youth() ? 8 : 2)) : Ui.youth() ? Ui.box(th.panel2, 0, px(8)) : Ui.box(th.panel, th.line, px(2)));
            t.setOnClickListener(v -> r.run());
            cell(t, Ui.youth() ? 12.6f : 9.4f);
        }
        @Override public void step(String name, String value, Runnable less, Runnable more) {
            LinearLayout b = new LinearLayout(SettingsActivity.this);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(1), 0, px(Ui.youth() ? 3.2f : 1.8f), 0);
            b.setBackground(ground(false));
            b.addView(line(name, 3.2f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1));
            b.addView(sign("−", name + " أقل", less), new LinearLayout.LayoutParams(px(8), px(8)));
            TextView n = line(value, 3.8f, th.sand, true);
            n.setGravity(Gravity.CENTER);
            b.addView(n, new LinearLayout.LayoutParams(px(8), -2));
            b.addView(sign("+", name + " أكثر", more), new LinearLayout.LayoutParams(px(8), px(8)));
            cell(b, Ui.youth() ? 12.6f : 10);
        }
        private View sign(String s, String name, Runnable r) {
            TextView t = line(s, 4.4f, r == null ? th.muted : th.fg, true);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(r == null ? .4f : 1);
            t.setBackground(Ui.youth() ? Ui.box(th.panel2, 0, px(4)) : Ui.box(th.panel2, th.line, px(1.6f)));
            t.setContentDescription(name);
            if (r != null) t.setOnClickListener(v -> r.run());
            return t;
        }
        @Override public void say(String s) { line = null; col.addView(words(s, 2.9f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(.6f); bottomMargin = px(1.6f); }}); }
        @Override public void put(View v, int w, int h) {
            line = null;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h);
            l.gravity = Gravity.CENTER_HORIZONTAL;
            l.bottomMargin = px(1.4f);
            col.addView(v, l);
        }
        @Override public View discs(int... c) { return new Discs(SettingsActivity.this, c, th.line); }
        @Override public View sketch(boolean youth) { return new Sketch(SettingsActivity.this, youth, th); }
        @Override public View raw(String s) {
            TextView t = words(s, 2.4f, th.fg, false);
            t.setTextDirection(View.TEXT_DIRECTION_LTR);
            t.setPadding(px(2), px(1.4f), px(2), px(1.4f));
            t.setBackground(ground(false));
            return t;
        }
        @Override public EditText field(String hint) {
            EditText in = new EditText(SettingsActivity.this);
            in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            in.setHint(hint);
            in.setSingleLine(true);
            in.setTypeface(Ui.medium(SettingsActivity.this));
            in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 3.1f * u);
            in.setTextColor(th.fg);
            in.setHintTextColor(th.muted);
            in.setPadding(px(2.6f), 0, px(2.6f), 0);
            in.setBackground(ground(false));
            cell(in, Ui.youth() ? 12.6f : 9.4f);
            return in;
        }
    }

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
    /** Three of a look's colours. */
    static final class Discs extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] of; private final int rim;
        Discs(Context c, int[] of, int rim) { super(c); this.of = of; this.rim = rim; }
        @Override protected void onDraw(Canvas c) {
            float r = Math.min(getHeight() * .42f, getWidth() / 4.6f), step = r * 1.25f, x = getWidth() / 2f + step;
            for (int k : of) {
                p.setStyle(Paint.Style.FILL); p.setColor(k); c.drawCircle(x, getHeight() / 2f, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, r * .06f)); p.setColor(rim); c.drawCircle(x, getHeight() / 2f, r, p);
                x -= step;
            }
        }
    }
    /** A design in a few strokes. */
    static final class Sketch extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean youth; private final Ui.Theme th;
        Sketch(Context c, boolean youth, Ui.Theme th) { super(c); this.youth = youth; this.th = th; }
        private void box(Canvas c, float l, float t, float r, float b, int color) { float w = getWidth() / 16f, h = getHeight() / 9f; p.setColor(color); c.drawRoundRect(new RectF(l * w, t * h, r * w, b * h), w * .5f, w * .5f, p); }
        @Override protected void onDraw(Canvas c) {
            int a = Ui.mix(th.bg, th.sand, .35f), b = Ui.mix(th.bg, th.fg, .3f);
            box(c, 0, 0, 16, 9, th.bg);
            if (youth) {
                box(c, .6f, .6f, 7.8f, 3.6f, b); box(c, 8.2f, .6f, 15.4f, 3.6f, b); box(c, .6f, 4, 7.8f, 7, b); box(c, 8.2f, 4, 15.4f, 7, b); box(c, .6f, 7.5f, 15.4f, 8.5f, a);
                p.setColor(th.bg); c.drawCircle(getWidth() / 2f, getHeight() * 3.8f / 9, getHeight() * .37f, p);
                p.setColor(th.sand); c.drawCircle(getWidth() / 2f, getHeight() * 3.8f / 9, getHeight() * .32f, p);
            } else {
                box(c, .6f, .6f, 6, 2.4f, b); box(c, .6f, 2.8f, 6, 6.2f, b); box(c, .6f, 6.6f, 6, 8.4f, a);
                box(c, 6.4f, .6f, 15.4f, 4.4f, b); box(c, 6.4f, 4.8f, 15.4f, 5.8f, a); box(c, 6.4f, 6.2f, 15.4f, 8.4f, b);
                p.setColor(th.sand); c.drawCircle(getWidth() * .82f, getHeight() * 2.5f / 9, getHeight() * .15f, p);
            }
        }
    }
}
