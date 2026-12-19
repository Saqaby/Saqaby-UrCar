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
    private JSONArray shows;
    private int show, part = -1;

    static JSONArray load(Context c) {
        try (java.io.InputStream in = c.getAssets().open("podcasts.json")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            JSONArray a = new JSONObject(b.toString("UTF-8")).getJSONArray("shows");
            for (JSONObject s : MyPodcasts.shows(c)) a.put(s);   // the ones added on this screen, after the app's own
            return a;
        } catch (Exception e) { JSONArray a = new JSONArray(); for (JSONObject s : MyPodcasts.shows(c)) a.put(s); return a; }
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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        shows = load(this);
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
        top.addView(chip("＋ أضف بودكاست", false, this::askLink));   // kept on this screen only (MyPodcasts)
        top.addView(chip("المكتبة الصوتية", false, this::finish));   // its player: the bar, ±15 s, pause and stop
        root.addView(top);
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1) {{ topMargin = 14; }});
        setContentView(root);
    }
    @Override protected void onResume() {
        super.onResume();
        build();
        new Thread(() -> { if (MyPodcasts.refreshOld(this)) h.post(() -> { shows = load(this); if (!isFinishing()) build(); }); }).start();   // once a day
    }

    // ------------------------------------------------------------------ «أضف بودكاست»
    private void askLink() {
        android.widget.EditText in = new android.widget.EditText(this);
        in.setSingleLine(true);
        in.setHint("رابط بودكاست أو قائمة تشغيل يوتيوب");
        try {   // a link already copied: in the box
            android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            CharSequence t = cb.hasPrimaryClip() ? cb.getPrimaryClip().getItemAt(0).getText() : null;
            if (t != null && t.toString().trim().startsWith("http")) in.setText(t.toString().trim());
        } catch (Exception ignored) { }
        new android.app.AlertDialog.Builder(this)
                .setTitle("أضف بودكاست")
                .setMessage("الصق رابط البودكاست (Apple Podcasts أو RSS)، أو رابط قائمة تشغيل من يوتيوب ليُبحث عنها بين البودكاستات. "
                        + "يُحفظ على هذه الشاشة وحدها.")
                .setView(in)
                .setPositiveButton("أضف", (d, w) -> addLink(in.getText().toString().trim()))
                .setNegativeButton("إلغاء", null).show();
    }
    private void addLink(String link) {
        if (!link.startsWith("http")) { toast("الصق رابطًا يبدأ بـ http"); return; }
        toast(MyPodcasts.youtube(link) ? "يُبحث عن السلسلة بين البودكاستات…" : "تُجلب الحلقات…");
        new Thread(() -> {
            try {
                if (MyPodcasts.youtube(link)) {
                    String title = MyPodcasts.playlistTitle(link);
                    java.util.List<String[]> found = MyPodcasts.search(title);
                    h.post(() -> pick(title, found));
                } else addFeed(MyPodcasts.feedOf(link));
            } catch (Exception e) { h.post(() -> toast(msg(e))); }
        }).start();
    }
    /** The podcasts named like the YouTube playlist: the driver picks the one that is the same series. */
    private void pick(String title, java.util.List<String[]> found) {
        if (isFinishing()) return;
        if (found.isEmpty()) {
            new android.app.AlertDialog.Builder(this).setTitle("«" + title + "»")
                    .setMessage("لم أجد هذه السلسلة بودكاست. التطبيق لا يشغّل صوت يوتيوب نفسه، فلا تُضاف إلا إن كانت منشورة بودكاست.")
                    .setPositiveButton("حسنًا", null).show();
            return;
        }
        String[] items = new String[found.size()];
        for (int i = 0; i < items.length; i++) {
            String[] f = found.get(i);
            items[i] = f[0] + (f[1].isEmpty() ? "" : " — " + f[1]) + ("0".equals(f[3]) ? "" : " (" + Ui.ar(f[3]) + " حلقة)");
        }
        new android.app.AlertDialog.Builder(this).setTitle("أيها «" + title + "»؟")
                .setItems(items, (d, w) -> { toast("تُجلب الحلقات…"); new Thread(() -> addFeed(found.get(w)[2])).start(); })
                .setNegativeButton("ولا واحدة", null).show();
    }
    /** On a thread: the feed fetched and kept; the page opens on it. */
    private void addFeed(String feed) {
        try {
            JSONObject s = MyPodcasts.add(this, feed);
            h.post(() -> {
                shows = load(this);
                for (int i = 0; i < shows.length(); i++) if (shows.optJSONObject(i).optString("id").equals(s.optString("id"))) show = i;
                part = 0;
                if (!isFinishing()) build();
                toast("أُضيف «" + s.optString("name") + "»");
            });
        } catch (Exception e) { h.post(() -> toast(msg(e))); }
    }
    private void removeShow(JSONObject s) {
        new android.app.AlertDialog.Builder(this).setTitle("حذف «" + s.optString("name") + "»")
                .setMessage("تُحذف من هذه الشاشة. يمكنك إضافتها مرة أخرى برابطها.")
                .setPositiveButton("احذف", (d, w) -> { MyPodcasts.remove(this, s.optString("id")); shows = load(this); show = 0; part = 0; build(); })
                .setNegativeButton("لا", null).show();
    }
    private static String msg(Exception e) {
        String m = e.getMessage();
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.SocketTimeoutException) return "لا اتصال بالإنترنت. أعد المحاولة";
        if (m != null && m.matches(".*[\\u0600-\\u06FF].*")) return m;   // ours, in Arabic
        return "لم يُضف: الرابط ليس بودكاست، أو لم يفتح";
    }
    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    private Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }

    private void build() {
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
            go.setOnClickListener(v -> { if (PanelService.live != null) PanelService.live.listenOn(); finish(); });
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
                finish();   // to the library's player: its bar and its buttons
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 8; }});
        }
        list.addView(note(s.optBoolean("mine") ? "أضفتها أنت، ومحفوظة على هذه الشاشة وحدها ولا تظهر في غيرها. تعمل من رابطها مباشرة وتحتاج إنترنت، وتُحدَّث يوميًا عند فتح هذه الصفحة."
                : "الحلقات من " + s.optString("source") + "، وتعمل من رابطها مباشرة دون نسخها، وتحتاج إنترنت. تُحدَّث القائمة أسبوعيًا."));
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
