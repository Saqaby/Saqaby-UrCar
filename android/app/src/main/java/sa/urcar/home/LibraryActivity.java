package sa.urcar.home;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * «المكتبة الصوتية» (the headphones on the panel): the reciters on one side, each with «تنزيل الكل» (its progress, or a
 * tick when all 114 are on the screen) and «حذف»; the 114 surahs on the other, a surah playing at once by the reciter
 * chosen (Listen), with «إيقاف مؤقت» and «إيقاف» at the top. At the bottom, when nothing plays, «تابع» goes on with
 * the last surah from the second it stopped. The reciter is remembered.
 */
public class LibraryActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private Ui.Theme th;
    private LinearLayout reciters;
    private GridLayout surahs;
    private TextView now, resume, space, posText;
    private View pause;
    private TextView speedBtn;
    private Ui.Icon pauseIcon;
    /** A square button with a sign in it (and its name for the screen reader). */
    private View iconBtn(Ui.Icon icon, String name, Runnable r) {
        android.widget.FrameLayout b = new android.widget.FrameLayout(this);
        b.setBackground(Ui.box(th.panel, th.line, 14));
        b.addView(icon, new android.widget.FrameLayout.LayoutParams(40, 40, Gravity.CENTER));
        b.setContentDescription(name);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(68, 64);
        lp.setMarginEnd(12);
        b.setLayoutParams(lp);
        return b;
    }
    private LinearLayout seekRow;
    private android.widget.SeekBar seek;
    private boolean dragging;
    /** «٣:٢٥» or «١:٠٣:٢٥». */
    private static String time(int ms) {
        int s = ms / 1000, h = s / 3600, m = (s % 3600) / 60;
        return Ui.ar(h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s % 60) : String.format(java.util.Locale.US, "%d:%02d", m, s % 60));
    }
    private final TextView[] surahViews = new TextView[114];
    private String keptFor = "";   // the reciter whose downloaded surahs the frames show
    private final boolean[] kept = new boolean[114];
    private final java.util.List<Object[]> rows = new java.util.ArrayList<>();   // {reciter id, progress text, delete cell, download icon}
    private JSONArray rec, sur;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        Khatma k = PanelService.live != null ? PanelService.live.khatmaPlayer() : new Khatma(this);
        rec = k.reciters();
        sur = k.surahs();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(36, 22, 36, 18);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, 32, Ui.medium(this), th.fg);
        title.setText("المكتبة الصوتية");
        top.addView(title);
        now = Ui.text(this, 22, Ui.regular(this), th.sand);
        now.setSingleLine(true);
        now.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1);
        nl.setMarginStart(28);
        top.addView(now, nl);
        // at any speed: the owner recites while driving with a passenger following on the screen, or the passenger recites
        top.addView(chip("بودكاست", false, () -> startActivity(new android.content.Intent(this, PodcastActivity.class))));
        top.addView(chip("ملقّن القرآن", false, () -> startActivity(new android.content.Intent(this, PrompterActivity.class))));
        top.addView(chip("رجوع", false, this::finish));
        root.addView(top);

        LinearLayout body = new LinearLayout(this);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ScrollView rs = new ScrollView(this);
        reciters = new LinearLayout(this);
        reciters.setOrientation(LinearLayout.VERTICAL);
        rs.addView(reciters);
        body.addView(rs, new LinearLayout.LayoutParams(0, -1, 0.9f));
        ScrollView ss = new ScrollView(this);
        surahs = new GridLayout(this);
        surahs.setColumnCount(4);
        ss.addView(surahs);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -1, 2.1f);
        sl.setMarginStart(24);
        body.addView(ss, sl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, 0, 1);
        bl.topMargin = 16;
        root.addView(body, bl);
        // the surah playing: back 15 s, the bar to move in it (drag or tap), forward 15 s, and where it is of how long
        seekRow = new LinearLayout(this);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);
        seekRow.setPadding(20, 10, 20, 10);
        seekRow.setBackground(Ui.box(th.panel, th.line, 14));
        View back = iconBtn(new Ui.Icon(this, Ui.Icon.BACK15, th.sand), "رجوع ١٥ ثانية", () -> { Listen l = listen(); if (l != null) l.skip(-15000); refresh(); });
        View fwd = iconBtn(new Ui.Icon(this, Ui.Icon.FWD15, th.sand), "تقديم ١٥ ثانية", () -> { Listen l = listen(); if (l != null) l.skip(15000); refresh(); });
        posText = Ui.text(this, 21, Ui.medium(this), th.fg);
        posText.setTextDirection(View.TEXT_DIRECTION_LTR);
        seek = new android.widget.SeekBar(this);
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);   // filling from the right, as Arabic reads
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(th.sand));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(th.sand));
        seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(th.line));
        seek.setMinimumHeight(56);
        seek.setPadding(30, 20, 30, 20);
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int p, boolean user) { if (user) posText.setText(time(p) + " / " + time(b.getMax())); }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { dragging = true; }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { dragging = false; Listen l = listen(); if (l != null) l.seekTo(b.getProgress()); refresh(); }
        });
        // the player together at the bar (the owner's wish: with the bar it belongs to): ⟲١٥ ‖/▶ ⟳١٥ ■, the bar, the time
        pauseIcon = new Ui.Icon(this, Ui.Icon.PAUSE, th.sandInk);
        pause = iconBtn(pauseIcon, "إيقاف مؤقت", () -> { Listen l = listen(); if (l != null) l.toggle(); refresh(); });
        pause.setBackground(Ui.box(th.sand, 0, 32));   // the main one, in the accent and round
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(72, 72);
        pl.setMarginEnd(12);
        pause.setLayoutParams(pl);
        View stop = iconBtn(new Ui.Icon(this, Ui.Icon.STOP, th.sand), "إيقاف", () -> { Listen l = listen(); if (l != null) l.stop(); refresh(); });
        seekRow.addView(back);
        seekRow.addView(pause);
        seekRow.addView(fwd);
        seekRow.addView(stop);
        speedBtn = chip("١×", false, () -> { Listen l = listen(); if (l != null) l.nextSpeed(); refresh(); });   // 1 → 1.5 → 2 → 1
        speedBtn.setContentDescription("سرعة التشغيل");
        seekRow.addView(speedBtn);
        LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(0, -2, 1);
        sbl.setMarginStart(6);
        seekRow.addView(seek, sbl);
        seekRow.addView(posText);
        LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, -2);
        srl.topMargin = 12;
        root.addView(seekRow, srl);
        LinearLayout bottom = new LinearLayout(this);   // go on from the last stop; the room left on the screen
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        resume = Ui.text(this, 24, Ui.medium(this), th.sandInk);
        resume.setPadding(26, 14, 26, 14);
        resume.setBackground(Ui.box(th.sand, 0, 14));
        resume.setOnClickListener(v -> { if (PanelService.live != null) PanelService.live.listenOn(); refresh(); });
        bottom.addView(resume);
        space = Ui.text(this, 19, Ui.regular(this), th.muted);
        LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(0, -2, 1);
        spl.setMarginStart(20);
        bottom.addView(space, spl);
        LinearLayout.LayoutParams bol = new LinearLayout.LayoutParams(-1, -2);
        bol.topMargin = 12;
        root.addView(bottom, bol);
        setContentView(root);
        build();
    }

    private Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }
    private String chosen() {
        String id = Prefs.of(this).getString("lib_reciter", "");
        return id.isEmpty() ? "asim-luhaidan" : id;
    }

    private void build() {
        reciters.removeAllViews();
        rows.clear();
        for (int i = 0; i < rec.length(); i++) {
            JSONObject r = rec.optJSONObject(i);
            final String id = r.optString("id"), name = r.optString("name"), server = r.optString("server");
            boolean on = id.equals(chosen());
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = chip(name, on, () -> { Prefs.put(this, "lib_reciter", id); build(); });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            row.addView(t, tl);
            // «تنزيل الكل»: an arrow, its progress («٢٣/١١٤») while it runs, a tick when all are here
            LinearLayout dl = iconCell(Ui.Icon.DOWNLOAD);
            TextView prog = Ui.text(this, 17, Ui.medium(this), th.sand);
            prog.setVisibility(View.GONE);
            dl.addView(prog);
            dl.setOnClickListener(v -> download(r, id, name, server));
            row.addView(dl, cellLp());
            LinearLayout del = iconCell(Ui.Icon.TRASH);
            del.setOnClickListener(v -> delete(id, name));
            row.addView(del, cellLp());
            rows.add(new Object[]{id, prog, del, dl.getChildAt(0), Khatma.total(r)});
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.bottomMargin = 10;
            reciters.addView(row, l);
        }
        surahs.removeAllViews();
        for (int i = 0; i < sur.length(); i++) {
            final int s = i + 1;
            final String name = sur.optJSONObject(i).optString("name");
            TextView t = chip(Ui.ar(s) + ". " + name, false, () -> play(s, name));
            t.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams l = new GridLayout.LayoutParams();
            l.width = 0;
            l.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            l.setMargins(5, 5, 5, 5);
            surahs.addView(t, l);
            surahViews[i] = t;
        }
        keptFor = "";
        refresh();
    }

    private void play(int s, String name) {
        PanelService ps = PanelService.live;
        if (ps == null) return;
        JSONObject r = null;
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(chosen())) r = rec.optJSONObject(i);
        if (r == null) return;
        if (!Khatma.has(r, s)) { android.widget.Toast.makeText(this, "سورة " + name + " ليست بصوت " + r.optString("name") + " في mp3quran.net", android.widget.Toast.LENGTH_SHORT).show(); return; }
        ps.listen(r.optString("id"), r.optString("name"), r.optString("server"), s, name);
        refresh();
    }

    /** A gold frame around each surah of the chosen reciter that is on the screen (it plays without the internet). */
    private void frames() {
        String id = chosen();
        JSONObject chosenR = null;
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(id)) chosenR = rec.optJSONObject(i);
        boolean all = !id.equals(keptFor);
        keptFor = id;
        for (int i = 0; i < surahViews.length; i++) {
            TextView t = surahViews[i];
            if (t == null) continue;
            t.setAlpha(chosenR == null || Khatma.has(chosenR, i + 1) ? 1f : .3f);   // not by this reciter
            boolean k = LibStore.file(this, id, i + 1).length() > 0;
            if (!all && k == kept[i]) continue;
            kept[i] = k;
            android.graphics.drawable.GradientDrawable g = Ui.box(th.panel, th.line, 14);
            if (k) g.setStroke(4, th.sand);
            t.setBackground(g);
        }
    }

    private LinearLayout iconCell(int kind) {
        LinearLayout cell = new LinearLayout(this);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(14, 10, 14, 10);
        cell.setBackground(Ui.box(th.panel, th.line, 14));
        cell.addView(new Ui.Icon(this, kind, th.sand), new LinearLayout.LayoutParams(40, 40));
        return cell;
    }
    private LinearLayout.LayoutParams cellLp() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -1);
        l.setMarginStart(8);
        return l;
    }

    /** All 114 surahs of a reciter onto the screen, after saying how much room it needs; pressed again, it stops. */
    private void download(JSONObject r, String id, String name, String server) {
        if (LibStore.running.containsKey(id)) { LibStore.downloadAll(this, id, name, server, r); refresh(); return; }
        if (LibStore.count(this, id) >= Khatma.total(r)) { android.widget.Toast.makeText(this, "تلاوات " + name + " كاملة على الشاشة", android.widget.Toast.LENGTH_SHORT).show(); return; }
        new android.app.AlertDialog.Builder(this)
                .setTitle("تنزيل تلاوات " + name)
                .setMessage("تُنزَّل السور الـ١١٤ لتعمل بلا إنترنت، في المكتبة والختمة. تأخذ عادة بين نصف غيغابايت وغيغابايتين بحسب القارئ، "
                        + "ومن باقة الجوال إن كانت الشاشة متصلة به. المتاح على الشاشة: " + LibStore.gb(LibStore.free(this)) + ".")
                .setPositiveButton("نزّل", (d, w) -> { LibStore.downloadAll(this, id, name, server, r); refresh(); })
                .setNegativeButton("لا", null).show();
    }
    private void delete(String id, String name) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("حذف تلاوات " + name)
                .setMessage("تُحذف من الشاشة " + Ui.ar(LibStore.count(this, id)) + " سورة (" + LibStore.gb(LibStore.bytes(this, id)) + "). تبقى تعمل عبر الإنترنت.")
                .setPositiveButton("احذف", (d, w) -> { LibStore.delete(this, id); refresh(); })
                .setNegativeButton("لا", null).show();
    }

    private void refresh() {
        Listen l = listen();
        boolean on = l != null && l.on();
        now.setText(on ? (l.episode() ? l.surah : "سورة " + l.surah) + "، " + l.reciter + (l.paused() ? " (موقوفة)" : "") : "اختر القارئ ثم السورة");
        speedBtn.setVisibility(on && l.episode() ? View.VISIBLE : View.GONE);   // the podcasts only: the Quran at one pace
        if (on && l.episode()) {
            float sp = l.speed();
            String st = (sp == 1f ? "١" : sp == 1.5f ? "١٫٥" : "٢") + "×";
            if (!st.contentEquals(speedBtn.getText())) speedBtn.setText(st);
            speedBtn.setTextColor(sp == 1f ? th.fg : th.sand);
        }
        int pk = on && l.paused() ? Ui.Icon.PLAY : Ui.Icon.PAUSE;
        if (pauseIcon.kind != pk) pauseIcon.set(pk, th.sandInk);
        pause.setContentDescription(pk == Ui.Icon.PLAY ? "تابع" : "إيقاف مؤقت");
        pause.setAlpha(on ? 1f : .4f);
        int dur = on ? l.duration() : 0;
        seekRow.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on && !dragging) {
            if (seek.getMax() != Math.max(1, dur)) seek.setMax(Math.max(1, dur));
            seek.setProgress(l.position());
            seek.setEnabled(dur > 0);
            posText.setText(dur > 0 ? time(l.position()) + " / " + time(dur) : l.fetching ? "يُنزَّل…" : "يُحمَّل…");
        }
        String[] last = l == null ? null : l.last();
        resume.setVisibility(last == null ? View.GONE : View.VISIBLE);
        if (last != null) resume.setText(l.lastEpisode().isEmpty() ? "▶  تابع سورة " + last[0] + " بصوت " + last[1] + " من " + last[2]
                : "▶  تابع " + last[1] + ": " + PodcastActivity.label(last[0]) + " من " + last[2]);
        space.setText("الإطار الذهبي: سورة على الشاشة تعمل بلا إنترنت.  المتاح على الشاشة " + LibStore.gb(LibStore.free(this)));
        frames();
        for (Object[] r : rows) {   // each reciter's download: its progress, a tick when complete; the bin when there is something
            String id = (String) r[0];
            Integer at = LibStore.running.get(id);
            int have = LibStore.count(this, id);
            TextView prog = (TextView) r[1];
            Ui.Icon icon = (Ui.Icon) r[3];
            prog.setVisibility(at != null ? View.VISIBLE : View.GONE);
            int total = (Integer) r[4];
            if (at != null) prog.setText(Ui.ar(have) + "/" + Ui.ar(total));
            icon.setVisibility(at != null ? View.GONE : View.VISIBLE);
            if (at == null) icon.set(have >= total ? Ui.Icon.DONE : Ui.Icon.DOWNLOAD, th.sand);
            ((View) r[2]).setVisibility(have > 0 || at != null ? View.VISIBLE : View.INVISIBLE);
        }
    }
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); h.postDelayed(this, 1000); } };
    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private TextView chip(String text, boolean on, Runnable r) {
        TextView t = Ui.text(this, 22, Ui.medium(this), on ? th.sandInk : th.fg);
        t.setText(text);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(22, 14, 22, 14);
        t.setBackground(on ? Ui.box(th.sand, 0, 14) : Ui.box(th.panel, th.line, 14));
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(10);
        t.setLayoutParams(l);
        return t;
    }
}
