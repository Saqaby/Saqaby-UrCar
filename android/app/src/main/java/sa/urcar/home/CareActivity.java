package sa.urcar.home;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** «صيانة سيارتي»: what it needs, when, and what was done; the times are the owner's own. */
public class CareActivity extends FormPage {
    private static final int LIST = 0, CAR = 1, ITEM = 2, WHEN = 3, DONE = 4;
    private int at = LIST;
    private List<Care.Item> items;
    private List<Care.Did> did = new ArrayList<>();
    private Care.Item one;
    private Care.Did now;
    private String odo = "", cost = "", nextKm = "", everyKm = "", months = "", days = "", soonKm = "";

    @Override protected void onResume() { super.onResume(); if (!isFinishing()) load(); }
    @Override public void onBackPressed() { if (at == LIST) super.onBackPressed(); else to(one != null && one.id != 0 && at != ITEM ? ITEM : LIST); }
    private void to(int page) { at = page; if (page == LIST) one = null; build(); }
    private void load() {
        Store.read(this, d -> new Object[]{Care.items(d), Care.done(d, 0)}, r -> {
            items = r == null ? new ArrayList<>() : (List<Care.Item>) r[0];
            did = r == null ? new ArrayList<>() : (List<Care.Did>) r[1];
            if (one != null && at == ITEM) { Care.Item x = null; for (Care.Item i : items) if (i.id == one.id) x = i; one = x; if (x == null) at = LIST; }
            if (!isFinishing() && (at == LIST || at == ITEM)) build();
        });
    }
    @Override void build() {
        if (at == CAR) car(); else if (at == ITEM) item(); else if (at == WHEN) when(); else if (at == DONE) done(); else list();
    }

