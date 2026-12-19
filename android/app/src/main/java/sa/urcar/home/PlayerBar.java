package sa.urcar.home;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The library's player, together at its bar (the owner's wish): ⟲١٥ ‖/▶ ⟳١٥ ■, the speed (the podcasts only: the
 * Quran at one pace), the bar to move in it (drag or tap) and where it is of how long. The same in the audio library
 * and on the podcasts page, so an episode plays and the page stays where it is; gone while nothing plays. update()
 * each second.
 */
final class PlayerBar extends LinearLayout {
    private final Ui.Theme th;
    private final View pause;
    private final Ui.Icon pauseIcon;
    private final TextView speedBtn, posText;
    private final SeekBar seek;
    private boolean dragging;
    Runnable changed = () -> { };   // after a tap: the page shows the change at once

    PlayerBar(Context c, Ui.Theme th) {
        super(c);
        this.th = th;
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(20, 10, 20, 10);
        setBackground(Ui.box(th.panel, th.line, 14));
        View back = iconBtn(new Ui.Icon(c, Ui.Icon.BACK15, th.sand), "رجوع ١٥ ثانية", () -> { Listen l = listen(); if (l != null) l.skip(-15000); });
        View fwd = iconBtn(new Ui.Icon(c, Ui.Icon.FWD15, th.sand), "تقديم ١٥ ثانية", () -> { Listen l = listen(); if (l != null) l.skip(15000); });
        posText = Ui.text(c, 21, Ui.medium(c), th.fg);
        posText.setTextDirection(View.TEXT_DIRECTION_LTR);
        seek = new SeekBar(c);
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);   // filling from the right, as Arabic reads
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(th.sand));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(th.sand));
        seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(th.line));
        seek.setMinimumHeight(56);
        seek.setPadding(30, 20, 30, 20);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) posText.setText(time(p) + " / " + time(b.getMax())); }
            @Override public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar b) { dragging = false; Listen l = listen(); if (l != null) l.seekTo(b.getProgress()); update(); }
        });
        pauseIcon = new Ui.Icon(c, Ui.Icon.PAUSE, th.sandInk);
        pause = iconBtn(pauseIcon, "إيقاف مؤقت", () -> { Listen l = listen(); if (l != null) l.toggle(); });
        pause.setBackground(Ui.box(th.sand, 0, 32));   // the main one, in the accent and round
        LayoutParams pl = new LayoutParams(72, 72);
        pl.setMarginEnd(12);
        pause.setLayoutParams(pl);
        View stop = iconBtn(new Ui.Icon(c, Ui.Icon.STOP, th.sand), "إيقاف", () -> { Listen l = listen(); if (l != null) l.stop(); });
        addView(back);
        addView(pause);
        addView(fwd);
        addView(stop);
        speedBtn = Ui.text(c, 22, Ui.medium(c), th.fg);   // 1 → 1.5 → 2 → 1
        speedBtn.setText("١×");
        speedBtn.setPadding(22, 14, 22, 14);
        speedBtn.setBackground(Ui.box(th.panel, th.line, 14));
        speedBtn.setContentDescription("سرعة التشغيل");
        speedBtn.setOnClickListener(v -> { Listen l = listen(); if (l != null) l.nextSpeed(); update(); changed.run(); });
        LayoutParams spl = new LayoutParams(-2, -2);
        spl.setMarginStart(10);
        addView(speedBtn, spl);
        LayoutParams sbl = new LayoutParams(0, -2, 1);
        sbl.setMarginStart(6);
        addView(seek, sbl);
        addView(posText);
        setVisibility(GONE);
    }

    private static Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }

    /** A square button with a sign in it (and its name for the screen reader). */
    private View iconBtn(Ui.Icon icon, String name, Runnable r) {
        FrameLayout b = new FrameLayout(getContext());
        b.setBackground(Ui.box(th.panel, th.line, 14));
        b.addView(icon, new FrameLayout.LayoutParams(40, 40, Gravity.CENTER));
        b.setContentDescription(name);
        b.setOnClickListener(v -> { r.run(); update(); changed.run(); });
        LayoutParams lp = new LayoutParams(68, 64);
        lp.setMarginEnd(12);
        b.setLayoutParams(lp);
        return b;
    }

    /** «٣:٢٥» or «١:٠٣:٢٥». */
    static String time(int ms) {
        int s = ms / 1000, h = s / 3600, m = (s % 3600) / 60;
        return Ui.ar(h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s % 60) : String.format(java.util.Locale.US, "%d:%02d", m, s % 60));
    }

    void update() {
        Listen l = listen();
        boolean on = l != null && l.on();
        setVisibility(on ? VISIBLE : GONE);
        if (!on) return;
        speedBtn.setVisibility(l.episode() ? VISIBLE : GONE);
        if (l.episode()) {
            float sp = l.speed();
            String st = (sp == 1f ? "١" : sp == 1.5f ? "١٫٥" : "٢") + "×";
            if (!st.contentEquals(speedBtn.getText())) speedBtn.setText(st);
            speedBtn.setTextColor(sp == 1f ? th.fg : th.sand);
        }
        int pk = l.paused() ? Ui.Icon.PLAY : Ui.Icon.PAUSE;
        if (pauseIcon.kind != pk) pauseIcon.set(pk, th.sandInk);
        pause.setContentDescription(pk == Ui.Icon.PLAY ? "تابع" : "إيقاف مؤقت");
        int dur = l.duration();
        if (!dragging) {
            if (seek.getMax() != Math.max(1, dur)) seek.setMax(Math.max(1, dur));
            seek.setProgress(l.position());
            seek.setEnabled(dur > 0);
            posText.setText(dur > 0 ? time(l.position()) + " / " + time(dur) : l.fetching ? "يُنزَّل…" : "يُحمَّل…");
        }
    }
}
