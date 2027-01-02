package sa.urcar.home;

import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A page that is also written on: its fields keep what is typed when the page builds itself again. */
abstract class FormPage extends PageActivity {
    private final List<Runnable> typed = new ArrayList<>();
    void keep() { for (Runnable r : typed) r.run(); }
    @Override void frame(String title, String sub) { typed.clear(); super.frame(title, sub); }
    @Override protected void onPause() { keep(); super.onPause(); }

    /** What the owner has in the car is not a guest's. */
    @Override protected void onCreate(android.os.Bundle b) { super.onCreate(b); if (Guest.on(this)) finish(); }

    LinearLayout group(LinearLayout col, String name) {
        if (!name.isEmpty()) col.addView(words(name, 3, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); bottomMargin = px(.8f); }});
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        hs.addView(r);
        col.addView(hs, new LinearLayout.LayoutParams(-1, -2) {{ if (name.isEmpty()) topMargin = px(1.4f); }});
        return r;
    }
    /** Fields side by side, each with its name over it. */
    LinearLayout line(LinearLayout col) {
        LinearLayout l = new LinearLayout(this);
        col.addView(l, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(1.6f); }});
        return l;
    }
    EditText field(LinearLayout line, String name, String value, String hint, boolean number, float weight, Consumer<String> keep) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(2.4f), px(1.2f), px(2.4f), px(1.2f));
        box.setBackground(ground(false));
        box.addView(words(name, 2.6f, th.sand, true));
        EditText in = new EditText(this);
        in.setText(value);
        in.setHint(hint);
        in.setSingleLine(true);
        in.setTypeface(Ui.medium(this));
        in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 3.8f * u);
        in.setTextColor(th.fg);
        in.setHintTextColor(Ui.alpha(th.muted, .7f));
        in.setBackground(null);
        in.setPadding(0, px(.4f), 0, px(.4f));
        in.setMinHeight(px(6.4f));
        in.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(number ? 12 : 80)});
        if (number) { in.setKeyListener(DigitsKeyListener.getInstance("0123456789٠١٢٣٤٥٦٧٨٩.٫,")); in.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL); }
        in.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        in.setContentDescription(name);
        box.addView(in, new LinearLayout.LayoutParams(-1, -2));
        box.setOnClickListener(v -> { in.requestFocus(); ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(in, 0); });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, weight);
        if (line.getChildCount() > 0) l.setMarginStart(px(1.4f));
        line.addView(box, l);
        typed.add(() -> keep.accept(in.getText().toString().trim()));
        return in;
    }
    /** What was typed, in either digits; -1: nothing, or no number. */
    static double num(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) { if (ch >= '٠' && ch <= '٩') b.append((char) ('0' + ch - '٠')); else if (ch == '٫' || ch == ',') b.append('.'); else if (ch != '٬' && ch != ' ') b.append(ch); }
        try { double v = Double.parseDouble(b.toString()); return v >= 0 && v < 1e8 ? v : -1; } catch (Exception e) { return -1; }
    }
    /** For a field: «12.5», or "" for what is not known. */
    static String put(double v, int digits) {
        if (v < 0 || (v == 0 && digits > 0)) return "";
        String s = String.format(java.util.Locale.US, "%." + digits + "f", v);
        return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }
    /** A day, chosen from the calendar. */
    TextView date(String text, long at, Consumer<Long> set) {
        return pill(text, false, () -> {
            keep();
            java.util.Calendar c = java.util.Calendar.getInstance();
            if (at > 0) c.setTimeInMillis(at);
            new android.app.DatePickerDialog(this, (v, y, m, d) -> { c.set(y, m, d); set.accept(c.getTimeInMillis()); build(); }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });
    }
    /** A pill that changes the form. */
    TextView choose(String text, boolean on, Runnable r) { return pill(text, on, () -> { keep(); r.run(); build(); }); }

    View tool(int icon, String name, Runnable r) {
        FrameLayout f = Round.ball(this, icon, th.fg, th.panel2, 9 * u, name, r);
        f.setLayoutParams(new LinearLayout.LayoutParams(px(9), px(9)) {{ setMarginStart(px(1.4f)); }});
        return f;
    }
    /** A number that stands out, what it is over it and a word under it. */
    LinearLayout figure(String name, String value, String under) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(px(2.4f), px(1.2f), px(1.6f), px(1.2f));
        b.setBackground(ground(false));
        TextView n = words(name, 2.6f, th.muted, false), v = Ui.text(this, 4.6f * u, Ui.display(this), th.fg), w = words(under, 2.4f, th.muted, false);
        v.setText(value);
        v.setSingleLine(false);   // one line that scrolls does not shrink
        v.setMaxLines(1);
        v.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1, px(2.6f)), Math.max(2, px(4.6f)), 1, android.util.TypedValue.COMPLEX_UNIT_PX);
        n.setSingleLine(true); w.setSingleLine(true);
        w.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.addView(n);
        b.addView(v, new LinearLayout.LayoutParams(-1, px(6.6f)));
        if (!under.isEmpty()) b.addView(w);
        return b;
    }
    /** So many across, each row as high as its highest. */
    void grid(LinearLayout col, int across, List<? extends View> all) {
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % across == 0) col.addView(row = new LinearLayout(this), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1.2f); }});
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            if (i % across > 0) l.setMarginStart(px(1.2f));
            row.addView(all.get(i), l);
        }
        for (int i = all.size(); i % across != 0; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1) {{ setMarginStart(px(1.2f)); }});
    }
    /** Two columns that slide by themselves: the right one first. */
    LinearLayout[] halves(float right, float left) {
        LinearLayout both = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout[] out = new LinearLayout[2];
        int g = px(Ui.youth() ? 2 : 0);
        for (int i = 0; i < 2; i++) {
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.setClipToPadding(false);
            sv.setPadding(0, g, 0, 0);
            out[i] = new LinearLayout(this);
            out[i].setOrientation(LinearLayout.VERTICAL);
            sv.addView(out[i]);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, i == 0 ? right : left);
            if (i == 1) l.setMarginStart(px(2.4f));
            both.addView(sv, l);
        }
        both.setPadding(g, 0, g, 0);
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
        return out;
    }
    void nothing(String s) {
        TextView t = words(s, 3.6f, th.muted, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(12), 0, px(12), 0);
        stage.addView(t, new FrameLayout.LayoutParams(-1, -1));
    }
    void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }
    void sure(String what, String yes, Runnable r) { new android.app.AlertDialog.Builder(this).setMessage(what).setPositiveButton(yes, (d, w) -> r.run()).setNegativeButton("لا", null).show(); }
}