    // ---------------------------------------------------------------- all
    private void list() {
        final long t = System.currentTimeMillis();
        final double o = Odo.now(this);
        String name = Prefs.of(this).getString("car_name", "");
        frame(name.isEmpty() ? "صيانة سيارتي" : name, o < 0 ? "اكتب قراءة العداد مرة، ويقدّر التطبيق ما بعدها" : "العداد نحو " + Odo.text(this, o) + (Odo.since(this) > 1 ? "، تقدير منذ " + Day.date(Odo.at(this)) : ""));
        act(Ui.Icon.CAR, o < 0 ? "اكتب العداد" : "العداد والسيارة", o < 0, () -> { odo = ""; to(CAR); });
        if (items == null) { nothing("لحظة…"); return; }
        LinearLayout[] half = halves(1.3f, 1);
        List<Care.Item> all = new ArrayList<>(items);
        all.sort((a, b) -> b.state(t, o) - a.state(t, o));
        if (all.isEmpty()) half[0].addView(words("أضف ما تتابعه: من القائمة، ثم متى يحين. المواعيد من دليل سيارتك أو ورشتك، فلا يقترح التطبيق موعدًا.", 3.2f, th.muted, false));
        for (Care.Item i : all) {
            int s = i.state(t, o);
            LinearLayout card = new LinearLayout(this), w = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(3), px(1.6f), px(2), px(1.6f));
            card.setBackground(ground(s >= Care.SOON));
            View dot = new View(this);
            dot.setBackground(Ui.box(s == Care.OVER ? RED : s == Care.SOON ? AMBER : s == Care.FINE ? th.sand : Ui.alpha(th.muted, .5f), 0, px(2)));
            card.addView(dot, new LinearLayout.LayoutParams(px(2), px(2)));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(words(i.title(), 3.6f, th.fg, true));
            w.addView(words(i.when(this, t, o), 2.8f, s >= Care.SOON ? th.fg : th.muted, false));
            card.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(2)); }});
            if (s >= Care.SOON) card.addView(pill("أُنجز", true, () -> { one = i; begin(); }));
            card.addView(new Ui.Icon(this, Ui.Icon.NEXTUP, th.muted), new LinearLayout.LayoutParams(px(4.4f), px(4.4f)));
            card.setOnClickListener(v -> { one = i; to(ITEM); });
            half[0].addView(card, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
        }
        half[1].addView(words("أضف", 3, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1); }});
        SettingsActivity.Flow f = new SettingsActivity.Flow(this);
        for (String[] k : Care.KINDS) {
            boolean has = false;
            for (Care.Item i : items) has |= i.kind.equals(k[0]);
            if (!has || k[0].equals("other")) f.addView(pill(k[1], false, () -> { one = new Care.Item(); one.kind = k[0]; texts(); to(WHEN); }));
        }
        half[1].addView(f, new LinearLayout.LayoutParams(-1, -2));
        double year = 0, sum = 0;
        int y = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        java.util.Calendar c = java.util.Calendar.getInstance();
        for (Care.Did x : did) { sum += x.cost; c.setTimeInMillis(x.at); if (c.get(java.util.Calendar.YEAR) == y) year += x.cost; }
        if (sum > 0) {
            List<View> n = new ArrayList<>();
            n.add(figure("هذه السنة", Odo.cost(this, year), "")); n.add(figure("كل ما سُجّل", Odo.cost(this, sum), ""));
            half[1].addView(new View(this), new LinearLayout.LayoutParams(1, px(2)));
            grid(half[1], 2, n);
        }
    }
    private static final int RED = 0xffe5484d, AMBER = 0xffe9a24b;

    // ---------------------------------------------------------------- the car
    private void car() {
        frame("العداد والسيارة", "المسافة بعد القراءة من GPS، وهي تقدير لا قراءة من السيارة");
        act(Ui.Icon.DONE, "احفظ", true, () -> {
            keep();
            double v = num(odo);
            if (!odo.isEmpty() && v < 0) { toast("اكتب القراءة أرقامًا"); return; }
            if (v >= 0) Odo.read(this, Odo.toKm(this, v));
            to(LIST);
        });
        act(Ui.Icon.BACK, "إلغاء", false, () -> to(LIST));
        LinearLayout col = column(), a = line(col);
        double o = Odo.now(this);
        field(a, "قراءة العداد الآن (" + Odo.unit(this) + ")", odo, o < 0 ? "كما في عداد السيارة" : "التقدير " + Odo.n(Odo.shown(this, o), 0), true, 1.2f, s -> odo = s);
        field(a, "اسم السيارة", Prefs.of(this).getString("car_name", ""), "اختياري", false, 1, s -> Prefs.put(this, "car_name", s));
        field(a, "الطراز", Prefs.of(this).getString("car_model", ""), "اختياري", false, 1, s -> Prefs.put(this, "car_model", s));
        LinearLayout r = group(col, "وحدة المسافة");
        r.addView(choose("كيلومتر", !Odo.miles(this), () -> Prefs.put(this, "car_unit", "km")));
        r.addView(choose("ميل", Odo.miles(this), () -> Prefs.put(this, "car_unit", "mi")));
        LinearLayout m = group(col, "العملة");
        for (String x : Odo.MONEY) m.addView(choose(x, Odo.money(this).equals(x), () -> Prefs.put(this, "car_money", x)));
        col.addView(words("اكتب قراءة جديدة متى شئت: تحل محل التقدير كله، فلا تُحسب مسافة مرتين. ما تقطعه السيارة والشاشة مطفأة لا يُحسب، فصحّحها بين حين وآخر.", 2.7f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
    }

    // ---------------------------------------------------------------- one thing
    private void item() {
        final Care.Item i = one;
        final long t = System.currentTimeMillis();
        frame(i.title(), i.when(this, t, Odo.now(this)));
        act(Ui.Icon.DONE, "أُنجز الآن", true, this::begin);
        act(Ui.Icon.CLOCK, "موعده", false, () -> { texts(); to(WHEN); });
        act(Ui.Icon.TRASH, "احذف", false, () -> sure("حذف «" + i.title() + "» وسجله وفواتيره؟", "احذف", () -> Care.delete(this, i, () -> { to(LIST); load(); })));
        List<Care.Did> mine = new ArrayList<>();
        for (Care.Did x : did) if (x.item == i.id) mine.add(x);
        if (mine.isEmpty()) { nothing("لا سجل بعد. حين تنجزه اضغط «أُنجز الآن»، فيُكتب التاريخ والعداد ويُحسب الموعد التالي."); return; }
        LinearLayout col = column();
        for (Care.Did x : mine) {
            LinearLayout card = new LinearLayout(this), w = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(3), px(1.6f), px(2), px(1.6f));
            card.setBackground(ground(false));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(words(Day.date(x.at) + (x.cost > 0 ? "، " + Odo.cost(this, x.cost) : ""), 3.5f, th.fg, true));
            String s = (x.odo >= 0 ? "العداد " + Odo.text(this, x.odo) : "") + (x.note.isEmpty() ? "" : (x.odo >= 0 ? "، " : "") + x.note);
            if (!s.isEmpty()) w.addView(words(s, 2.8f, th.muted, false));
            card.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            if (!x.file.isEmpty()) card.addView(pill("الفاتورة", false, () -> look(x)));
            card.addView(tool(Ui.Icon.EDIT, "عدّل", () -> { now = x; odo = x.odo < 0 ? "" : put(Odo.shown(this, x.odo), 0); cost = put(x.cost, 2); to(DONE); }));
            card.addView(tool(Ui.Icon.TRASH, "احذف", () -> sure("حذف هذا السطر" + (x.file.isEmpty() ? "" : " وفاتورته") + "؟", "احذف", () -> Care.undo(this, x, this::load))));
            col.addView(card, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
        }
    }

    // ---------------------------------------------------------------- when it is due
    private void texts() {
        everyKm = one.everyKm < 0 ? "" : put(Odo.shown(this, one.everyKm), 0); nextKm = one.nextKm < 0 ? "" : put(Odo.shown(this, one.nextKm), 0);
        months = one.months == 0 ? "" : "" + one.months; days = "" + one.soonDays; soonKm = put(Odo.shown(this, one.soonKm), 0);
    }
    private double km(String s) { double v = num(s); return v < 0 ? -1 : Odo.toKm(this, v); }
    private void when() {
        final Care.Item i = one;
        boolean way = Care.byWay(i.kind);
        frame(i.id == 0 ? "أضف: " + i.title() : i.title(), "بالتاريخ أو بالمسافة أو بهما، أيهما سبق");
        act(Ui.Icon.DONE, "احفظ", true, () -> {
            keep();
            if (i.kind.equals("other") && i.name.isEmpty()) { toast("اكتب اسم البند"); return; }
            if (i.nextAt == 0 && i.nextKm < 0) { toast("اختر تاريخًا" + (way ? " أو اكتب قراءة العداد" : "") + " يحين عندها"); return; }
            Care.save(this, i, null, ok -> { if (!ok) { toast("لم يُحفظ: تعذّرت الكتابة على الشاشة"); return; } to(LIST); load(); });
        });
        act(Ui.Icon.BACK, "إلغاء", false, () -> { to(i.id == 0 ? LIST : ITEM); load(); });
        LinearLayout col = column();
        if (i.kind.equals("other")) field(line(col), "اسم البند", i.name, "مثل: زيت القير", false, 1, s -> i.name = s);
        LinearLayout r = group(col, "الموعد القادم");
        r.addView(date(i.nextAt == 0 ? "اختر التاريخ" : Day.date(i.nextAt), i.nextAt, t -> i.nextAt = t));
        if (i.nextAt > 0) r.addView(choose("بلا تاريخ", false, () -> i.nextAt = 0));
        LinearLayout a = line(col);
        if (way) field(a, "أو عند عداد (" + Odo.unit(this) + ")", nextKm, "اختياري", true, 1, s -> { nextKm = s; i.nextKm = km(s); });
        LinearLayout e = way ? a : line(col);
        if (way) field(e, "ثم كل (" + Odo.unit(this) + ")", everyKm, "من دليل سيارتك", true, 1, s -> { everyKm = s; i.everyKm = km(s); });
        field(e, "ثم كل (شهر)", months, "اختياري", true, 1, s -> { months = s; i.months = (int) Math.min(240, Math.max(0, num(s))); });
        LinearLayout n = line(col);
        field(n, "نبّهني قبله بـ (يوم)", days, "١٤", true, 1, s -> { days = s; double v = num(s); i.soonDays = v < 0 ? 14 : (int) Math.min(365, v); });
        if (way) field(n, "أو قبله بـ (" + Odo.unit(this) + ")", soonKm, "٥٠٠", true, 1, s -> { soonKm = s; double v = km(s); i.soonKm = v < 0 ? 500 : v; });
        if (way && Odo.now(this) < 0) col.addView(words("الموعد بالمسافة يحتاج قراءة العداد: اكتبها من «العداد والسيارة».", 2.7f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.6f); }});
    }

    // ---------------------------------------------------------------- it was done
    private void begin() {
        now = new Care.Did();
        now.at = System.currentTimeMillis();
        now.odo = Odo.now(this);
        odo = now.odo < 0 ? "" : put(Odo.shown(this, now.odo), 0); cost = "";
        to(DONE);
    }
    private void done() {
        final Care.Item i = one;
        final Care.Did x = now;
        frame(i.title(), x.id == 0 ? "أُنجز" : "تعديل السجل");
        act(Ui.Icon.DONE, "احفظ", true, this::keepDone);
        act(Ui.Icon.BACK, "إلغاء", false, () -> { if (x.id == 0 && !x.file.isEmpty()) new File(Care.invoices(this), x.file).delete(); to(ITEM); load(); });
        LinearLayout col = column(), r = group(col, "التاريخ"), a = line(col);
        r.addView(date(Day.date(x.at), x.at, t -> x.at = Math.min(t, System.currentTimeMillis())));
        field(a, "العداد (" + Odo.unit(this) + ")", odo, "اختياري", true, 1, s -> odo = s);
        field(a, "التكلفة (" + Odo.money(this) + ")", cost, "اختياري", true, 1, s -> cost = s);
        field(a, "ملاحظة", x.note, "النوع، الورشة…", false, 1.6f, s -> x.note = s);
        LinearLayout f = group(col, "الفاتورة");
        if (x.file.isEmpty()) f.addView(pill("أرفق صورة أو PDF من الشاشة", false, () -> { keep(); pick(); }));
        else { f.addView(pill("افتحها", false, () -> { keep(); look(x); })); f.addView(choose("بلا فاتورة", false, () -> x.file = "")); }
        if (x.id == 0) col.addView(words(i.months > 0 || i.everyKm > 0 ? "الموعد التالي يُحسب من هذا التاريخ" + (i.everyKm > 0 ? " وهذا العداد" : "") + ": كل " + (i.everyKm > 0 ? Odo.text(this, i.everyKm) : "") + (i.everyKm > 0 && i.months > 0 ? " أو " : "") + (i.months > 0 ? Ui.qty(i.months, "شهر", "شهرين", "أشهر") : "") + "."
                : "لا تكرار لهذا البند: بعد الحفظ اكتب موعده التالي من «موعده».", 2.7f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
    }
    private void keepDone() {
        keep();
        final Care.Item i = one;
        final Care.Did x = now;
        double o = km(odo), before = Odo.now(this);
        boolean typed = o >= 0 && (before < 0 || Math.abs(before - o) >= 1.7), fresh = x.id == 0;
        if (fresh && typed && Care.day(x.at) == Care.day(System.currentTimeMillis())) Odo.read(this, o);
        x.odo = o; x.cost = Math.max(0, num(cost));
        if (fresh) {   // the next is counted from this one; what has no «every» has no next until it is written
            i.nextAt = i.months > 0 ? Care.after(x.at, i.months) : 0;
            i.nextKm = i.everyKm > 0 && o >= 0 ? o + i.everyKm : -1;
        }
        Care.save(this, i, x, ok -> { if (!ok) { toast("لم يُحفظ: تعذّرت الكتابة على الشاشة"); return; } to(ITEM); load(); });
    }

    // ---------------------------------------------------------------- the invoice: a copy of ours, on the screen
    private static final long LARGE = 15_000_000;
    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
        try { startActivityForResult(i, 7); } catch (Exception e) { toast("لا تطبيق ملفات على هذه الشاشة لاختيار الفاتورة"); }
    }
    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != 7 || result != RESULT_OK || data == null || data.getData() == null || now == null) return;
        final Uri from = data.getData();
        final Care.Did x = now;
        final String type = String.valueOf(getContentResolver().getType(from));
        final String name = "f" + System.currentTimeMillis() + (type.contains("pdf") || from.toString().endsWith(".pdf") ? ".pdf" : ".img");
        final File to = new File(Care.invoices(this), name);
        final android.content.ContentResolver r = getContentResolver();
        Store.read(this, d -> {
            to.getParentFile().mkdirs();
            try (InputStream in = r.openInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
                byte[] buf = new byte[65536];
                long all = 0;
                for (int n; (n = in.read(buf)) > 0; ) { all += n; if (all > LARGE) throw new java.io.IOException("large"); out.write(buf, 0, n); }
                return all > 0;
            } catch (Exception e) { to.delete(); return false; }
        }, ok -> { if (Boolean.TRUE.equals(ok)) { x.file = name; if (!isFinishing()) build(); } else toast("لم تُرفق: الملف أكبر من ١٥ م.ب، أو المساحة لا تكفي"); });
    }
    private void look(Care.Did x) {
        final File f = new File(Care.invoices(this), x.file);
        final int most = Math.max(stage.getWidth(), 640);
        Store.read(this, d -> picture(f, most), b -> {
            if (b == null) { toast("تعذّر فتح الفاتورة"); return; }
            ImageView v = new ImageView(this);
            v.setImageBitmap(b);
            v.setAdjustViewBounds(true);
            v.setBackgroundColor(0xffffffff);
            android.widget.ScrollView s = new android.widget.ScrollView(this);
            s.addView(v, new FrameLayout.LayoutParams(-1, -2));
            android.app.Dialog w = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            w.setContentView(s);
            v.setOnClickListener(z -> w.dismiss());
            w.show();
        });
    }
    /** An image no larger than the screen needs, or a PDF's first page. */
    static android.graphics.Bitmap picture(File f, int most) {
        try {
            if (f.getName().endsWith(".pdf")) try (android.os.ParcelFileDescriptor p = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY); android.graphics.pdf.PdfRenderer r = new android.graphics.pdf.PdfRenderer(p); android.graphics.pdf.PdfRenderer.Page g = r.openPage(0)) {
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(most, Math.max(1, most * g.getHeight() / g.getWidth()), android.graphics.Bitmap.Config.ARGB_8888);
                b.eraseColor(0xffffffff);
                g.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                return b;
            }
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
            o.inSampleSize = 1;
            while (o.outWidth / o.inSampleSize > most * 1.6f) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            return android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
        } catch (Exception e) { return null; }
    }
}
