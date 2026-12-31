package sa.urcar.home;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** «سجل الوقود»: each filling as its owner writes it, and what they tell together. */
public class FuelActivity extends FormPage {
    private List<Fuel.Fill> all;
    private Fuel.Fill edit;
    private boolean fresh, here;        // a new one; its place to be kept as a station
    private double odo0;
    private String litres = "", amount = "", price = "", odo = "";
    private char made;                  // which of the two the price gave: 'l' the litres, 'a' the money; 0: neither
    private boolean filling;            // its field is being filled, not typed in

    @Override protected void onCreate(Bundle b) { super.onCreate(b); if (!isFinishing() && getIntent().getBooleanExtra("add", false)) add(); }
    @Override protected void onResume() { super.onResume(); if (!isFinishing()) load(); }
    @Override public void onBackPressed() { if (edit != null) { edit = null; build(); } else super.onBackPressed(); }
    private void load() { Store.read(this, Fuel::all, r -> { all = r == null ? new ArrayList<>() : r; if (edit == null && !isFinishing()) build(); }); }
    @Override void build() { if (edit != null) write(); else list(); }

    private void add() {
        long now = System.currentTimeMillis();
        Fuel.Fill f = edit = new Fuel.Fill(), last = Fuel.last();
        fresh = true;
        f.at = now;
        f.odo = odo0 = Odo.now(this);
        if (last != null) { f.grade = last.grade; f.price = Fuel.price(last.grade); }   // the price stays until its owner changes it
        Parked p = PanelService.live == null ? null : PanelService.live.placeHere();
        here = p != null && !p.old() && !p.wide() && PanelService.live.m.standing(now);
        if (here) { f.lat = p.lat; f.lon = p.lon; Fuel.Fill s = Fuel.station(p.lat, p.lon, now); if (s != null) f.station = s.station; }
        texts();
    }
    private void change(Fuel.Fill f) { edit = f; fresh = false; here = f.lat < 90; odo0 = f.odo; texts(); build(); }
    private void texts() { made = 0; litres = put(edit.litres, 2); amount = put(edit.amount, 2); price = put(edit.price, 3); odo = edit.odo < 0 ? "" : put(Odo.shown(this, edit.odo), 0); }

