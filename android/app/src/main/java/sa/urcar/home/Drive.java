package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The other side of the home screen: the speed and the car's heading from GPS, a Radarbot alert when it has one,
 * and the quote card that changes every hour. Tapping the speed opens the navigation app.
 */
final class Drive extends LinearLayout {
    private final float H;
    Ui.Theme th, ts, tq;   // the look, and on the speed's and the quote's cards
    final LinearLayout top, alertBox, quoteBox, speedCard;
    /** Called when the look changes; the word's box and the star's place on the dock (Cockpit). */
    Runnable look;
    Runnable wingLook;   // «العصري»: what stands in the wing changed
    LinearLayout wordBox;
    View placesHold;
    final Dial dial;
    private final View tripRule;
    final TextView trip, heading, qibla, alert, remind, qTitle, qText, qSrc;
    private boolean mosqueHot, moving;
    final Compass compass;
    LinearLayout cp, navBox;
    /** «العصري»: the size of the turn when its wing has the room; 0 in the classic design. */
    private int navFull;
    private Turn navArrow;
    private LinearLayout navRow;
    private TextView navDist, navStep, navEta;
    private boolean navOn;
    private final LinearLayout dests;
    final LinearLayout[] destViews = new LinearLayout[4];
    private final Ui.Icon[] destIcons = new Ui.Icon[4];
    TextView mosqueKm;
    LinearLayout navCell, placesCell, suggestBox;
    TextView suggestText;
    private Ui.Icon placesIcon, suggestIcon;
    private Runnable suggestRun;
    private boolean suggestOn;
    private int suggestKind = Ui.Icon.NAVI;
    private Ui.Icon navIcon;

    /** openGauge / openQuote: the speed card and the quote card open to the whole screen (Full). */
    Drive(Context c, int height, Runnable openGauge, Runnable openQuote, Runnable home, Runnable work, Runnable mosque, Runnable fuel, Runnable navApp, Runnable places) {
        super(c);
        H = height / 100f;
        setOrientation(VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_RTL);
        boolean right = Prefs.side(c).equals("right");   // the panel beside it: the gap between the two as between the cards
        setPadding(px(right ? 1.8f : .8f), px(1.8f), px(right ? .8f : 1.8f), px(1.8f));

        // ---- speed and heading
        top = new LinearLayout(c);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(px(2.4f), px(2), px(2.4f), px(1.2f));
        trip = Ui.text(c, px(3), Ui.medium(c), 0);
        trip.setGravity(Gravity.CENTER);
        dial = new Dial(c);
        top.addView(dial, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        LinearLayout cp = new LinearLayout(c);
        cp.setOrientation(VERTICAL);
        cp.setGravity(Gravity.CENTER);
        cp.setPadding(px(1.4f), 0, px(1.4f), 0);
        compass = new Compass(c);
        heading = Ui.text(c, px(3.8f), Ui.medium(c), 0);
        heading.setGravity(Gravity.CENTER);
        cp.addView(compass, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));   // as large as the card leaves it
        qibla = Ui.text(c, px(2.6f), Ui.regular(c), 0);
        qibla.setGravity(Gravity.CENTER);
        cp.addView(heading, lp(px(1)));
        cp.addView(qibla, lp(px(0.5f)));
        top.addView(cp, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        this.cp = cp;
        // the navigation's next step: shown while a navigation runs, in room taken from the compass
        navBox = new LinearLayout(c) {   // a long road name takes two lines: the arrow gives way, so the arrival is never cut
            @Override protected void onMeasure(int w, int h) {
                LinearLayout.LayoutParams a = (LinearLayout.LayoutParams) navArrow.getLayoutParams();
                if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY && navFull > 0) {
                    int room = MeasureSpec.getSize(h);
                    for (int s = navFull; ; s -= px(1)) {
                        if (a.width != s) { a.width = a.height = s; navArrow.forceLayout(); navRow.forceLayout(); }
                        super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                        if (getMeasuredHeight() <= room || s <= px(9)) break;
                    }
                }
                super.onMeasure(w, h);
            }
        };
        navBox.setOrientation(VERTICAL);
        navBox.setGravity(Gravity.CENTER_VERTICAL);
        navBox.setPadding(px(1.6f), px(1), px(1.6f), px(1));
        LinearLayout nrow = new LinearLayout(c);
        nrow.setGravity(Gravity.CENTER_VERTICAL);
        navArrow = new Turn(c);
        nrow.addView(navArrow, new LayoutParams(px(15), px(15)));
        navDist = Ui.text(c, px(7), Ui.display(c), 0);
        LayoutParams dl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        dl.setMarginStart(px(1.8f));
        nrow.addView(navDist, dl);
        navBox.addView(navRow = nrow);
        navStep = Ui.text(c, px(3.8f), Ui.medium(c), 0);
        navStep.setSingleLine(false);
        navStep.setMaxLines(3);
        navStep.setEllipsize(android.text.TextUtils.TruncateAt.END);
        navBox.addView(navStep, lp(px(0.8f)));
        navEta = Ui.text(c, px(2.5f), Ui.regular(c), 0);
        navEta.setSingleLine(true);
        navEta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        navBox.addView(navEta, lp(px(0.6f)));
        navBox.setVisibility(GONE);
        navBox.setOnClickListener(v -> NotiListener.openNav(getContext()));   // the next step opens the navigation
        top.addView(navBox, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.4f));
        // the card: speed and compass side by side, the trip across the bottom (it had no room under the speed)
        speedCard = new LinearLayout(c);
        speedCard.setOrientation(VERTICAL);
        speedCard.setPadding(0, 0, 0, 0);
        speedCard.addView(top, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        tripRule = new View(c);
        speedCard.addView(tripRule, new LayoutParams(LayoutParams.MATCH_PARENT, 1) {{ setMargins(px(3), 0, px(3), 0); }});
        speedCard.addView(trip, new LayoutParams(LayoutParams.MATCH_PARENT, px(6.4f)));
        speedCard.setOnClickListener(v -> openGauge.run());
        top.setOnClickListener(v -> openGauge.run());
        addView(speedCard, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.25f));

