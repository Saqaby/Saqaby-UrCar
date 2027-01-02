package sa.urcar.home;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

/** «التطبيقات»: every app that can be opened, alphabetically, six to a row. */
public class AppsActivity extends Activity {
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { Hush.touch(e); return super.dispatchTouchEvent(e); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.Theme th = new Ui.Theme(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(40, 24, 40, 24);
        LinearLayout top = new LinearLayout(this);
        TextView title = Ui.text(this, 34, Ui.medium(this), th.fg);
        final String pick = getIntent().getStringExtra("pick");   // «bt_app» or «radio_app»: choose, do not open
        title.setText(pick == null ? "التطبيقات" : pick.equals("bt_app") ? "اختر تطبيق البلوتوث" : "اختر تطبيق الراديو");
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView back = Ui.text(this, 24, Ui.medium(this), th.fg);
        back.setText("رجوع");
        back.setPadding(28, 16, 28, 16);
        back.setBackground(Ui.box(th.panel, th.line, 14));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        root.addView(top);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(6);
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(apps, (x, y) -> x.loadLabel(pm).toString().compareTo(y.loadLabel(pm).toString()));
        if (pick == null) {   // the first: what is ours and not on the home screen
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(8, 20, 8, 18);
            cell.setBackground(Ui.box(th.panel, th.sand, 20));
            cell.addView(new Ui.Icon(this, Ui.Icon.GRID, th.sand), new LinearLayout.LayoutParams(84, 84));
            TextView label = Ui.text(this, 19, Ui.medium(this), th.fg);
            label.setText("خدماتي");
            label.setGravity(Gravity.CENTER);
            cell.addView(label, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 10; }});
            cell.setContentDescription("خدماتي");
            cell.setOnClickListener(v -> { startActivity(new Intent(this, HubActivity.class)); finish(); });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.setMargins(7, 7, 7, 7);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(cell, lp);
        }
        for (ResolveInfo ri : apps) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(8, 20, 8, 18);
            cell.setBackground(Ui.box(th.panel, th.line, 20));
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(ri.loadIcon(pm));
            cell.addView(icon, new LinearLayout.LayoutParams(84, 84));
            TextView label = Ui.text(this, 19, Ui.regular(this), th.fg);
            label.setText(ri.loadLabel(pm));
            label.setGravity(Gravity.CENTER);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cell.addView(label, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = 10; }});
            final String pkg = ri.activityInfo.packageName, cls = ri.activityInfo.name;
            cell.setOnClickListener(v -> {
                if (pick != null) { Prefs.put(this, pick, pkg); finish(); return; }   // chosen as the screen's Bluetooth or radio app
                PanelService.front = pkg;
                startActivity(new Intent(Intent.ACTION_MAIN).setClassName(pkg, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.setMargins(7, 7, 7, 7);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(cell, lp);
        }
        if (Ui.youth()) { round(grid, title.getText().toString()); return; }
        ScrollView sv = new ScrollView(this);
        sv.addView(grid);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.topMargin = 16;
        root.addView(sv, lp);
        setContentView(root);
    }

    /** «العصري»: the same apps as round signs in a honeycomb, the dock at the foot. */
    private void round(GridLayout from, String title) {
        Ui.Theme th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        Round.Page page = new Round.Page(this, th, this::finish);
        float u = page.u;
        Round.Honey honey = new Round.Honey(this, Math.round(23 * u), Math.round(23.5f * u));
        while (from.getChildCount() > 0) {
            LinearLayout cell = (LinearLayout) from.getChildAt(0);
            from.removeViewAt(0);
            View icon = cell.getChildAt(0);
            if (icon instanceof Ui.Icon) ((Ui.Icon) icon).set(Ui.Icon.GRID, th.fg);   // the page is by day too
            TextView label = (TextView) cell.getChildAt(1);
            cell.removeAllViews();
            cell.setBackground(null);
            cell.setPadding(0, 0, 0, 0);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            android.widget.FrameLayout ball = new android.widget.FrameLayout(this);
            int i = honey.getChildCount();
            ball.setBackground(Ui.box(Ui.vivid() ? Ui.mix(th.panel, Round.hue(th, i), th.day ? .35f : .4f) : Ui.mix(th.panel, th.sand, .16f), 0, 20 * u));
            int s = Math.round(16 * u), k = Math.round(9.4f * u);
            ball.addView(icon, new android.widget.FrameLayout.LayoutParams(k, k, Gravity.CENTER));
            cell.addView(ball, new LinearLayout.LayoutParams(s, s));
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 2.7f * u);
            label.setTextColor(th.fg);
            cell.addView(label, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Math.round(.8f * u); }});
            honey.addView(cell, new android.view.ViewGroup.LayoutParams(-2, -2));
        }
        ScrollView sv = new ScrollView(this);
        sv.setPadding(Math.round(2 * u), Math.round(3 * u), Math.round(2 * u), 0);
        sv.setClipToPadding(false);
        sv.addView(honey);
        page.stage.addView(sv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        TextView[] say = page.say(th);
        say[0].setText(title);
        say[1].setText(Ui.ar(honey.getChildCount()) + (honey.getChildCount() >= 3 && honey.getChildCount() <= 10 ? " تطبيقات" : " تطبيقًا"));
        setContentView(page);
    }
}
