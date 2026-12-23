package sa.urcar.home;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «خدماتي»: the one door to what is not on the home screen, in groups; only what is there, and for a guest only what is a guest's. */
public class HubActivity extends PageActivity {
    private static final class One {
        final int icon; final String name, line; final Class<?> page; final boolean guest;
        One(int icon, String name, String line, Class<?> page, boolean guest) { this.icon = icon; this.name = name; this.line = line; this.page = page; this.guest = guest; }
    }
    /** The way in for the driver at any speed; the pages behind it keep themselves shut while driving. */
    @Override boolean asksReading() { return false; }
    @Override void build() {
        boolean guest = Guest.on(this);
        frame("خدماتي", guest ? "وضع الضيف يعمل" : "رحلاتك وخصوصيتك وصحة الشاشة");
        Object[][] groups = {
                {"رحلاتي", new One(Ui.Icon.STAR, "أماكني", "ما تقف عنده كثيرًا", PlacesActivity.class, false)},
                {"الخصوصية", new One(Ui.Icon.LOCK, "وضع الضيف", guest ? "يعمل، اضغط لإنهائه" : "للورشة وصف السيارات", GuestActivity.class, true)},
                {"النظام والدعم", new One(Ui.Icon.PULSE, "التشخيص", "ما يعمل وما لا يعمل", DiagActivity.class, true),
                        new One(Ui.Icon.WHY, "لماذا حدث هذا؟", "قرارات التطبيق وأسبابها", WhyActivity.class, false),
                        new One(Ui.Icon.SHOW, "العرض التجريبي", "جرّب المزايا وأنت واقف", DemoActivity.class, false)}};
        LinearLayout list = column();
        int n = 0;
        for (Object[] g : groups) {
            LinearLayout row = new LinearLayout(this);
            int in = 0;
            for (int i = 1; i < g.length; i++) {
                One o = (One) g[i];
                if (guest && !o.guest) continue;
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
                if (in++ > 0) l.setMarginStart(px(1.6f));
                row.addView(tile(o, n++), l);
            }
            if (in == 0) continue;
            for (; in < 3; in++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1) {{ setMarginStart(px(1.6f)); }});
            list.addView(words((String) g[0], 3.2f, th.sand, true), new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = px(1); }});
            list.addView(row, new LinearLayout.LayoutParams(-1, px(16)) {{ bottomMargin = px(2.2f); }});
        }
    }
    private View tile(One o, int i) {
        LinearLayout t = new LinearLayout(this), w = new LinearLayout(this);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(2.4f), 0, px(2.4f), 0);
        t.setBackground(ground(false));
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.youth() ? Ui.box(Round.hue(th, i), 0, px(6)) : Ui.box(Ui.alpha(th.sand, .16f), 0, px(2)));
        b.addView(new Ui.Icon(this, o.icon, Ui.youth() ? Round.hueInk(th) : th.sand), new FrameLayout.LayoutParams(px(6), px(6), Gravity.CENTER));
        t.addView(b, new LinearLayout.LayoutParams(px(10.4f), px(10.4f)));
        w.setOrientation(LinearLayout.VERTICAL);
        TextView a = Ui.text(this, 3.6f * u, Ui.medium(this), th.fg), s = Ui.text(this, 2.6f * u, Ui.regular(this), th.muted);
        a.setText(o.name); s.setText(o.line);
        for (TextView x : new TextView[]{a, s}) { x.setEllipsize(android.text.TextUtils.TruncateAt.END); w.addView(x, new LinearLayout.LayoutParams(-1, -2)); }
        t.addView(w, new LinearLayout.LayoutParams(0, -2, 1) {{ setMarginStart(px(2.2f)); }});
        t.setContentDescription(o.name);
        t.setOnClickListener(v -> startActivity(new Intent(this, o.page)));
        return t;
    }
}