        // ---- the guessed destination when a trip starts («إلى العمل؟»), or an offer to name a place: one tap
        suggestBox = new LinearLayout(c);
        suggestBox.setGravity(Gravity.CENTER_VERTICAL);
        suggestBox.setPadding(px(2.4f), 0, px(2.4f), 0);
        suggestIcon = new Ui.Icon(c, Ui.Icon.NAVI, 0);
        suggestBox.addView(suggestIcon, new LayoutParams(px(4.4f), px(4.4f)));
        suggestText = Ui.text(c, px(3.8f), Ui.medium(c), 0);
        suggestText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LayoutParams stl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        stl.setMarginStart(px(1.6f));
        suggestBox.addView(suggestText, stl);
        suggestBox.setVisibility(GONE);
        suggestBox.setOnClickListener(v -> { Runnable r = suggestRun; showSuggest(null, null, Ui.Icon.NAVI); if (r != null) r.run(); });
        addView(suggestBox, new LayoutParams(LayoutParams.MATCH_PARENT, px(9)) {{ topMargin = px(1.6f); }});

        // ---- Radarbot
        alertBox = new LinearLayout(c);
        alertBox.setGravity(Gravity.CENTER_VERTICAL);
        alertBox.setPadding(px(2.4f), 0, px(2.4f), 0);
        alert = Ui.text(c, px(3.6f), Ui.medium(c), 0);
        alert.setEllipsize(android.text.TextUtils.TruncateAt.END);
        alertBox.addView(alert);
        alertBox.setVisibility(GONE);
        addView(alertBox, new LayoutParams(LayoutParams.MATCH_PARENT, px(8)) {{ topMargin = px(1.6f); }});

