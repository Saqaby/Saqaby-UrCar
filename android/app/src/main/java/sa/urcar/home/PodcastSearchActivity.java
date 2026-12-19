package sa.urcar.home;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * «أضف بودكاست»: a search box, for the name of a podcast or of the one who gives it (Apple Podcasts, Podcast Index
 * and archive.org's audio, MyPodcasts.search), and the shows found with where each was found; one tap
 * adds a show to this screen alone (MyPodcasts) and the podcasts page opens on it. A link pasted in the box works as
 * well: a podcast's (Apple Podcasts or RSS), or a YouTube playlist's, whose title is then searched for.
 */
public class PodcastSearchActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private Ui.Theme th;
    private EditText box;
    private LinearLayout list;
    private int asked;   // the latest search: an older one's answer that comes late is dropped
    private boolean adding;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(36, 22, 36, 18);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, 32, Ui.medium(this), th.fg);
        title.setText("أضف بودكاست");
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(chip("رجوع", false, this::finish));
        root.addView(top);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        box = new EditText(this);
        box.setSingleLine(true);
        box.setTextSize(24);
        box.setTextColor(th.fg);
        box.setHintTextColor(th.muted);
        box.setHint("اسم البودكاست أو اسم صاحبه");
        box.setTypeface(Ui.regular(this));
        box.setPadding(24, 14, 24, 14);
        box.setBackground(Ui.box(th.panel, th.sand, 14));
        box.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        box.setOnEditorActionListener((v, a, e) -> { search(); return true; });
        row.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        TextView go = chip("ابحث", true, this::search);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, -2);
        gl.setMarginStart(12);
        go.setLayoutParams(gl);
        row.addView(go);
        root.addView(row, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 16; }});

        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1) {{ topMargin = 12; }});
        setContentView(root);
        list.addView(note("ابحث بالاسم، مثل: «صور من حياة الصحابة» أو «علي بشير». يُبحث في Apple Podcasts وPodcast Index وأرشيف الإنترنت، "
                + "واضغط على أحدها لإضافته. تُحفظ على هذه الشاشة وحدها. ويمكنك لصق رابط بودكاست أو قائمة تشغيل من يوتيوب."));
        box.requestFocus();
    }

    private void search() {
        String q = box.getText().toString().trim();
        if (q.isEmpty() || adding) return;
        hideKeys();
        final int me = ++asked;
        list.removeAllViews();
        list.addView(note(q.startsWith("http") && !MyPodcasts.youtube(q) ? "تُجلب الحلقات…" : "يُبحث…"));
        new Thread(() -> {
            try {
                if (q.startsWith("http") && !MyPodcasts.youtube(q)) { add(MyPodcasts.feedOf(q), null); return; }   // a podcast's own link
                String term = MyPodcasts.youtube(q) ? MyPodcasts.playlistTitle(q) : q;   // a playlist: its title
                List<String[]> found = MyPodcasts.search(term);
                h.post(() -> { if (me == asked && !isFinishing()) show(term, found); });
            } catch (Exception e) { h.post(() -> { if (me == asked && !isFinishing()) { list.removeAllViews(); list.addView(note(PodcastActivity.msg(e))); } }); }
        }).start();
    }

    private void show(String term, List<String[]> found) {
        list.removeAllViews();
        if (found.isEmpty()) {
            list.addView(note("لم أجد بودكاست باسم «" + term + "». جرّب جزءًا من الاسم، أو اسم صاحبه. "
                    + "وما كان على يوتيوب وحده لا يُضاف، لأن التطبيق لا يشغّل صوت يوتيوب."));
            return;
        }
        java.util.Set<String> have = MyPodcasts.feeds(this);
        for (String[] f : found) {   // {name, by, feed, count, source}
            final String feed = f[2];
            boolean added = have.contains(feed);
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setPadding(24, 16, 24, 16);
            r.setBackground(Ui.box(th.panel, th.line, 14));
            TextView n = Ui.text(this, 24, Ui.medium(this), th.sand);
            n.setText(f[0]);
            r.addView(n);
            TextView by = Ui.text(this, 19, Ui.regular(this), th.muted);
            String count = "0".equals(f[3]) ? "" : Ui.ar(f[3]) + " حلقة";
            by.setText(join(f[1], count, f[4], added ? "مضاف ✓" : ""));   // and where it was found
            r.addView(by);
            r.setOnClickListener(v -> {
                if (adding) return;
                if (added) { finish(); return; }   // already on the screen: back to it
                by.setText("تُضاف…");
                add(feed, by);
            });
            list.addView(r, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 8; }});
        }
        list.addView(note("من Apple Podcasts وPodcast Index وأرشيف الإنترنت (بعد البودكاستات). الحلقات تعمل من روابطها وتحتاج إنترنت، وما في الأرشيف رفعه أشخاص فقد يكون ناقصًا."));
    }

    /** The show fetched and kept on this screen; the podcasts page opens on it. «line»: the row to tell a failure on. */
    private void add(String feed, TextView line) {
        adding = true;
        new Thread(() -> {
            try {
                org.json.JSONObject s = MyPodcasts.add(this, feed);
                h.post(() -> {
                    adding = false;
                    PodcastActivity.openShow = s.optString("id");
                    android.widget.Toast.makeText(this, "أُضيف «" + s.optString("name") + "»", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                });
            } catch (Exception e) {
                h.post(() -> {
                    adding = false;
                    if (line != null) line.setText(PodcastActivity.msg(e));
                    else { list.removeAllViews(); list.addView(note(PodcastActivity.msg(e))); }
                });
            }
        }).start();
    }

    private static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (p != null && !p.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }
    private void hideKeys() {
        try { ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(box.getWindowToken(), 0); } catch (Exception ignored) { }
    }
    private TextView note(String s) {
        TextView n = Ui.text(this, 19, Ui.regular(this), th.muted);
        n.setSingleLine(false);
        n.setText(s);
        n.setPadding(0, 16, 0, 8);
        return n;
    }
    private TextView chip(String text, boolean on, Runnable r) {
        TextView c = Ui.text(this, 22, Ui.medium(this), on ? th.sandInk : th.fg);
        c.setText(text);
        c.setPadding(26, 14, 26, 14);
        c.setBackground(on ? Ui.box(th.sand, 0, 14) : Ui.box(th.panel, th.line, 14));
        c.setOnClickListener(v -> r.run());
        return c;
    }
}
