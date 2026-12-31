package sa.urcar.home;

import android.content.Context;
import android.graphics.Typeface;
import android.media.session.MediaController;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The panel on the driver's side, as in the preview: clock and temperature, the Hijri and Gregorian dates and the
 * place, the adhan bar, the card (the next prayer / the music), the Quran radio, and four buttons. Built in code;
 * the screen is 1280×720 at density 1.0, so sizes are pixels of a 720-high panel (H = 1% of it, the preview's cqh).
 */
final class Panel extends LinearLayout {
    interface Actions { void youtube(); void bluetooth(); void settings(); void apps(); void hub(); void radio(); void khatma(); void openMusic(); void library(); void clock(); void prayer(); }

    private final Actions act;
    private final float H, tight, round;
    /** Called when the look changes (Cockpit). */
    Runnable look;
    TextView libText;
    private Ui.Theme th, tc, tp;   // the look, and on the clock's and the prayer's cards
    private boolean day;

    LinearLayout ramRow;
    TextView ramL, ramN, ramU;
    TextView secs, clock, ap, temp, hijri, greg, place, bar, tabP, tabM, nm, tm, cd, ram, mApp, mTitle, mArtist, mEmpty, rT, rF;
    Ui.Icon wxIcon, pinIcon, rIcon, playIcon, prevIcon, nextIcon;
    LinearLayout card, prayerPage, musicPage, musicOn, radioBtn, kBtn, keysRow, tabs;
    TextView kT, kF;
    private View rule;
    Way way;
    final LinearLayout[] dayCells = new LinearLayout[5];
    private LinearLayout head;
    final TextView[] dayNames = new TextView[5], dayTimes = new TextView[5];
    private int dayHot = -2;
    Ui.Icon kIcon;
    private boolean kOn, libOn;
    LinearLayout libBtn;
    Ui.Icon libIcon;
    final LinearLayout[] keys = new LinearLayout[5];
    private final Ui.Icon[] keyIcons = new Ui.Icon[5];
    private final TextView[] keyLabels = new TextView[5];
    private View playBtn, prevBtn, nextBtn;
    private String page;
    MediaController media;

    Panel(Context c, Actions act, int height) {
        super(c);
        this.act = act;
        H = height / 100f;
        tight = Ui.youth() ? 1 : 0;   // its letters stand in taller lines: the rows closer by that
        round = px(Ui.youth() ? 20 : 2);   // its buttons are round
        page = Prefs.page(c);
        if (!page.equals("m")) page = "p";   // version 56 had a weather page («w»), gone again
        setOrientation(VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_RTL);
        boolean right = Prefs.side(c).equals("right");
        setPadding(px(right ? .8f : 1.8f), px(1.8f), px(right ? 1.8f : .8f), px(1.8f));
        build(c);
        setDay(false);
    }
    private int px(float h) { return Math.round(h * H); }

    private void build(Context c) {
        Typeface reg = Ui.regular(c), med = Ui.medium(c), disp = Ui.display(c);
        // ---- clock and temperature
        // a card of its own, like the rest: the clock large, the weather and the place facing it, the two dates under them
        head = new LinearLayout(c);
        head.setOrientation(VERTICAL);
        head.setPadding(px(2.6f), px(1), px(2.6f), px(1.8f));
        LinearLayout r1 = row();
        clock = Ui.text(c, px(10), disp, 0); clock.setTextDirection(TEXT_DIRECTION_LTR);
        ap = Ui.text(c, px(3.4f), reg, 0);
        temp = Ui.text(c, px(4.6f), med, 0);
        wxIcon = new Ui.Icon(c, Ui.Icon.SUN, 0);
        LinearLayout side = new LinearLayout(c);
        side.setOrientation(VERTICAL);
        side.setGravity(Gravity.END);
        LinearLayout wr = row();
        wr.addView(wxIcon, new LayoutParams(px(4.8f), px(4.8f))); wr.addView(temp, after(1, 0));
        LinearLayout plr = row();
        pinIcon = new Ui.Icon(c, Ui.Icon.PIN, 0);
        place = Ui.text(c, px(2.7f), reg, 0);
        plr.addView(pinIcon, new LayoutParams(px(2.9f), px(2.9f))); plr.addView(place, after(.7f, 0));
        side.addView(wr, lp(0)); side.addView(plr, lp(px(0.6f)));
        secs = Ui.text(c, px(3.6f), med, 0);   // the seconds, small, right of the minutes
        r1.addView(secs, after(0, 2.6f)); r1.addView(clock, after(1, 0)); r1.addView(ap, after(1, 2.6f)); r1.addView(spacer()); r1.addView(side);
        head.addView(r1);
        LinearLayout r3 = row();
        hijri = Ui.text(c, px(3), med, 0);
        greg = Ui.text(c, px(2.5f), reg, 0);
        greg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r3.addView(hijri); r3.addView(spacer()); r3.addView(greg);
        head.addView(r3, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT) {{ topMargin = px(-1.6f * tight); }});
        head.setOnClickListener(v -> act.clock());   // the clock to the whole screen
        addView(head);

        // ---- the adhan bar
        bar = Ui.text(c, px(3.6f), med, 0);
        bar.setGravity(Gravity.CENTER);
        bar.setVisibility(GONE);
        if (!Ui.youth()) bar.setOnClickListener(v -> act.prayer());   // there it lies on the card, whose touch it is
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, px(7)) {{ topMargin = px(1.6f); }});

        // ---- the card: tabs, then the prayer page or the music page
        card = new LinearLayout(c);
        card.setOrientation(VERTICAL);
        card.setPadding(px(2.4f), px(1.4f), px(2.4f), px(1.2f));
        tabs = row();
        tabP = Ui.text(c, px(2.9f), reg, 0); tabP.setPadding(px(1.8f), px(.7f), px(1.8f), px(.7f));
        tabM = Ui.text(c, px(2.9f), reg, 0); tabM.setPadding(px(1.8f), px(.7f), px(1.8f), px(.7f));
        tabP.setOnClickListener(v -> { if (page.equals("p")) act.prayer(); else showPage("p"); });
        tabM.setOnClickListener(v -> showPage("m"));
        tabs.addView(tabP); tabs.addView(tabM);
        card.addView(tabs);
        FrameLayout pages = new FrameLayout(c);

        prayerPage = new LinearLayout(c);
        prayerPage.setOrientation(VERTICAL);
        LinearLayout pr = row();
        nm = Ui.text(c, px(6), med, 0);
        tm = Ui.text(c, px(4.4f), reg, 0);
        pr.addView(nm); pr.addView(spacer()); pr.addView(tm);
        prayerPage.addView(pr, lp(px(.6f - 1.5f * tight)));
        cd = Ui.text(c, px(4.2f), med, 0);
        prayerPage.addView(cd, lp(px(0.6f - 1.9f * tight)));
        way = new Way(c);   // how much of the wait has gone, from the adhan before
        prayerPage.addView(way, new LayoutParams(LayoutParams.MATCH_PARENT, px(.9f)) {{ topMargin = px(1 - .7f * tight); }});
        ram = Ui.text(c, px(2.6f), reg, 0);
        prayerPage.addView(ram, lp(px(1.6f)));
        ramRow = row();   // «باقٍ على رمضان  ٩٥  يومًا»: the number big
        ramL = Ui.text(c, px(3), reg, 0); ramL.setText("باقٍ على رمضان");
        ramN = Ui.text(c, px(4.6f), disp, 0); ramN.setPadding(px(1.2f), 0, px(1.2f), 0);
        ramU = Ui.text(c, px(3), reg, 0);
        ramRow.addView(ramL); ramRow.addView(ramN); ramRow.addView(ramU);
        prayerPage.addView(ramRow, lp(px(.5f - .8f * tight)));
        // the day's five adhans across the card's foot (it stood empty): the name over its time, the next one in gold
        prayerPage.addView(new View(c), new LayoutParams(1, 0, 1));
        rule = new View(c);
        prayerPage.addView(rule, new LayoutParams(LayoutParams.MATCH_PARENT, 1));
        LinearLayout strip = row();
        for (int i = 0; i < 5; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER);
            dayNames[i] = Ui.text(c, px(2.4f), reg, 0);
            dayTimes[i] = Ui.text(c, px(3), med, 0);
            cell.addView(dayNames[i], lp(0));
            cell.addView(dayTimes[i], lp(px(-1 * tight)));
            cell.setPadding(0, px(.4f), 0, px(.4f));
            dayCells[i] = cell;
            strip.addView(cell, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        prayerPage.addView(strip, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT) {{ topMargin = px(.6f); }});
        pages.addView(prayerPage, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        musicPage = new LinearLayout(c);
        musicPage.setOrientation(VERTICAL);
        musicOn = new LinearLayout(c);
        musicOn.setOrientation(VERTICAL);
        mApp = Ui.text(c, px(2.5f), reg, 0);
        mTitle = Ui.text(c, px(3.6f), med, 0); mTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mArtist = Ui.text(c, px(2.8f), reg, 0); mArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musicOn.addView(mApp, lp(px(1)));
        musicOn.addView(mTitle, lp(px(0.8f)));
        musicOn.addView(mArtist, lp(px(0.6f)));
        musicOn.setOnClickListener(v -> act.openMusic());
        LinearLayout ctl = row();
        ctl.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        ctl.setGravity(Gravity.CENTER);
        prevIcon = new Ui.Icon(c, Ui.Icon.PREV, 0); playIcon = new Ui.Icon(c, Ui.Icon.PAUSE, 0); nextIcon = new Ui.Icon(c, Ui.Icon.NEXT, 0);
        prevBtn = round(c, prevIcon, px(7)); playBtn = round(c, playIcon, px(8.4f)); nextBtn = round(c, nextIcon, px(7));
        prevBtn.setOnClickListener(v -> { if (media != null) media.getTransportControls().skipToPrevious(); });
        nextBtn.setOnClickListener(v -> { if (media != null) media.getTransportControls().skipToNext(); });
        playBtn.setOnClickListener(v -> { if (media == null) return;
            if (NotiListener.playing(media)) media.getTransportControls().pause(); else NotiListener.resume(getContext(), media); });
        ctl.addView(prevBtn); ctl.addView(playBtn); ctl.addView(nextBtn);
        musicOn.addView(ctl, lp(px(1.6f)));
        musicPage.addView(musicOn);
        mEmpty = Ui.text(c, px(3), reg, 0);
        mEmpty.setSingleLine(false);
        mEmpty.setOnClickListener(v -> act.openMusic());
        musicPage.addView(mEmpty, lp(px(1.4f)));
        pages.addView(musicPage);
        card.addView(pages, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        card.setOnTouchListener(new SwipeTouch());
        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1) {{ topMargin = px(1.6f); }});

        // ---- the Quran radio and the car's khatma, side by side: a title and a line under it each
        LinearLayout quran = row();
        radioBtn = row();
        radioBtn.setPadding(px(2), 0, px(2), 0);
        rIcon = new Ui.Icon(c, Ui.Icon.RADIO, 0);
        LinearLayout rTx = new LinearLayout(c); rTx.setOrientation(VERTICAL);
        rT = Ui.text(c, px(3), med, 0);
        rF = Ui.text(c, px(2.5f), reg, 0);
        rTx.addView(rT); rTx.addView(rF);
        radioBtn.addView(rIcon, new LayoutParams(px(4.2f), px(4.2f)));
        radioBtn.addView(rTx, after(1.6f, 0));
        radioBtn.setOnClickListener(v -> act.radio());
        kBtn = row();
        kBtn.setPadding(px(2), 0, px(2), 0);
        kIcon = new Ui.Icon(c, Ui.Icon.PLAY, 0);
        LinearLayout kTx = new LinearLayout(c); kTx.setOrientation(VERTICAL);
        kT = Ui.text(c, px(3), med, 0);
        kF = Ui.text(c, px(2.5f), reg, 0);
        kF.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kTx.addView(kT); kTx.addView(kF);
        kBtn.addView(kIcon, new LayoutParams(px(4.2f), px(4.2f)));
        kBtn.addView(kTx, after(1.6f, 0));
        kBtn.setOnClickListener(v -> act.khatma());
        quran.addView(radioBtn, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        LayoutParams kl = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        kl.setMarginStart(px(1.4f));
        quran.addView(kBtn, kl);
        libBtn = row();   // the audio library: a square with headphones
        libBtn.setGravity(Gravity.CENTER);
        libIcon = new Ui.Icon(c, Ui.Icon.PHONES, 0);
        libBtn.addView(libIcon, new LayoutParams(px(5), px(5)));
        libBtn.setOnClickListener(v -> act.library());
        LayoutParams ll = new LayoutParams(px(10), LayoutParams.MATCH_PARENT);
        ll.setMarginStart(px(1.4f));
        quran.addView(libBtn, ll);

        addView(quran, new LayoutParams(LayoutParams.MATCH_PARENT, px(10)) {{ topMargin = px(1.6f); }});

        // ---- the five buttons
        keysRow = row();
        int[] icons = {Ui.Icon.YOUTUBE, Ui.Icon.BT, Ui.Icon.GEAR, Ui.Icon.APPS, Ui.Icon.CAR};
        String[] labels = {"يوتيوب", "بلوتوث", "الإعدادات", "التطبيقات", "خدماتي"};
        Runnable[] runs = {act::youtube, act::bluetooth, act::settings, act::apps, act::hub};
        for (int i = 0; i < keys.length; i++) {
            LinearLayout k = new LinearLayout(c);
            k.setOrientation(VERTICAL);
            k.setGravity(Gravity.CENTER);
            keyIcons[i] = new Ui.Icon(c, icons[i], 0);
            keyLabels[i] = Ui.text(c, px(2.7f), med, 0);
            keyLabels[i].setText(labels[i]);
            // the sign alone, larger (the owner: the signs are clear without their names); the name for the screen reader
            k.addView(keyIcons[i], new LayoutParams(px(7.2f), px(7.2f)));
            k.setContentDescription(labels[i]);
            final Runnable r = runs[i];
            k.setOnClickListener(v -> r.run());
            LayoutParams l = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
            if (i > 0) l.setMarginStart(px(1.4f));
            keysRow.addView(k, l);
            keys[i] = k;
        }
        addView(keysRow, new LayoutParams(LayoutParams.MATCH_PARENT, px(15)) {{ topMargin = px(1.6f); }});
        showPage(page, false);
    }

    private LinearLayout row() { LinearLayout r = new LinearLayout(getContext()); r.setOrientation(HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL); return r; }
    private View spacer() { View v = new View(getContext()); v.setLayoutParams(new LayoutParams(0, 1, 1)); return v; }
    private LayoutParams lp(int top) { LayoutParams l = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); l.topMargin = top; return l; }
    /** Beside the one before it, that much away (and that much lower). */
    private LayoutParams after(float gap, float top) { LayoutParams l = lp(px(top)); l.setMarginStart(px(gap)); return l; }
    private View round(Context c, Ui.Icon icon, int size) {
        FrameLayout f = new FrameLayout(c);
        f.addView(icon, new FrameLayout.LayoutParams(size / 2, size / 2, Gravity.CENTER));
        LayoutParams l = new LayoutParams(size, size);
        l.setMargins(px(1.5f), 0, px(1.5f), 0);
        f.setLayoutParams(l);
        return f;
    }

    void showPage(String p) { showPage(p, true); }
    /** keep: remembered for the next start (not in the demonstration). */
    void showPage(String p, boolean keep) {
        page = p;
        if (keep) Prefs.put(getContext(), "page", p);
        prayerPage.setVisibility(p.equals("p") ? VISIBLE : INVISIBLE);
        musicPage.setVisibility(p.equals("m") ? VISIBLE : INVISIBLE);
        paintTabs();
    }

    /** A horizontal swipe on the card turns the page, as in the preview; a tap on the prayer opens it to the whole screen. */
    OnTouchListener swipe() { return new SwipeTouch(); }
    private final class SwipeTouch implements OnTouchListener {
        float x0, y0;
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { x0 = e.getX(); y0 = e.getY(); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (Math.abs(dx) > px(6) && Math.abs(dx) > Math.abs(dy)) showPage(page.equals("p") ? "m" : "p");
                else if (page.equals("p") && Math.abs(dx) < px(3) && Math.abs(dy) < px(3)) act.prayer();
                return true;
            }
            return true;
        }
    }

    // ---------------------------------------------------------------- the look
    void setDay(boolean d) {
        day = d;
        th = new Ui.Theme(d);
        Ui.Theme a = th.on(Ui.CLOCK);
        tc = a; tp = th.on(Ui.PRAYER);
        setBackgroundColor(th.bg);
        clock.setTextColor(a.fg); secs.setTextColor(a.sand); ap.setTextColor(a.muted); temp.setTextColor(a.fg); wxIcon.set(wxIcon.kind, a.sand);
        hijri.setTextColor(a.sand); greg.setTextColor(a.muted); place.setTextColor(a.muted); pinIcon.set(Ui.Icon.PIN, a.muted);
        bar.setBackground(Ui.blocks() ? Ui.box(tp.sand, 0, round) : Ui.box(th.sand, 0, px(1.6f))); bar.setTextColor(th.sandInk);
        if (Ui.blocks()) bar.setTextColor(tp.sandInk);
        head.setBackground(Ui.card(a, px(2.6f), false));
        card.setBackground(Ui.card(tp, px(2.6f), nowState));
        nm.setTextColor(tp.fg); tm.setTextColor(tp.muted); cd.setTextColor(tp.sand); ram.setTextColor(a.muted); ramL.setTextColor(a.muted); ramN.setTextColor(a.sand); ramU.setTextColor(a.muted);
        mApp.setTextColor(tp.muted); mTitle.setTextColor(tp.fg); mArtist.setTextColor(tp.muted); mEmpty.setTextColor(tp.muted);
        prevBtn.setBackground(Ui.box(tp.bg, tp.line, px(5))); nextBtn.setBackground(Ui.box(tp.bg, tp.line, px(5)));
        playBtn.setBackground(Ui.box(tp.sand, 0, px(5)));
        prevIcon.set(Ui.Icon.PREV, tp.fg); nextIcon.set(Ui.Icon.NEXT, tp.fg); playIcon.set(playIcon.kind, tp.sandInk);
        for (int i = 0; i < keys.length; i++) {
            keys[i].setBackground(Ui.youth() ? Ui.box(th.panel2, 0, round) : Ui.box(th.panel, th.line, round));
            if (Ui.youth()) {   // «العصري» (the owner): the sign alone in its app's colour, its circle left plain
                keyIcons[i].solid = i == 0;
                keyIcons[i].four = i != 3 ? null : th.day ? new int[]{0xffe5484d, 0xff1f74e0, 0xffe08a00, 0xff1f9d63} : new int[]{0xffff6b6b, 0xff57a8ff, 0xffffb13d, 0xff45d08c};
                keyIcons[i].set(keyIcons[i].kind, (th.day ? new int[]{0xffe62117, 0xff1f74e0, 0xff6d7682, 0xff1f74e0, 0xff0f8f7d} : new int[]{0xffff3b30, 0xff57a8ff, 0xffaeb6c0, 0xff57a8ff, 0xff3fd0b8})[i]);
            } else keyIcons[i].set(keyIcons[i].kind, th.fg);   // the gold is for what is now or on: not for every sign
            keyLabels[i].setTextColor(th.fg);
        }
        rule.setBackgroundColor(tp.line);
        way.colors(tp);
        paintDay();
        paintRadio(radioOn);
        paintTabs();
        if (look != null) look.run();
    }
    private void paintDay() {
        for (int i = 0; i < 5; i++) {
            dayCells[i].setBackground(i == dayHot ? Ui.box(Ui.alpha(tp.sand, .15f), 0, px(1.6f)) : null);
            dayNames[i].setTextColor(i == dayHot ? tp.sand : tp.muted);
            dayTimes[i].setTextColor(i == dayHot ? tp.sand : tp.fg);
        }
    }
    /** The five adhans of the day: names, clocks without «ص/م», and which one is next or current (-1: none today). */
    void showDay(String[] names, String[] clocks, int hot) {
        for (int i = 0; i < 5; i++) { set(dayNames[i], names[i]); set(dayTimes[i], clocks[i]); }
        if (hot != dayHot) { dayHot = hot; paintDay(); }
    }
    boolean isDay() { return day; }

    private void paintTabs() {
        if (tp == null) return;
        tabP.setBackground(page.equals("p") ? Ui.box(tp.panel2, 0, px(3)) : null);
        tabM.setBackground(page.equals("m") ? Ui.box(tp.panel2, 0, px(3)) : null);
        tabP.setTextColor(page.equals("p") ? tp.fg : tp.muted);
        tabM.setTextColor(page.equals("m") ? tp.fg : tp.muted);
    }

    private boolean radioOn;
    void paintRadio(boolean on) {
        radioOn = on;
        Ui.Theme t = th.on(Ui.SOUND);
        boolean[] lit = {on, kOn, libOn};
        LinearLayout[] b = {radioBtn, kBtn, libBtn};
        Ui.Icon[] ic = {rIcon, kIcon, libIcon};
        TextView[] big = {rT, kT, libText}, small = {rF, kF, null};
        for (int i = 0; i < 3; i++) {
            b[i].setBackground(lit[i] ? Ui.box(t.sand, 0, round) : t.slot > 0 ? Ui.box(t.panel2, 0, round) : Ui.box(t.panel, t.line, round));
            ic[i].set(i == 1 ? kOn ? Ui.Icon.PAUSE : Ui.Icon.PLAY : ic[i].kind, lit[i] ? t.sandInk : t.sand);
            if (big[i] != null) big[i].setTextColor(lit[i] ? t.sandInk : t.fg);
            if (small[i] != null) small[i].setTextColor(lit[i] ? t.sandInk : t.muted);
        }
    }
    /** The library's button turns gold while one of its surahs plays. */
    void showLibrary(boolean on) { if (on != libOn) { libOn = on; paintRadio(radioOn); } }
    /** «ختمة السيارة»: «الختمة» or «إيقاف الختمة», and «٣٧٪، يوسف» under it. */
    void showKhatma(String label, String line, boolean on) {
        set(kT, label); set(kF, line);
        if (on != kOn) { kOn = on; paintRadio(radioOn); }
    }

    // ---------------------------------------------------------------- the content, every second
    void showTime(String clockText, String secText, String apText, String hijriText, String gregText) {
        set(secs, secText);
        set(clock, clockText); set(ap, apText); set(hijri, hijriText); set(greg, gregText);
    }
    void showPlace(String name) { set(place, name); pinIcon.setVisibility(name.isEmpty() ? GONE : VISIBLE); }
    void showWeather(String t, int icon, boolean stale) {
        set(temp, t);
        wxIcon.set(icon, tc.sand);
        wxIcon.setVisibility(t.isEmpty() ? GONE : VISIBLE);
        temp.setTextColor(stale ? tc.muted : tc.fg);
    }
    void showBar(String text) {
        bar.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) {
            String own = nm.getText() + ": ";   // «العصري»: the name stands right over the line, no need to say it twice
            set(bar, Ui.youth() && text.startsWith(own) ? text.substring(own.length()) : text);
        }
        if (text != null && Ui.youth()) way.setVisibility(GONE);
        // the bar says the count already: the gold line under the prayer's name gives its room to the day's adhans
        cd.setVisibility(text == null ? VISIBLE : GONE);
    }
    /** From the adhan before (0) to the next (1); negative: none (the adhan is now). */
    void showWay(float f) {
        way.setVisibility(f < 0 || Ui.youth() && bar.getVisibility() == VISIBLE ? GONE : VISIBLE);
        if (Math.abs(way.f - f) > .002f) { way.f = f; way.invalidate(); }
    }
    private static final class Way extends View {
        float f;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int track, fill;
        Way(Context c) { super(c); }
        void colors(Ui.Theme th) { track = th.line; fill = th.sand; invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2;
            p.setColor(track); c.drawRoundRect(0, 0, w, h, r, r, p);
            p.setColor(fill); c.drawRoundRect(w - Math.max(h, w * Math.min(1, f)), 0, w, h, r, r, p);   // from the right, as it is read
        }
    }
    private boolean nowState;
    void showPrayer(String label, String name, String time, String count, String ramadan, int ramadanDays, boolean now) {
        set(tabP, label); set(nm, name); set(tm, time); set(cd, count);
        // under the adhan bar the card is shorter: the day's adhans keep their place, the count to Ramadan waits
        ramRow.setVisibility(ramadanDays > 0 && (Ui.youth() || bar.getVisibility() != VISIBLE) ? VISIBLE : GONE);
        if (ramadanDays > 0) { set(ramN, Ui.ar(ramadanDays)); set(ramU, ramadanDays >= 3 && ramadanDays <= 10 ? "أيام" : "يومًا"); }
        set(ram, ramadanDays > 0 ? "" : ramadan);   // during Ramadan: iftar and imsak
        ram.setVisibility(ramadanDays > 0 || ramadan.isEmpty() ? GONE : VISIBLE);
        if (now != nowState) { nowState = now; card.setBackground(Ui.card(tp, px(2.6f), now)); }
    }
    void showMusic(MediaController mc, String appName, String title, String artist, boolean playing) {
        media = mc;
        set(tabM, mc == null ? "الموسيقى" : appName + (playing ? "  ●" : ""));
        musicOn.setVisibility(mc == null ? GONE : VISIBLE);
        mEmpty.setVisibility(mc == null ? VISIBLE : GONE);
        if (mc == null) { set(mEmpty, NotiListener.allowed(getContext()) ? "لا يعمل صوت الآن. اضغط لفتح آخر تطبيق صوت." : "لعرض الموسيقى: اضغط هنا وفعّل «سيارتك» في «الوصول إلى الإشعارات»."); return; }
        set(mApp, appName); set(mTitle, title.isEmpty() ? appName : title); set(mArtist, artist);
        playIcon.set(playing ? Ui.Icon.PAUSE : Ui.Icon.PLAY, tp.sandInk);
    }
    void showRadio(String label, String freq, boolean on) {
        set(rT, label); set(rF, freq);
        if (on != radioOn) paintRadio(on);
    }

    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
}