        // ---- quick destinations as symbols: home (a house), work (a briefcase), the nearest mosque, the nearest station
        dests = new LinearLayout(c);
        dests.setOrientation(HORIZONTAL);
        int[] icons = {Ui.Icon.HOUSE, Ui.Icon.BRIEFCASE, Ui.Icon.MOSQUE, Ui.Icon.FUEL};
        String[] says = {"البيت", "العمل", "أقرب مسجد", "أقرب محطة وقود"};
        Runnable[] go = {home, work, mosque, fuel};
        for (int i = 0; i < 4; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setGravity(Gravity.CENTER);
            cell.setContentDescription(says[i]);
            destIcons[i] = new Ui.Icon(c, icons[i], 0);
            cell.addView(destIcons[i], new LayoutParams(px(6), px(6)));
            if (i == 2) {   // «٣ كم» beside the mosque while one is ahead around an adhan
                mosqueKm = Ui.text(c, px(3.2f), Ui.medium(c), 0);
                mosqueKm.setVisibility(GONE);
                LayoutParams ml = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                ml.setMarginStart(px(1));
                cell.addView(mosqueKm, ml);
            }
            final Runnable r = go[i];
            cell.setOnClickListener(v -> r.run());
            LayoutParams l = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
            if (i > 0) l.setMarginStart(px(1.4f));
            dests.addView(cell, l);
            destViews[i] = cell;
        }
        // and the navigation app itself (the one chosen in the settings), set apart by a gold tint
        navCell = new LinearLayout(c);
        navCell.setGravity(Gravity.CENTER);
        navCell.setContentDescription("تطبيق الملاحة");
        navIcon = new Ui.Icon(c, Ui.Icon.NAVI, 0);
        navCell.addView(navIcon, new LayoutParams(px(5.4f), px(5.4f)));
        navCell.setOnClickListener(v -> navApp.run());
        LayoutParams nl = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        nl.setMarginStart(px(1.4f));
        dests.addView(navCell, nl);
        // the owner's own places (learned from the trips), when there are any: a star that lists them
        placesCell = new LinearLayout(c);
        placesCell.setGravity(Gravity.CENTER);
        placesCell.setContentDescription("أماكني");
        placesIcon = new Ui.Icon(c, Ui.Icon.STAR, 0);
        placesCell.addView(placesIcon, new LayoutParams(px(5.6f), px(5.6f)));
        placesCell.setOnClickListener(v -> places.run());
        placesCell.setVisibility(GONE);
        LayoutParams sl2 = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        sl2.setMarginStart(px(1.4f));
        dests.addView(placesCell, 4, sl2);
        addView(dests, new LayoutParams(LayoutParams.MATCH_PARENT, px(9)) {{ topMargin = px(1.6f); }});

        // ---- the quote of the hour
        quoteBox = new LinearLayout(c);
        quoteBox.setOrientation(VERTICAL);
        quoteBox.setPadding(px(3), px(2.2f), px(3), px(2.2f));
        remind = Ui.text(c, px(2.8f), Ui.medium(c), 0);
        remind.setVisibility(GONE);

        qTitle = Ui.text(c, px(2.8f), Ui.regular(c), 0);
        qText = Ui.text(c, px(3.8f), Ui.calm(c), 0);
        qText.setSingleLine(false);
        qText.setMaxLines(4);
        qText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        qText.setLineSpacing(0, 1.2f);
        qSrc = Ui.text(c, px(2.5f), Ui.regular(c), 0);
        // the kind and the day's reminder across the top, the source at the foot, the text in the middle of what is left
        LinearLayout qHead = new LinearLayout(c);
        qHead.setGravity(Gravity.CENTER_VERTICAL);
        qHead.addView(qTitle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        qHead.addView(remind);
        quoteBox.addView(qHead, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        qText.setGravity(Gravity.CENTER_VERTICAL);
        quoteBox.addView(qText, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        quoteBox.addView(qSrc);
        quoteBox.setOnClickListener(v -> openQuote.run());
        addView(quoteBox, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1) {{ topMargin = px(1.6f); }});
        setDay(false);
    }
    private int px(float h) { return Math.round(h * H); }
    private LayoutParams lp(int top) { LayoutParams l = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); l.topMargin = top; return l; }

    private boolean over;
    /** The speed's card; in «العصري» red all over while above the limit (red letters on its blue were hard to see). */
    private Ui.Theme wing() { return Ui.youth() ? tq : ts; }   // the next step stands on the speed's card, in «العصري» on the word's
    private void paintSpeed() {
        ts = th.on(over ? Ui.OVER : Ui.SPEED);
        speedCard.setBackground(Ui.card(ts, px(2.6f), false));
        dial.colors(ts); tripRule.setBackgroundColor(ts.line); heading.setTextColor(ts.sand);
        Ui.Theme n = wing();
        navDist.setTextColor(n.fg); navStep.setTextColor(n.fg); navEta.setTextColor(n.muted);
        navBox.setBackground(Ui.youth() ? null : Ui.box(n.panel2, n.line, px(2)));
        navArrow.set(NotiListener.navIcon, n.sand);
        compass.colors(ts);
        trip.setTextColor(ts.muted); qibla.setTextColor(ts.muted);
        if (look != null) look.run();
    }

