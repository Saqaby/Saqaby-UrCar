package sa.urcar.home;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** «تذكيراتي»: the reminders, those that came due first; a new one, or a change, in one page. */
public class RemindActivity extends PageActivity {
    private Remind.One edit;     // the one being written; null: the list
    private int after;           // minutes from now (kind AT, «بعد مدة»); 0: an hour of the day
    private boolean byWait;
    private EditText in;

    private Remind all() { return PanelService.live == null ? null : PanelService.live.remind; }
    @Override protected void onCreate(Bundle b) { super.onCreate(b); if (Guest.on(this)) finish(); }
    /** In front: no card over it. */
    static boolean open;
    @Override protected void onResume() { super.onResume(); open = true; }
    @Override protected void onPause() { open = false; super.onPause(); }
    @Override public void onBackPressed() { if (edit != null) { edit = null; build(); } else super.onBackPressed(); }
    @Override void build() { if (edit != null) write(); else list(); }

    private void list() {
        final long now = System.currentTimeMillis();
        Remind m = all();
        List<Remind.One> rows = m == null ? new ArrayList<>() : new ArrayList<>(m.all);
        rows.sort((a, b) -> a.due > 0 != b.due > 0 ? (a.due > 0 ? -1 : 1) : Long.compare(a.id, b.id));
        frame("تذكيراتي", "على هذه الشاشة وحدها");
        if (m != null) act(Ui.Icon.EDIT, "تذكير جديد", true, () -> { edit = new Remind.One(); byWait = false; after = 0; build(); });
        if (rows.isEmpty()) {
            TextView t = words(m == null || m.read ? "لا تذكيرات. أضف ما تريد أن تذكرك به السيارة: عند تشغيلها، أو في مكان، أو في وقت." : "لحظة…", 3.6f, th.muted, false);
            t.setGravity(Gravity.CENTER);
            stage.addView(t, new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        LinearLayout col = column();
        for (Remind.One o : rows) {
            LinearLayout card = new LinearLayout(this), w = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(3), px(1.6f), px(2), px(1.6f));
            card.setBackground(ground(o.due > 0));
            w.setOrientation(LinearLayout.VERTICAL);
            w.addView(words(o.text, 3.6f, th.fg, true));
            w.addView(words(Remind.when(o, now), 2.8f, o.due > 0 ? th.sand : th.muted, false));
            card.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
            if (o.due > 0) {
                card.addView(pill("بعد ساعة", false, () -> { m.later(o, System.currentTimeMillis() + 3600_000L); build(); }));
                card.addView(pill("غدًا", false, () -> { m.later(o, System.currentTimeMillis() + 24 * 3600_000L); build(); }));
                card.addView(pill("تم", true, () -> { m.done(o, System.currentTimeMillis()); build(); }));
            } else {
                card.addView(tool(Ui.Icon.EDIT, "عدّل", () -> { edit = o; byWait = false; after = 0; build(); }));
                card.addView(tool(Ui.Icon.TRASH, "احذف", () -> new AlertDialog.Builder(this).setMessage("حذف «" + o.text + "»؟").setPositiveButton("احذف", (d, x) -> { m.delete(o); build(); }).setNegativeButton("لا", null).show()));
            }
            col.addView(card, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.4f); }});
        }
    }
    private View tool(int icon, String name, Runnable r) {
        FrameLayout f = Round.ball(this, icon, th.fg, th.panel2, 9 * u, name, r);
        f.setLayoutParams(new LinearLayout.LayoutParams(px(9), px(9)) {{ setMarginStart(px(1.4f)); }});
        return f;
    }

    // ---------------------------------------------------------------- writing one
    private static final int WAIT = 9;
    private void write() {
        final Remind.One o = edit;
        frame(o.id == 0 ? "تذكير جديد" : "تعديل التذكير", null);
        act(Ui.Icon.DONE, "احفظ", true, this::save);
        act(Ui.Icon.BACK, "إلغاء", false, () -> { edit = null; build(); });
        LinearLayout col = column();
        in = new EditText(this);
        in.setText(o.text);
        in.setSelection(o.text.length());
        in.setHint("بمَ أذكّرك؟");
        in.setSingleLine(true);
        in.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        in.setTypeface(Ui.medium(this));
        in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 4.4f * u);
        in.setTextColor(th.fg);
        in.setHintTextColor(th.muted);
        in.setBackground(ground(true));
        in.setPadding(px(3), px(1.8f), px(3), px(1.8f));
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        col.addView(in, new LinearLayout.LayoutParams(-1, -2));
        int kind = o.kind == Remind.AT && byWait ? WAIT : o.kind;
        LinearLayout k = row(col, "متى؟");
        Object[][] kinds = {{Remind.START, "تشغيل السيارة"}, {Remind.TRIP, "بدء رحلة"}, {Remind.ARRIVE, "الوصول"}, {Remind.LEAVE, "المغادرة"}, {WAIT, "بعد مدة"}, {Remind.AT, "في وقت"}};
        for (Object[] x : kinds) k.addView(pill((String) x[1], (Integer) x[0] == kind, () -> {
            keepText();
            int to = (Integer) x[0];
            byWait = to == WAIT;
            o.kind = byWait ? Remind.AT : to;
            if (byWait) { after = 30; o.every = Remind.ONCE; } else if (to == Remind.AT && o.at < System.currentTimeMillis()) o.at = hour();
            if (to != Remind.AT && o.every == Remind.WEEKLY) o.every = Remind.ONCE;
            build();
        }));
        if (kind == Remind.ARRIVE || kind == Remind.LEAVE) places(col, o);
        else if (kind == WAIT) {
            LinearLayout w = row(col, "المدة");
            for (int n : new int[]{10, 30, 60, 120, 240}) w.addView(pill(n < 60 ? Ui.minutes(n) : Ui.hours(n / 60), after == n, () -> { keepText(); after = n; build(); }));
        } else if (kind == Remind.AT) {
            LinearLayout w = row(col, "الوقت");
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(o.at);
            w.addView(pill(Day.weekday(o.at) + " " + Ui.ar(c.get(Calendar.DAY_OF_MONTH) + "/" + (c.get(Calendar.MONTH) + 1)), false, () -> { keepText(); new android.app.DatePickerDialog(this, (v, y, mo, d) -> { c.set(y, mo, d); o.at = c.getTimeInMillis(); build(); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show(); }));
            w.addView(pill(Day.clockOf(o.at), false, () -> { keepText(); new android.app.TimePickerDialog(this, (v, h, mi) -> { c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, mi); c.set(Calendar.SECOND, 0); o.at = c.getTimeInMillis(); build(); }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show(); }));
        }
        if (kind != WAIT) {
            LinearLayout e = row(col, "التكرار");
            Object[][] ev = kind == Remind.AT ? new Object[][]{{Remind.ONCE, "مرة"}, {Remind.AGAIN, "كل يوم"}, {Remind.WEEKLY, "كل أسبوع"}} : new Object[][]{{Remind.ONCE, "مرة"}, {Remind.AGAIN, "كل مرة"}};
            for (Object[] x : ev) e.addView(pill((String) x[1], o.every == (Integer) x[0], () -> { keepText(); o.every = (Integer) x[0]; build(); }));
        }
        if (kind == Remind.START) col.addView(words("يحين عند إقلاع الشاشة، أو صحوها بعد نوم عشر دقائق. إعادة تشغيل التطبيق وحده لا تُحسب.", 2.7f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
        if (kind == Remind.TRIP) col.addView(words("يحين عند أول حركة بعد وقوف ٢٥ دقيقة أو أكثر، وتظهر بطاقته عند أول وقوف.", 2.7f, th.muted, false), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); }});
    }
    private void places(LinearLayout col, Remind.One o) {
        LinearLayout w = row(col, "المكان");
        List<Object[]> to = new ArrayList<>();
        float[] h = Prefs.spot(this, "home"), j = Prefs.spot(this, "work");
        if (h != null) to.add(new Object[]{"البيت", (double) h[0], (double) h[1]});
        if (j != null) to.add(new Object[]{"العمل", (double) j[0], (double) j[1]});
        for (Object[] p : Smart.places(this)) if (!((String) p[1]).isEmpty() && to.size() < 12) to.add(new Object[]{p[1], p[3], p[4]});
        Parked here = PanelService.live == null ? null : PanelService.live.placeHere();
        boolean known = false;
        for (Object[] p : to) {
            boolean on = o.lat < 90 && Day.km(o.lat, o.lon, (Double) p[1], (Double) p[2]) < .01;
            known |= on;
            w.addView(pill((String) p[0], on, () -> { keepText(); o.place = (String) p[0]; o.lat = (Double) p[1]; o.lon = (Double) p[2]; build(); }));
        }
        if (o.lat < 90 && !known) w.addView(pill(o.place, true, () -> { }));
        if (here != null && !here.old() && !(o.place.equals("هذا المكان") && o.lat < 90)) w.addView(pill("هذا المكان", false, () -> { keepText(); o.place = "هذا المكان"; o.lat = here.lat; o.lon = here.lon; build(); }));
        if (w.getChildCount() == 0) w.addView(words("لا أماكن محفوظة بعد. احفظ البيت من الإعدادات، أو سمِّ مكانًا في «أماكني».", 3, th.muted, false));
    }
    private LinearLayout row(LinearLayout col, String name) {
        col.addView(words(name, 3, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); bottomMargin = px(.8f); }});
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = new LinearLayout(this);
        hs.addView(r);
        col.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }
    private static long hour() { Calendar c = Calendar.getInstance(); c.add(Calendar.HOUR_OF_DAY, 1); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); return c.getTimeInMillis(); }
    private void keepText() { if (in != null) edit.text = in.getText().toString().trim(); }
    private void save() {
        keepText();
        Remind.One o = edit;
        long now = System.currentTimeMillis();
        String no = o.text.isEmpty() ? "اكتب ما تريد أن أذكّرك به" : (o.kind == Remind.ARRIVE || o.kind == Remind.LEAVE) && o.lat > 90 ? "اختر المكان" : o.kind == Remind.AT && !byWait && o.at <= now ? "هذا الوقت مضى" : null;
        Remind m = all();
        if (m == null || !m.read) no = "الخدمة تبدأ الآن، أعد بعد لحظة";
        if (no != null) { android.widget.Toast.makeText(this, no, android.widget.Toast.LENGTH_LONG).show(); return; }
        if (byWait) o.at = now + after * 60_000L;
        m.save(o);
        edit = null;
        build();
    }
}
