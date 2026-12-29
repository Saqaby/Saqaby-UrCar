package sa.urcar.home;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * «بودكاست» in the audio library: the podcasts the owner chose (assets/podcasts.json, podcasts.yml, from their public
 * RSS feeds or an archive.org item; the sound plays from their own links, nothing copied), the shows as chips. Each show's parts as tabs, the episodes in
 * order; one plays in the library's own player (its bar, ±15 s, its place remembered), the last heard marked, and
 * «تابع» goes on from where it stopped.
 */
public class PodcastActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private Ui.Theme th;
    private LinearLayout list;
    private ScrollView sv;
    private PlayerBar bar;
    private String shown = "";   // the episode marked when the list was built: another one playing, it is built again
    /** Each second: the player, and the list again when what plays has changed (the next tapped, one ended, stopped). */
    private final Runnable tick = new Runnable() { @Override public void run() { follow(); h.postDelayed(this, 1000); } };
    private void follow() {
        if (disc != null) disc.update(); else bar.update();
        if (!mark().equals(shown)) build();
    }
    /** What the list marks: the episode playing, else the last one heard. */
    private String mark() {
        Listen l = listen();
        if (l == null) return "";
        String playing = l.on() && l.episode() ? l.rid.substring(4) : "";
        return (playing.isEmpty() ? "last:" + l.lastEpisode() : "on:" + playing);
    }
    private JSONArray shows;
    private int show, part = -1;

    private static java.util.List<JSONObject> mine(Context c) { return Guest.hidesSound(c) ? new java.util.ArrayList<>() : MyPodcasts.shows(c); }
    /** The app's own shows, without those added on this screen. */
    static JSONArray own(Context c) { JSONArray a = load(c), out = new JSONArray(); for (int i = 0; i < a.length(); i++) if (!a.optJSONObject(i).optBoolean("mine")) out.put(a.optJSONObject(i)); return out; }
    static JSONArray load(Context c) {
        try { JSONArray a = new JSONArray(), app = app(c); for (int i = 0; i < app.length(); i++) a.put(app.optJSONObject(i)); for (JSONObject s : mine(c)) a.put(s); return a; }   // the ones added on this screen, after the app's own
        catch (Exception e) { JSONArray a = new JSONArray(); for (JSONObject s : mine(c)) a.put(s); return a; }
    }
    private static JSONArray app;   // the app's own shows, read once: the page and the phone ask for them again and again, and nobody writes in them
    private static synchronized JSONArray app(Context c) throws Exception {
        if (app != null) return app;
        try (java.io.InputStream in = c.getAssets().open("podcasts.json")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return app = new JSONObject(b.toString("UTF-8")).getJSONArray("shows");
        }
    }
    /** «قصة النور 3 في المدينة | 38 | الشيخ فهد الجريوي» → «الحلقة ٣٨»; one with a name of its own keeps it. */
    static String label(String title) {
        String t = title.replaceAll("\\s*[|│]*\\s*(لل?شيخ|الشيخ)\\s*:?.*$", "")
                .replaceAll("قصة\\s*الن\\S*ور\\s*(\\d+\\s*)?(\\([^)]*\\))?\\s*(في\\s+(مكة|المدينة))?", " ")
                .replaceAll("[|│]", " ").replaceAll("\\s+", " ").trim();
        if (t.matches("\\d+")) return "الحلقة " + Ui.ar(t);
        return t.isEmpty() ? title : Ui.ar(t);
    }

    /** An episode with its own number («n», archive.org) keeps its title as it is; a feed's is shortened by label(). */
    static String name(JSONObject e) { return e.has("n") ? Ui.ar(e.optString("title")) : label(e.optString("title")); }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { Hush.touch(e); return super.dispatchTouchEvent(e); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        shows = load(this);
        if (Ui.youth()) { round(); return; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(36, 22, 36, 18);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, 32, Ui.medium(this), th.fg);
        title.setText("بودكاست");
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(chip("المكتبة الصوتية", false, this::finish));   // its player: the bar, ±15 s, pause and stop
        root.addView(top);
        sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1) {{ topMargin = 14; }});
        bar = new PlayerBar(this, th);   // the episode playing: its player here, so the page stays on the show
        bar.changed = this::follow;
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 10; }});
        setContentView(root);
    }
    @Override protected void onResume() {
        super.onResume();
        shows = load(this);
        build();
        h.post(tick);
        new Thread(() -> { if (MyPodcasts.refreshOld(this)) h.post(() -> { shows = load(this); if (!isFinishing()) build(); }); }).start();   // once a day
    }

    private void removeShow(JSONObject s) {
        if (Guest.on(this)) return;
        new android.app.AlertDialog.Builder(this).setTitle("حذف «" + s.optString("name") + "»")
                .setMessage("تُحذف من هذه الشاشة، ولا يمكن إضافتها مرة أخرى.")
                .setPositiveButton("احذف", (d, w) -> { MyPodcasts.remove(this, s.optString("id")); shows = load(this); show = 0; part = 0; build(); })
                .setNegativeButton("لا", null).show();
    }

    private Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }

    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private void build() {
        if (disc != null) { roundBuild(); return; }
        final int y = sv.getScrollY();   // built again while listening: the list stays where it was
        shown = mark();
        sv.post(() -> sv.scrollTo(0, y));
        list.removeAllViews();
        if (shows.length() == 0) { list.addView(note("لا بودكاست بعد.")); return; }
        Listen l = listen();
        String playing = l != null && l.on() && l.episode() ? l.rid.substring(4) : "";
        String last = l == null ? "" : l.lastEpisode();
        String mark = !playing.isEmpty() ? playing : last;
        if (part < 0) for (int i = 0; i < shows.length(); i++) if (find(shows.optJSONObject(i).optJSONArray("parts"), mark) != null) show = i;   // opens on the one last heard
        if (show >= shows.length()) show = 0;
        JSONObject s = shows.optJSONObject(show);
        JSONArray parts = s.optJSONArray("parts");
        int[] at = find(parts, mark);
        if (part < 0) part = at != null ? at[0] : 0;

        if (shows.length() > 1) {   // the shows: «قصة النور», «في ظلال السيرة» …
            LinearLayout st = new LinearLayout(this);
            for (int i = 0; i < shows.length(); i++) {
                final int ii = i;
                st.addView(chip(shows.optJSONObject(i).optString("name"), i == show, () -> { if (show != ii) { show = ii; part = 0; build(); } }));
            }
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);   // more shows than the width
            hs.setHorizontalScrollBarEnabled(false);
            hs.addView(st);
            list.addView(hs, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = 14; }});
            final View open = st.getChildAt(show);   // the row is built again at each choice: the open one stays in sight
            hs.addOnLayoutChangeListener((v, l0, t0, r0, b0, ol, ot, or, ob) -> hs.scrollTo(open.getLeft() - (hs.getWidth() - open.getWidth()) / 2, 0));
        }

        TextView name = Ui.text(this, 30, Ui.display(this), th.sand);
        name.setText(s.optString("name"));
        list.addView(name);
        TextView by = Ui.text(this, 20, Ui.regular(this), th.muted);
        by.setText(s.optString("by").isEmpty() ? s.optString("source") : s.optString("by") + " · " + s.optString("source"));
        list.addView(by, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 2; }});
        if (s.optBoolean("mine")) {   // added on this screen: it can be taken off
            final JSONObject ms = s;
            TextView del = chip("حذف هذه السلسلة", false, () -> removeShow(ms));
            list.addView(del, new LinearLayout.LayoutParams(-2, -2) {{ topMargin = 10; }});
        }

        if (at != null && playing.isEmpty()) {   // go on with the last one heard, from where it stopped
            TextView go = Ui.text(this, 24, Ui.medium(this), th.sandInk);
            JSONObject e = parts.optJSONObject(at[0]).optJSONArray("episodes").optJSONObject(at[1]);
            go.setText("▶  تابع: " + parts.optJSONObject(at[0]).optString("name") + "، " + name(e));
            go.setPadding(26, 16, 26, 16);
            go.setBackground(Ui.box(th.sand, 0, 14));
            go.setOnClickListener(v -> { if (PanelService.live != null) PanelService.live.listenOn(); follow(); });
            list.addView(go, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 16; }});
        }

        LinearLayout tabs = new LinearLayout(this);
        for (int p = 0; p < parts.length(); p++) {
            final int pp = p;
            JSONObject po = parts.optJSONObject(p);
            tabs.addView(chip(po.optString("name") + "  (" + Ui.ar(po.optJSONArray("episodes").length()) + ")", p == part, () -> { part = pp; build(); }));
        }
        android.widget.HorizontalScrollView ts = new android.widget.HorizontalScrollView(this);   // a long show: many parts
        ts.setHorizontalScrollBarEnabled(false);
        ts.addView(tabs);
        list.addView(ts, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 18; }});

        if (part >= parts.length()) part = 0;
        JSONArray eps = parts.optJSONObject(part).optJSONArray("episodes");
        for (int i = 0; i < eps.length(); i++) {
            JSONObject e = eps.optJSONObject(i);
            final String id = e.optString("id"), url = e.optString("url"), t = e.optString("title");
            boolean on = id.equals(mark);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(22, 14, 22, 14);
            row.setBackground(on ? Ui.box(th.panel2, th.sand, 14) : Ui.box(th.panel, th.line, 14));
            TextView n = Ui.text(this, 22, Ui.medium(this), th.sand);
            n.setText(Ui.ar(e.optInt("n", i + 1)));   // a show in parts of 100 goes on counting
            n.setGravity(Gravity.CENTER);
            row.addView(n, new LinearLayout.LayoutParams(64, -2));
            TextView tt = Ui.text(this, 22, Ui.regular(this), th.fg);
            tt.setText(name(e));
            tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(12);
            row.addView(tt, tl);
            int left = l == null ? 0 : l.episodeAt(id) / 1000;   // begun and not finished: it goes on from there
            if (on || left > 0) {
                TextView m = Ui.text(this, 18, Ui.medium(this), on ? th.sand : th.muted);
                String from = left > 0 ? "من " + Ui.ar(String.format(java.util.Locale.US, "%d:%02d", left / 60, left % 60)) : "";
                m.setText(id.equals(playing) ? "يعمل الآن" : on ? "آخر ما سمعت" + (from.isEmpty() ? "" : "، " + from) : from);
                row.addView(m);
            }
            row.setOnClickListener(v -> {
                if (PanelService.live == null) return;
                PanelService.live.listenEpisode(id, s.optString("name"), url, t);
                follow();   // the player at the bottom of this page; the list stays on the show
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 8; }});
        }
        list.addView(note(s.optBoolean("mine") ? "أضفتها أنت، ومحفوظة على هذه الشاشة وحدها ولا تظهر في غيرها. تعمل من رابطها مباشرة وتحتاج إنترنت، وتُحدَّث يوميًا عند فتح هذه الصفحة."
                : "الحلقات من " + s.optString("source") + "، وتعمل من رابطها مباشرة دون نسخها، وتحتاج إنترنت. تُحدَّث القائمة أسبوعيًا."));
    }
    // ---------------------------------------------------------------- «العصري»: the player a disc, the shows, their parts and the episodes belts beside it
    private Round.Disc disc;
    private Round.Page page;
    private Round.Belt shelf, belt;
    private LinearLayout parts;
    private android.widget.HorizontalScrollView partsRow;
    private TextView[] say;
    private View erase;
    private String belted = "";   // the show and part in the belt: another one, it starts at its place

    private void round() {
        page = new Round.Page(this, th, this::finish);
        float u = page.u;
        boolean left = !Round.right(this);
        int d = Math.round(Math.min(76 * u, getResources().getDisplayMetrics().widthPixels * .36f)), m = Math.round(2.4f * u);
        disc = new Round.Disc(this, th, Ui.QUOTE, d, "اختر حلقة");
        disc.changed = this::follow;
        android.widget.FrameLayout.LayoutParams dl = new android.widget.FrameLayout.LayoutParams(d, d, Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
        dl.leftMargin = dl.rightMargin = m;
        page.stage.addView(disc, dl);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        shelf = new Round.Belt(this, 1, 34 * u, 1.6f * u);
        col.addView(shelf, new LinearLayout.LayoutParams(-1, Math.round(17 * u)));
        partsRow = new android.widget.HorizontalScrollView(this);
        partsRow.setHorizontalScrollBarEnabled(false);
        partsRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        parts = new LinearLayout(this);
        partsRow.addView(parts);
        col.addView(partsRow, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Math.round(1.8f * page.u); }});
        belt = new Round.Belt(this, 4, 48 * u, 1.3f * u);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, 0, 1);
        bl.topMargin = Math.round(1.8f * u);
        col.addView(belt, bl);
        android.widget.FrameLayout.LayoutParams cl = new android.widget.FrameLayout.LayoutParams(-1, -1);
        cl.leftMargin = left ? d + 2 * m : m; cl.rightMargin = left ? m : d + 2 * m; cl.topMargin = m;
        page.stage.addView(col, cl);
        say = page.say(th);
        erase = page.word(Ui.Icon.TRASH, "حذف السلسلة", th, false, () -> { JSONObject s = shows.optJSONObject(show); if (s != null && s.optBoolean("mine")) removeShow(s); });
        page.word(Ui.Icon.PHONES, "القرآن", th, true, this::finish);
        setContentView(page);
    }
    private void roundBuild() {
        shown = mark();
        float u = page.u;
        disc.update();
        final int fromEnd = belt.cells.getWidth() - belt.getScrollX();
        Listen l = listen();
        String playing = l != null && l.on() && l.episode() ? l.rid.substring(4) : "", last = l == null ? "" : l.lastEpisode(), mark = !playing.isEmpty() ? playing : last;
        shelf.cells.removeAllViews(); parts.removeAllViews(); belt.cells.removeAllViews();
        erase.setVisibility(View.GONE);
        if (shows.length() == 0) { say[0].setText("لا بودكاست بعد"); return; }
        if (part < 0) for (int i = 0; i < shows.length(); i++) if (find(shows.optJSONObject(i).optJSONArray("parts"), mark) != null) show = i;
        if (show >= shows.length()) show = 0;
        JSONObject s = shows.optJSONObject(show);
        JSONArray ps = s.optJSONArray("parts");
        int[] at = find(ps, mark);
        if (part < 0) part = at != null ? at[0] : 0;
        if (part >= ps.length()) part = 0;
        for (int i = 0; i < shows.length(); i++) {   // the shows: covers of their own colour, the open one whole
            final int ii = i;
            JSONObject o = shows.optJSONObject(i);
            boolean on = i == show;
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setPadding(Math.round(3 * u), 0, Math.round(3 * u), 0);
            c.setBackground(Ui.box(on ? Round.hue(th, i + 1) : th.panel, 0, 5 * u));
            TextView n = Ui.text(this, 3.9f * u, Ui.display(this), on ? Round.hueInk(th) : th.fg);
            n.setText(o.optString("name")); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView b = Ui.text(this, 2.4f * u, Ui.regular(this), on ? Round.hueInk(th) : th.muted);
            b.setText(o.optString("by")); b.setSingleLine(false); b.setMaxLines(2); b.setEllipsize(android.text.TextUtils.TruncateAt.END); b.setLineSpacing(0, .85f);
            c.addView(n, new LinearLayout.LayoutParams(-1, -2));
            c.addView(b, new LinearLayout.LayoutParams(-1, -2));
            c.setOnClickListener(v -> { if (show != ii) { show = ii; part = 0; build(); } });
            shelf.cells.addView(c);
        }
        for (int p = 0; p < ps.length(); p++) {
            final int pp = p;
            JSONObject o = ps.optJSONObject(p);
            parts.addView(Round.pill(this, th, o.optString("name") + "  (" + Ui.ar(o.optJSONArray("episodes").length()) + ")", p == part, () -> { part = pp; build(); }));
        }
        JSONArray eps = ps.optJSONObject(part).optJSONArray("episodes");
        for (int i = 0; i < eps.length(); i++) {
            JSONObject e = eps.optJSONObject(i);
            final String id = e.optString("id"), url = e.optString("url"), t = e.optString("title");
            boolean on = id.equals(playing), was = !on && id.equals(mark);
            int left = l == null ? 0 : l.episodeAt(id) / 1000;
            LinearLayout row = new LinearLayout(this);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Math.round(1.4f * u), 0, Math.round(2.2f * u), 0);
            row.setBackground(Ui.box(on ? th.sand : th.panel, was ? th.sand : 0, 10 * u));
            TextView n = Ui.text(this, 3.3f * u, Ui.display(this), on ? th.sand : left > 0 || was ? th.sandInk : th.fg);
            n.setText(Ui.ar(e.optInt("n", i + 1))); n.setGravity(Gravity.CENTER);
            n.setBackground(Ui.box(on ? th.sandInk : left > 0 || was ? th.sand : Ui.mix(th.panel2, th.fg, .06f), 0, 10 * u));   // begun: its number filled
            row.addView(n, new LinearLayout.LayoutParams(Math.round(8.6f * u), Math.round(8.6f * u)));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            TextView a = Ui.text(this, 2.9f * u, Ui.medium(this), on ? th.sandInk : th.fg);
            a.setText(name(e)); a.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(a, new LinearLayout.LayoutParams(-1, -2));
            String from = left > 0 ? "من " + Ui.ar(String.format(java.util.Locale.US, "%d:%02d", left / 60, left % 60)) : "";
            String state = on ? "يعمل الآن" : was ? "آخر ما سمعت" + (from.isEmpty() ? "" : "، " + from) : from;
            if (!state.isEmpty()) {
                a.setSingleLine(true);
                TextView b = Ui.text(this, 2.4f * u, Ui.regular(this), on ? th.sandInk : th.sand);
                b.setText(state);
                words.addView(b, new LinearLayout.LayoutParams(-1, -2));
            } else { a.setSingleLine(false); a.setMaxLines(2); a.setLineSpacing(0, .85f); a.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1);
            wl.setMarginStart(Math.round(1.6f * u));
            row.addView(words, wl);
            row.setOnClickListener(v -> {
                if (PanelService.live == null) return;
                PanelService.live.listenEpisode(id, s.optString("name"), url, t);
                follow();
            });
            belt.cells.addView(row);
        }
        say[0].setText(s.optString("name"));
        say[1].setText((s.optBoolean("mine") ? "محفوظة على هذه الشاشة وحدها" : "من " + s.optString("source")) + "، تحتاج إنترنت");
        erase.setVisibility(s.optBoolean("mine") ? View.VISIBLE : View.GONE);
        String key = show + "/" + part;
        if (key.equals(belted)) belt.post(() -> belt.scrollTo(belt.cells.getWidth() - fromEnd, 0));   // built again while listening: it stays where it was
        else { belted = key; shelf.show(show); belt.show(at != null && at[0] == part ? at[1] : 0); }
    }

    private static int[] find(JSONArray parts, String id) {
        if (id.isEmpty()) return null;
        for (int p = 0; p < parts.length(); p++) {
            JSONArray eps = parts.optJSONObject(p).optJSONArray("episodes");
            for (int i = 0; i < eps.length(); i++) if (eps.optJSONObject(i).optString("id").equals(id)) return new int[]{p, i};
        }
        return null;
    }

    private TextView note(String s) {
        TextView n = Ui.text(this, 18, Ui.regular(this), th.muted);
        n.setSingleLine(false);
        n.setText(s);
        n.setPadding(0, 16, 0, 8);
        return n;
    }
    private TextView chip(String text, boolean on, Runnable r) {
        TextView c = Ui.text(this, 22, Ui.medium(this), on ? th.sandInk : th.fg);
        c.setText(text);
        c.setPadding(24, 14, 24, 14);
        c.setBackground(on ? Ui.box(th.sand, 0, 14) : Ui.box(th.panel, th.line, 14));
        c.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(12);
        c.setLayoutParams(lp);
        return c;
    }
}