    // ---------------------------------------------------------------- the log
    private void list() {
        long now = System.currentTimeMillis();
        frame("سجل الوقود", "ما تكتبه أنت، ولا يُضاف شيء وحده");
        act(Ui.Icon.FUEL, "تعبئة جديدة", true, () -> { add(); build(); });
        if (all == null) { nothing("لحظة…"); return; }
        if (all.isEmpty()) { nothing("لا تعبئات بعد. اكتب كل تعبئة، وبعد مرتين تملأ فيهما الخزان كاملًا يظهر استهلاك سيارتك الحقيقي."); return; }
        Fuel.Stats s = Fuel.stats(all, now);
        LinearLayout[] half = halves(1, 1.1f);
        List<View> f = new ArrayList<>();
        if (s.l100 > 0) {
            boolean mi = Odo.miles(this);
            f.add(figure("المتوسط", Odo.n(100 / s.l100 / (mi ? Odo.MILE : 1), 1), (mi ? "ميل" : "كم") + " لكل لتر"));
            f.add(figure("لكل ١٠٠ " + Odo.unit(this), Odo.n(s.l100 * (mi ? Odo.MILE : 1), 1) + " ل", "آخر مرة " + Odo.n(s.lastL100 * (mi ? Odo.MILE : 1), 1)));
            if (s.perKm > 0) f.add(figure("تكلفة ال" + (mi ? "ميل" : "كيلو"), Odo.n(s.perKm * (mi ? Odo.MILE : 1), 2), Odo.money(this)));
        }
        f.add(figure("هذا الشهر", Odo.cost(this, s.month), s.before > 0 ? "الماضي " + Odo.cost(this, s.before) : s.litres > 0 ? Odo.n(s.litres, 0) + " لتر" : ""));
        f.add(figure("آخر ٧ أيام", Odo.cost(this, s.week), ""));
        f.add(figure("هذه السنة", Odo.cost(this, s.year), ""));
        grid(half[0], 2, f);
        half[0].addView(words(s.l100 > 0 ? "المتوسط من " + Ui.qty(s.spans, "مسافة", "مسافتين", "مسافات") + " بين خزانين مملوءين، " + Odo.text(this, s.kmSpan) + "." : "يظهر الاستهلاك بعد تعبئتين كاملتين مع قراءة العداد، فلا يُعطيك متوسطًا مضللًا.", 2.6f, th.muted, false));
        if (!s.prices.isEmpty()) {
            half[0].addView(words("السعر", 3, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); bottomMargin = px(.6f); }});
            for (Object[] p : s.prices.subList(0, Math.min(5, s.prices.size()))) half[0].addView(words(p[0] + ": " + Odo.n((Double) p[1], 2) + " منذ " + Day.date((Long) p[2]), 2.8f, th.fg, false));
        }
        for (Fuel.Fill x : all.subList(0, Math.min(120, all.size()))) {
            LinearLayout card = new LinearLayout(this), w = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(3), px(1.5f), px(2), px(1.5f));
            card.setBackground(ground(false));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(words((x.amount > 0 ? Odo.cost(this, x.amount) : "تعبئة") + (x.litres > 0 ? "، " + Odo.n(x.litres, 1) + " لتر" : ""), 3.5f, th.fg, true));
            w.addView(words(Day.date(x.at) + "، " + x.grade + (x.full ? "، كاملة" : "، جزئية") + (x.station.isEmpty() ? "" : "، " + x.station), 2.7f, th.muted, false));
            if (x.odo >= 0) w.addView(words("العداد " + Odo.text(this, x.odo) + (x.typed ? "" : " (تقديري)"), 2.7f, th.muted, false));
            card.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(tool(Ui.Icon.EDIT, "عدّل", () -> change(x)));
            card.addView(tool(Ui.Icon.TRASH, "احذف", () -> sure("حذف هذه التعبئة؟ يُعاد حساب المتوسط بدونها.", "احذف", () -> Fuel.delete(this, x.id, this::load))));
            half[1].addView(card, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
        }
    }

    // ---------------------------------------------------------------- writing one
    private void write() {
        final Fuel.Fill f = edit;
        frame(fresh ? "تعبئة جديدة" : "تعديل التعبئة", "اكتب المبلغ أو اللترات، ويُحسب الآخر من سعر اللتر");
        act(Ui.Icon.DONE, "احفظ", true, this::save);
        act(Ui.Icon.BACK, "إلغاء", false, () -> { edit = null; load(); build(); });
        LinearLayout col = column(), a = line(col);
        final android.widget.EditText p = field(a, "سعر اللتر", price, "٢٫٣٣", true, 1, s -> price = s),
                m = field(a, "المبلغ (" + Odo.money(this) + ")", amount, "١٠٠", true, 1, s -> amount = s),
                l = field(a, "أو اللترات", litres, "٤٢٫٩", true, 1, s -> litres = s);
        Runnable show = () -> {
            filling = true;
            if (made == 'l' && !litres.contentEquals(l.getText())) l.setText(litres);
            if (made == 'a' && !amount.contentEquals(m.getText())) m.setText(amount);
            filling = false;
            l.setTextColor(made == 'l' ? th.sand : th.fg); m.setTextColor(made == 'a' ? th.sand : th.fg);   // the worked out one in the accent
        };
        show.run();
        hear(p, s -> { price = s; work(); show.run(); });
        hear(m, s -> { amount = s; made = num(price) > 0 ? 'l' : 0; work(); show.run(); });
        hear(l, s -> { litres = s; made = num(price) > 0 ? 'a' : 0; work(); show.run(); });
        LinearLayout g = group(col, "");
        for (String x : Fuel.GRADES) g.addView(choose(x, f.grade.equals(x), () -> { if (f.grade.equals(x)) return; f.grade = x; price = put(Fuel.price(x), 3); work(); }));
        g.addView(new View(this), new LinearLayout.LayoutParams(px(3), 1));
        g.addView(choose("الخزان كامل", f.full, () -> f.full = true));
        g.addView(choose("جزء منه", !f.full, () -> f.full = false));
        LinearLayout b = line(col);
        field(b, "قراءة العداد (" + Odo.unit(this) + ")" + (f.odo >= 0 && !f.typed ? "، تقديرية: صحّحها" : ""), odo, "من عداد السيارة", true, 1, s -> odo = s);
        field(b, "المحطة", f.station, "اختياري", false, 1, s -> f.station = s);
        field(b, "ملاحظة", f.note, "اختياري", false, 1, s -> f.note = s);
        LinearLayout r = group(col, "");
        r.addView(date(Day.date(f.at), f.at, t -> f.at = Math.min(t, System.currentTimeMillis())));
        r.addView(choose("نسيت تعبئة قبلها", f.missed, () -> f.missed = !f.missed));
        if (f.lat < 90) r.addView(choose("اسألني هنا مرة أخرى", here, () -> here = !here));
        col.addView(words("«نسيت تعبئة قبلها» تمنع حساب متوسط خاطئ." + (f.lat < 90 ? " و«اسألني هنا» يحفظ مكان المحطة على الشاشة ليعرض الاختصار حين تقف عندها." : ""), 2.5f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.4f); }});
    }
    /** The price with the money gives the litres, and with the litres the money; the last of the two typed is the one kept. */
    private void work() {
        double p = num(price), a = num(amount), l = num(litres);
        if (made == 0 && p > 0) made = a > 0 ? 'l' : l > 0 ? 'a' : 0;
        if (made == 'l') litres = p > 0 && a > 0 ? put(a / p, 2) : "";
        if (made == 'a') amount = p > 0 && l > 0 ? put(l * p, 2) : "";
    }
    private void hear(android.widget.EditText in, java.util.function.Consumer<String> to) {
        in.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) { if (!filling) to.accept(s.toString()); }
        });
    }
    private void save() {
        keep();
        final Fuel.Fill f = edit;
        double l = num(litres), a = num(amount), p = num(price), o = num(odo);
        // whole again from what was typed, not from the two digits shown; the price stays as written, and is worked out only when it was not
        if (a > 0 && p > 0 && (made == 'l' || l <= 0)) l = a / p; else if (l > 0 && p > 0 && (made == 'a' || a <= 0)) a = Math.round(l * p * 100) / 100.0; else if (l > 0 && a > 0 && p <= 0) p = a / l;
        if (a <= 0 && l <= 0) { toast("اكتب المبلغ أو اللترات"); return; }
        if (l > 400 || p > 100) { toast("راجع الأرقام: اللترات أو السعر كبير جدًا"); return; }
        double km = o < 0 ? -1 : Odo.toKm(this, o);
        boolean typed = o >= 0 && (odo0 < 0 || Math.abs(Odo.shown(this, odo0) - o) >= 1);
        if (typed && all != null) for (Fuel.Fill x : all) if (x.id != f.id && x.odo >= 0 && x.typed && ((x.at < f.at && x.odo > km) || (x.at > f.at && x.odo < km))) { toast("العداد لا يوافق تعبئة " + Day.date(x.at) + " (" + Odo.text(this, x.odo) + ")"); return; }
        f.litres = Math.max(0, l); f.amount = Math.max(0, a); f.price = Math.max(0, p);
        if (typed) { f.odo = km; f.typed = true; } else if (o < 0) { f.odo = -1; f.typed = false; }
        if (!here) f.lat = f.lon = 999;
        if (typed && fresh && System.currentTimeMillis() - f.at < 3600_000L) Odo.read(this, km);   // read at the pump: the car's own odometer from here on
        Fuel.save(this, f, ok -> { if (!ok) { toast("لم تُحفظ: مساحة الشاشة ممتلئة أو قاعدة البيانات لا تُكتب"); return; } edit = null; load(); build(); });
    }
}