    void setDay(boolean d) {
        th = new Ui.Theme(d);
        tq = th.on(Ui.QUOTE);
        setBackgroundColor(th.bg);
        paintSpeed();
        alertBox.setBackground(Ui.box(0xffe9a24b, 0, px(1.6f))); alert.setTextColor(0xff1b1408);
        if (Ui.vivid()) { alertBox.setBackground(Ui.box(Ui.TILE_INK, 0xffffdc45, px(1.6f))); alert.setTextColor(0xffffdc45); }   // on a coloured wing: dark, ringed in yellow
        quoteBox.setBackground(Ui.blocks() ? Ui.card(tq, px(2.6f), false) : new Ui.StarCard(th, px(2.6f)));
        qTitle.setTextColor(tq.sand); qText.setTextColor(tq.fg); qSrc.setTextColor(tq.muted);
       
        remind.setBackground(Ui.box(Ui.alpha(tq.sand, .14f), 0, px(3))); remind.setPadding(px(1.6f), px(.8f), px(1.6f), px(.8f)); remind.setTextColor(tq.sand);
        paintDests();
    }

    /** The four destinations; the mosque stands out around each adhan (30 minutes before to 20 after). */
    private void paintDests() {
        float round = px(Ui.youth() ? 20 : 2);
        for (int i = 0; i < 4; i++) {
            boolean hot = i == 2 && mosqueHot;
            if (Ui.blocks()) {   // each its own colour; the mosque around an adhan is ringed
                destViews[i].setBackground(hot ? Ui.box(Ui.tile(Ui.vivid() ? i : 5, th), th.fg, round, 2) : Ui.box(Ui.tile(i, th), 0, round));
                destIcons[i].set(destIcons[i].kind, Ui.tileInk(hot ? 5 : i, th));   // of one accent: the whole of it, as the navigation's
                continue;
            }
            destViews[i].setBackground(hot ? Ui.box(th.sand, 0, px(2)) : Ui.box(th.panel, th.line, px(2)));
            destIcons[i].set(destIcons[i].kind, hot ? th.sandInk : th.sand);
        }
        mosqueKm.setTextColor(Ui.blocks() ? Ui.tileInk(mosqueHot ? 5 : 2, th) : mosqueHot ? th.sandInk : th.fg);
        navCell.setBackground(Ui.blocks() ? Ui.box(Ui.tile(5, th), 0, round) : Ui.box(Ui.alpha(th.sand, .16f), Ui.alpha(th.sand, .55f), px(2)));
        navIcon.set(Ui.Icon.NAVI, Ui.blocks() ? Ui.tileInk(5, th) : th.sand);
        placesCell.setBackground(Ui.blocks() ? Ui.box(Ui.tile(4, th), 0, round) : Ui.box(th.panel, th.line, px(2)));
        placesIcon.set(Ui.Icon.STAR, Ui.blocks() ? Ui.tileInk(4, th) : th.sand);
        suggestBox.setBackground(Ui.box(th.sand, 0, px(1.6f)));
        suggestText.setTextColor(th.sandInk);
        suggestIcon.set(suggestKind, th.sandInk);
    }
    /**
     * While a navigation runs: the speed, a smaller compass (no words under it) and the next step: the turn's arrow,
     * the distance, the instruction and the arrival. Otherwise the speed and the compass as before.
     */
    void showNav(boolean on, String dist, String step, String eta, android.graphics.Bitmap icon) {
        if (on != navOn) {
            navOn = on;
            navBox.setVisibility(on ? VISIBLE : GONE);
            if (wordBox != null) wordBox.setVisibility(on ? GONE : VISIBLE);
            if (wingLook != null) wingLook.run();
            fit();
            ((LayoutParams) cp.getLayoutParams()).weight = on ? 0.6f : 1f;
            cp.requestLayout();
        }
        if (!on) return;
        set(navDist, dist); set(navStep, step); set(navEta, eta);
        navStep.setVisibility(step.isEmpty() ? GONE : VISIBLE);
        navEta.setVisibility(eta.isEmpty() ? GONE : VISIBLE);
        navArrow.set(icon, wing().sand);   // in the card's gold
        navDist.setVisibility(dist.isEmpty() ? GONE : VISIBLE);
        navRow.setVisibility(dist.isEmpty() && icon == null ? GONE : VISIBLE);
    }
    /** «العصري»: the turn as large as its wing lets it; smaller while an alert's line stands over it. */
    void navSize(boolean line) {
        int s = px(line ? 12.5f : 16);
        if (navFull != s) {
            navFull = s;
            navArrow.getLayoutParams().width = navArrow.getLayoutParams().height = s;
            navDist.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(line ? 7 : 8.4f));
            navStep.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(line ? 3.6f : 4));
            navArrow.requestLayout();
        }
        navStep.setLineSpacing(0, .88f);
        navStep.setMaxLines(line ? 1 : 2);
    }

    void setMosqueHot(boolean hot) { if (hot != mosqueHot) { mosqueHot = hot; paintDests(); } }
    /** «٣ كم» beside the mosque's symbol while one is ahead around an adhan; null: the symbol alone. */
    void setMosqueAhead(String km) {
        mosqueKm.setVisibility(km == null ? GONE : VISIBLE);
        if (km != null) set(mosqueKm, km);
        destViews[2].setContentDescription(km == null ? "أقرب مسجد" : "مسجد بعد " + km);
    }

    /**
     * The speed card gives its height to the lines under it (the gold one, the orange one): with one of them the words
     * under the compass go (they ran into the trip's line), with both the heading too; the dial and the compass fill what is left.
     */
    private void fit() {
        if (Ui.youth()) return;   // its wheel shares its room with none
        int bars = (suggestBox.getVisibility() == VISIBLE ? 1 : 0) + (alertBox.getVisibility() == VISIBLE ? 1 : 0);
        heading.setVisibility(navOn || bars >= 2 ? GONE : VISIBLE);
        qibla.setVisibility(navOn || bars >= 1 ? GONE : VISIBLE);
    }
    /** The gold line: a text and what its tap does; null: gone. */
    void showSuggest(String text, Runnable r, int icon) {
        if (suggestBox.isPressed()) return;   // not under a finger
        if (icon != suggestKind) { suggestKind = icon; suggestIcon.set(icon, th.sandInk); }
        suggestRun = r;
        boolean was = suggestBox.getVisibility() == VISIBLE;
        suggestOn = text != null;
        suggestBox.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) set(suggestText, text);
        if (was != (text != null)) fit();
        if (Ui.youth()) suggestBox.setVisibility(suggestOn && alertBox.getVisibility() != VISIBLE ? VISIBLE : GONE);   // one line at a time over the next step: the alert first
        if (wingLook != null) wingLook.run();
    }
    /** The guest's screen: no home, no work; in the home's place a lock, the way out with the number (its own action knows). */
    private boolean guest;
    void showGuest(boolean on) {
        if (on == guest) return;
        guest = on;
        destIcons[0].set(on ? Ui.Icon.LOCK : Ui.Icon.HOUSE, 0);
        destViews[0].setContentDescription(on ? "وضع الضيف" : "البيت");
        View work = destViews[1].getParent() == dests ? destViews[1] : (View) destViews[1].getParent();   // in «العصري» each stands in a place of its own
        work.setVisibility(on ? GONE : VISIBLE);
        paintDests();
    }
    void showPlaces(boolean any) {
        placesCell.setVisibility(any ? VISIBLE : GONE);
        if (placesHold != null) placesHold.setVisibility(any ? VISIBLE : GONE);
    }

    void showTrip(String s) {
        if (Ui.youth()) s = s.replaceAll("\\s+·\\s+", "\n");   // two lines at the wheel's foot
        set(trip, s); trip.setVisibility(s.isEmpty() ? GONE : VISIBLE); tripRule.setVisibility(s.isEmpty() ? GONE : VISIBLE); }

    /** qiblaDeg: from north, at the car's place. Said relative to the car when its heading is known. */
    void showQibla(float qiblaDeg) {
        compass.qibla = qiblaDeg;
        if (compass.bearing < 0) { set(qibla, "القبلة " + Ui.ar(Math.round(qiblaDeg)) + "° من الشمال"); return; }
        int rel = Math.round(((qiblaDeg - compass.bearing) % 360 + 360) % 360);
        String s;
        if (rel <= 15 || rel >= 345) s = "القبلة أمام السيارة";
        else if (rel >= 165 && rel <= 195) s = "القبلة خلف السيارة";
        else if (rel < 180) s = "القبلة يمين السيارة بـ" + Ui.ar(rel) + "°";
        else s = "القبلة يسار السيارة بـ" + Ui.ar(360 - rel) + "°";
        set(qibla, s);
    }

    /** One line over the quote: «اليوم الجمعة: سورة الكهف», «غدًا الاثنين: يُستحب صيامه» … */
    void showRemind(String s) { remind.setVisibility(s == null ? GONE : VISIBLE); if (s != null) set(remind, s); }

    private static final String[] DIRS = {"شمال", "شمال شرق", "شرق", "جنوب شرق", "جنوب", "جنوب غرب", "غرب", "شمال غرب"};

    /** Standing a while («العصري»): what the wheel shows in place of the speed, {over it, the number}; null: the speed. */
    String[] parked;
    float parkedPart, dim;   // how much of the wait has gone; how far the light wheel is dimmed (after Isha)
    void showParked(String[] p, float part) {
        if (java.util.Arrays.equals(p, parked) && Math.abs(part - parkedPart) < .004f) return;
        parked = p; parkedPart = part;
        set(heading, p != null ? p[0] : compass.bearing < 0 ? "الاتجاه أثناء السير" : DIRS[Math.round(compass.bearing / 45f) % 8]);
        dial.invalidate();
    }
    void showDim(float f) { if (Math.abs(f - dim) > .03f || f != dim && (f == 0 || f == 1)) { dim = f; dial.invalidate(); } }

    /** kmh < 0: no GPS fix; bearing < 0: unknown (only while moving does GPS give one). */
    void showSpeed(int kmh, float bearing, int limit) {
        boolean now = Ui.blocks() && limit > 0 && kmh > limit - (over ? 3 : 0);   // back only when clearly under: no flicker at the edge
        if (now != over) { over = now; paintSpeed(); }
        if (dial.kmh != kmh || dial.limit != limit) {
            dial.kmh = kmh; dial.limit = limit; dial.invalidate();
            dial.setContentDescription(kmh < 0 ? "السرعة" : "السرعة " + Ui.ar(kmh));
        }
        if (bearing >= 0) {
            compass.bearing = bearing;
            compass.invalidate();
            if (parked == null) set(heading, DIRS[Math.round(bearing / 45f) % 8]);
        } else if (compass.bearing < 0 && parked == null) set(heading, "الاتجاه أثناء السير");
    }
    /** What a tap on the orange line does (the rest reminder: a search for a station); null: nothing. */
    void setAlertAction(Runnable r) { alertBox.setOnClickListener(r == null ? null : v -> r.run()); alertBox.setClickable(r != null); }

    void showAlert(String text) {
        boolean was = alertBox.getVisibility() == VISIBLE;
        alertBox.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) set(alert, text);
        if (was != (text != null)) fit();
        if (Ui.youth()) suggestBox.setVisibility(suggestOn && alertBox.getVisibility() != VISIBLE ? VISIBLE : GONE);   // one line at a time over the next step: the alert first
        if (wingLook != null) wingLook.run();
    }
    /** Moving: one short text in a bigger letter, two lines at most; stopped: up to three lines. */
    void showQuote(String[] q, boolean movingNow) {
        if (movingNow != moving) {
            moving = movingNow;
            qText.setMaxLines(4);
        }
        int n = q[1].length();   // a short text in a bigger letter: it fills the card instead of floating in it
        float size = px((n <= 70 ? 4.8f : n <= 130 ? 4.2f : 3.8f) * (Ui.youth() ? .88f : 1));
        if (qText.getTextSize() != size) qText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        set(qTitle, q[0]); set(qText, q[1]); set(qSrc, q[2]);
    }

    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    /**
     * The speed: the number large in the middle of an arc that fills with it (0 to 180), the unit under it, and the road's
     * limit as its sign at the arc's foot with a notch on the arc. Over the limit the number and the arc turn red.
     */
    static final class Dial extends View {
        static final float MAX = 180, FROM = 150, SWEEP = 240;
        int kmh = -1, limit;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), num = new Paint(Paint.ANTI_ALIAS_FLAG), sign = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF arc = new android.graphics.RectF();
        private final android.graphics.Typeface bold, reg;
        private Ui.Theme th = new Ui.Theme(false);
        Dial(Context c) {
            super(c);
            bold = Ui.display(c); reg = Ui.regular(c);
            num.setTextAlign(Paint.Align.CENTER);
            sign.setTextAlign(Paint.Align.CENTER);
            sign.setTypeface(bold);
        }
        View mirror;   // the wheel that draws this one's numbers instead of it (Cockpit)
        @Override public void invalidate() { super.invalidate(); if (mirror != null) mirror.invalidate(); }
        void colors(Ui.Theme t) { th = t; invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            float r = Math.min(getWidth() * .46f, getHeight() / 1.62f), w = r * .1f, cx = getWidth() / 2f;
            float cy = (getHeight() - r * 1.56f) / 2 + r;
            r -= w / 2;
            boolean over = limit > 0 && kmh > limit;
            int hot = over && !Ui.blocks() ? 0xffe0533d : th.sand;
            arc.set(cx - r, cy - r, cx + r, cy + r);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND);
            if (Ui.blocks()) {   // blocks that light one after the other, from the lime to the pink
                w = r * .19f;
                p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.BUTT);
                r -= w * .25f; arc.set(cx - r, cy - r, cx + r, cy + r);
                int n = 30;
                float step = SWEEP / n;
                for (int i = 0; i < n; i++) {
                    float at = i / (n - 1f);
                    boolean lit = kmh > 0 && i * MAX / n < kmh;
                    p.setColor(lit ? Ui.heat(th, at) : th.line);
                    cv.drawArc(arc, FROM + i * step + step * .16f, step * .68f, false, p);
                }
            } else {
                p.setColor(th.line);
                cv.drawArc(arc, FROM, SWEEP, false, p);
                if (kmh > 0) { p.setColor(hot); cv.drawArc(arc, FROM, SWEEP * Math.min(1, kmh / MAX), false, p); }
            }
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(r * .016f);
            p.setColor(th.muted);
            if (!Ui.blocks()) for (int v = 0; v <= MAX; v += 20) {   // a fine scale inside the arc
                cv.save(); cv.rotate(FROM + SWEEP * v / MAX, cx, cy);
                cv.drawLine(cx + r * .86f, cy, cx + r * .81f, cy, p);
                cv.restore();
            }
            if (limit > 0) {   // the limit's notch across the arc
                cv.save(); cv.rotate(FROM + SWEEP * Math.min(1, limit / MAX), cx, cy);
                p.setColor(Ui.blocks() ? 0xffffffff : 0xffe0533d); p.setStrokeWidth(r * .045f);
                cv.drawLine(cx + r - w * .9f, cy, cx + r + w * .5f, cy, p);
                cv.restore();
            }
            String t = kmh < 0 ? "—" : Ui.ar(kmh);
            num.setTypeface(bold); num.setTextSize(r * (t.length() > 2 ? .66f : .82f) * (Ui.youth() ? 1.12f : 1)); num.setColor(over && !Ui.blocks() ? hot : th.fg);
            android.graphics.Rect b = new android.graphics.Rect();
            num.getTextBounds("٨", 0, 1, b);   // centred by the digits' own height, not the font's lines
            cv.drawText(t, cx, cy - r * .06f - (b.top + b.bottom) / 2f, num);
            num.setTypeface(reg); num.setTextSize(r * .17f); num.setColor(th.muted);
            cv.drawText("كم/س", cx, cy + r * .5f, num);
            if (limit > 0) {   // the sign, on a ring of the card's own colour where it meets the arc
                float s = r * .24f, x = cx + r * .82f, y = cy + r * .42f;
                p.setStyle(Paint.Style.FILL); p.setColor(th.panel);
                cv.drawCircle(x, y, s * 1.16f, p);
                Sign.draw(cv, sign, x, y, s, limit);
            }
        }
    }

    /** A road sign: the limit in black on white, in a red ring. */
    static final class Sign {
        private Sign() {}
        static void draw(Canvas cv, Paint p, float cx, float cy, float r, int limit) {
            p.setStyle(Paint.Style.FILL); p.setColor(0xffffffff);
            cv.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .2f); p.setColor(0xffd7261e);
            cv.drawCircle(cx, cy, r * .9f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xff111111);
            String t = Ui.ar(limit);
            p.setTextSize(r * (t.length() > 2 ? .78f : .95f));
            Paint.FontMetrics fm = p.getFontMetrics();
            cv.drawText(t, cx, cy - (fm.ascent + fm.descent) / 2, p);
        }
    }

    /** A small house (roof and walls) centred at x, y: the home's mark on the compasses. */
    static void house(Canvas cv, float x, float y, float s, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        Path h = new Path();
        h.moveTo(x, y - s); h.lineTo(x + s, y - s * .1f); h.lineTo(x + s * .7f, y - s * .1f); h.lineTo(x + s * .7f, y + s);
        h.lineTo(x - s * .7f, y + s); h.lineTo(x - s * .7f, y - s * .1f); h.lineTo(x - s, y - s * .1f); h.close();
        cv.drawPath(h, p);
    }
    /** The Kaaba: a black block with its gold band, on a white round so that it is seen on any ground. */
    static void kaaba(Canvas cv, float x, float y, float s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xffffffff); cv.drawCircle(x, y, s * 1.6f, p);
        p.setColor(0xff101010); cv.drawRoundRect(x - s * .88f, y - s * .92f, x + s * .88f, y + s * .92f, s * .16f, s * .16f, p);
        p.setColor(0xfff5c21b); cv.drawRect(x - s * .88f, y - s * .5f, x + s * .88f, y - s * .14f, p);
    }
    /** The home's mark kept clear of the Kaaba's: where the two would touch, the home gives way (the qibla stays exact). */
    static float apart(float home, float qibla, float least) {
        if (home < 0 || qibla < 0) return home;
        float d = ((home - qibla) % 360 + 540) % 360 - 180;
        return Math.abs(d) >= least ? home : (qibla + (d < 0 ? -least : least) + 360) % 360;
    }
    void showHome(float b) { if (Math.abs(compass.home - b) > .5f) { compass.home = b; compass.invalidate(); } }

    /** A compass rose that turns: the car's arrow points up, north («ش») moves around it. */
    static final class Compass extends View {
        float bearing = -1, qibla = -1, home = -1;
        View mirror;
        @Override public void invalidate() { super.invalidate(); if (mirror != null) mirror.invalidate(); }
        private final Paint kaaba = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), mark = new Paint(Paint.ANTI_ALIAS_FLAG),
                car = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
        Compass(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            label.setTextAlign(Paint.Align.CENTER);
            label.setTypeface(Ui.medium(c));
        }
        void colors(Ui.Theme th) {
            ring.setColor(th.line); mark.setColor(th.muted); car.setColor(th.fg); label.setColor(th.sand); kaaba.setColor(th.sand);
            invalidate();
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), cx = w / 2, cy = getHeight() / 2f, r = Math.min(w, getHeight()) / 2f - 3;
            car.setAlpha(255);
            ring.setStyle(Paint.Style.FILL); ring.setAlpha(70);
            cv.drawCircle(cx, cy, r, ring);
            ring.setStyle(Paint.Style.STROKE); ring.setAlpha(255);
            ring.setStrokeWidth(r * .035f);
            cv.drawCircle(cx, cy, r, ring);
            cv.save();
            cv.rotate(bearing < 0 ? 0 : -bearing, cx, cy);   // north turns against the heading
            for (int i = 0; i < 36; i++) {
                boolean big = i % 9 == 0;
                cv.save();
                cv.rotate(i * 10, cx, cy);
                mark.setStrokeWidth(r * (big ? .035f : .016f));
                cv.drawLine(cx, cy - r * .95f, cx, cy - r * (big ? .84f : .89f), mark);
                cv.restore();
            }
            label.setTextSize(r * .25f);
            int gold = label.getColor();
            String[] side = {"ش", "ق", "ج", "غ"};
            for (int i = 0; i < 4; i++) {   // the four sides, each upright at its place; north in the accent
                double a = Math.toRadians(i * 90);
                float x = cx + (float) Math.sin(a) * r * .63f, y = cy - (float) Math.cos(a) * r * .63f;
                cv.save();
                cv.rotate(bearing < 0 ? 0 : bearing, x, y);
                label.setColor(i == 0 ? gold : mark.getColor());
                cv.drawText(side[i], x, y + r * .07f, label);
                cv.restore();
            }
            label.setColor(gold);
            if (home >= 0) { cv.save(); cv.rotate(apart(home, qibla, 20), cx, cy); house(cv, cx, cy - r * .9f, r * .15f, 0xff4fbf7a); cv.restore(); }   // the home, green
            if (qibla >= 0) {   // the qibla: the Kaaba on the rim, in the same turning frame as north
                cv.save();
                cv.rotate(qibla, cx, cy);
                kaaba.setStyle(Paint.Style.STROKE);
                kaaba.setStrokeWidth(r * .04f);
                cv.drawLine(cx, cy - r * .74f, cx, cy - r * .5f, kaaba);
                kaaba(cv, cx, cy - r * .89f, r * .12f);
                cv.restore();
            }
            cv.restore();
            Path p = new Path();   // the car: an arrow pointing up
            p.moveTo(cx, cy - r * .42f);
            p.lineTo(cx + r * .26f, cy + r * .32f);
            p.lineTo(cx, cy + r * .16f);
            p.lineTo(cx - r * .26f, cy + r * .32f);
            p.close();
            car.setAlpha(bearing < 0 ? 110 : 255);
            cv.drawPath(p, car);
        }
    }
}
