package sa.urcar.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A place's name, and its point set exactly: the map slides under a pin that stays in the middle. For one of «أماكني»
 * («index»), or for the home or the work («key»). The place is still known by where the car stops (Smart.move), the way
 * goes to the new point.
 */
public class PinActivity extends FormPage {
    private int index;
    private String key, name = "";
    private double la0, lo0;     // as it was
    private Ground map;
    private TextView moved;

    static Intent of(Context c, int index) { return new Intent(c, PinActivity.class).putExtra("index", index); }
    static Intent of(Context c, String key) { return new Intent(c, PinActivity.class).putExtra("key", key); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (isFinishing()) return;
        index = getIntent().getIntExtra("index", -1);
        key = getIntent().getStringExtra("key");
        la0 = 999;
        if (key != null) { float[] at = Prefs.spot(this, key); if (at != null) { la0 = at[0]; lo0 = at[1]; } }
        else for (Object[] p : Smart.places(this)) if ((Integer) p[0] == index) { name = (String) p[1]; la0 = (Double) p[3]; lo0 = (Double) p[4]; }
        if (la0 > 90) { finish(); return; }
        map = new Ground(this, th, la0, lo0, this::said);
        if (b != null) { name = b.getString("name", name); map.la = b.getDouble("la", la0); map.lo = b.getDouble("lo", lo0); }
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); if (map == null) return; keep(); b.putString("name", name); b.putDouble("la", map.la); b.putDouble("lo", map.lo); }
    @Override protected void onDestroy() { if (map != null) map.tiles.close(); super.onDestroy(); }

    @Override void build() {
        if (map == null) return;
        if (Guest.on(this)) { finish(); return; }
        String who = key == null ? name : key.equals("home") ? "البيت" : "العمل";
        frame(who.isEmpty() ? "مكان بلا اسم" : who, "حرّك الخريطة حتى يصير الدبوس على المكان بالضبط");
        LinearLayout both = new LinearLayout(this);
        both.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int g = px(Ui.youth() ? 2 : 0);
        both.setPadding(g, g, g, 0);
        ScrollView sv = new ScrollView(this);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        sv.addView(side);
        both.addView(sv, new LinearLayout.LayoutParams(0, -1, 1));
        if (key == null) field(line(side), "الاسم", name, "مثل: النادي، بيت الوالد", false, 1, s -> name = s);
        moved = words("", 3, th.muted, false);
        side.addView(moved, new LinearLayout.LayoutParams(-1, -2) {{ topMargin = px(2); bottomMargin = px(1); }});
        PanelService s = PanelService.live;
        final Parked car = s == null ? null : s.placeHere();
        map.car(car);
        if (car != null && !car.old() && !car.wide()) row(side, big("ضعه على السيارة الآن", () -> map.go(car.lat, car.lon)));
        row(side, big("أعده كما كان", () -> map.go(la0, lo0)));
        LinearLayout zoom = new LinearLayout(this);
        zoom.addView(big("قرّب", () -> map.zoom(1)));
        zoom.addView(big("أبعد", () -> map.zoom(-1)), new LinearLayout.LayoutParams(-2, px(9)) {{ setMarginStart(px(1.4f)); }});
        row(side, zoom);
        if (map.getParent() != null) ((android.view.ViewGroup) map.getParent()).removeView(map);
        FrameLayout hold = new FrameLayout(this);
        hold.setBackground(Ui.box(th.panel2, 0, px(Ui.youth() ? 4 : 2.4f)));
        hold.setClipToOutline(true);
        hold.addView(map, new FrameLayout.LayoutParams(-1, -1));
        both.addView(hold, new LinearLayout.LayoutParams(0, -1, 2.1f) {{ setMarginStart(px(2.4f)); }});
        stage.addView(both, new FrameLayout.LayoutParams(-1, -1));
        act(Ui.Icon.DONE, "احفظ", true, this::save);
        said();
    }
    private TextView big(String text, Runnable r) { TextView t = pill(text, false, r); t.setGravity(android.view.Gravity.CENTER); t.setLayoutParams(new LinearLayout.LayoutParams(-2, px(9))); return t; }
    private void row(LinearLayout col, View v) { col.addView(v, new LinearLayout.LayoutParams(-2, px(9)) {{ topMargin = px(1.4f); }}); }
    private void said() {
        if (moved == null) return;
        int m = (int) Math.round(Day.km(la0, lo0, map.la, map.lo) * 1000);
        String t = m < 1 ? "الدبوس على النقطة المحفوظة" : m < 1000 ? "على بعد " + Ui.ar(m) + " م من النقطة المحفوظة" : "على بعد " + Odo.n(m / 1000d, 1) + " كم من النقطة المحفوظة";
        if (map.tiles.cut) t += "\nتعذّر تحميل الخريطة، تحتاج إنترنت";
        if (!t.contentEquals(moved.getText())) moved.setText(t);
    }
    private void save() {
        keep();
        if (key == null) Smart.move(this, index, name, map.la, map.lo);
        else Prefs.of(this).edit().putFloat(key + "_lat", (float) map.la).putFloat(key + "_lon", (float) map.lo).apply();
        toast("حُفظ");
        finish();
    }

    /** The map itself: slides with a finger, nears with two. */
    static final class Ground extends View {
        double la, lo; private double z = 18;
        final Tiles tiles;
        private final double la0, lo0;
        private final Runnable told;
        private final Ui.Theme th;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), sq = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final ScaleGestureDetector pinch;
        private Parked car;
        private float x0, y0; private int finger = -1;

        Ground(Context c, Ui.Theme th, double la, double lo, Runnable told) {
            super(c);
            this.th = th; this.la = la0 = la; this.lo = lo0 = lo; this.told = told;
            tiles = new Tiles(c, () -> { invalidate(); told.run(); });
            setContentDescription("الخريطة");
            pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) { zoom(Math.log(d.getScaleFactor()) / Math.log(2)); return true; }
            });
            if (light(th.bg)) return;
            ColorMatrix m = new ColorMatrix(new float[]{-.8f, 0, 0, 0, 225, 0, -.8f, 0, 0, 225, 0, 0, -.8f, 0, 225, 0, 0, 0, 1, 0}), s = new ColorMatrix();   // by night: dark ground, light writing
            s.setSaturation(.35f);
            m.postConcat(s);
            sq.setColorFilter(new ColorMatrixColorFilter(m));
        }
        private static boolean light(int c) { return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255) > 380; }
        void car(Parked p) { car = p; invalidate(); }
        void go(double a, double o) { la = a; lo = o; invalidate(); told.run(); }
        void zoom(double by) { z = Math.max(12, Math.min(20.5, z + by)); invalidate(); }

        // the web's own squares: the whole world 256 × 2^z wide
        private double wide() { return 256 * Math.pow(2, z); }
        private static double fx(double lo) { return (lo + 180) / 360; }
        private static double fy(double la) { double s = Math.sin(Math.toRadians(la)); return .5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI); }
        private float sx(double lo) { return (float) (getWidth() / 2d + (fx(lo) - fx(this.lo)) * wide()); }
        private float sy(double la) { return (float) (getHeight() / 2d + (fy(la) - fy(this.la)) * wide()); }
        private void slide(float dx, float dy) {
            double x = fx(lo) - dx / wide(), y = Math.max(.05, Math.min(.95, fy(la) - dy / wide()));
            x -= Math.floor(x);
            lo = x * 360 - 180;
            la = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * y))));
            invalidate(); told.run();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); finger = e.getPointerId(0); x0 = e.getX(); y0 = e.getY(); break;
                case MotionEvent.ACTION_POINTER_DOWN: case MotionEvent.ACTION_POINTER_UP: finger = -1; break;   // two fingers near it and do not move it
                case MotionEvent.ACTION_MOVE:
                    if (e.getPointerCount() > 1) break;
                    if (finger != e.getPointerId(0)) { finger = e.getPointerId(0); x0 = e.getX(); y0 = e.getY(); break; }
                    slide(e.getX() - x0, e.getY() - y0); x0 = e.getX(); y0 = e.getY(); break;
                default:
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            float u = PageActivity.unit(getContext()), W = getWidth(), H = getHeight();
            int tz = (int) Math.max(1, Math.min(Tiles.MAX, Math.round(z))), n = 1 << tz;
            double s = 256 * Math.pow(2, z - tz), cx = fx(lo) * n, cy = fy(la) * n;
            int xa = (int) Math.floor(cx - W / 2 / s), xb = (int) Math.floor(cx + W / 2 / s), ya = (int) Math.floor(cy - H / 2 / s), yb = (int) Math.floor(cy + H / 2 / s);
            java.util.Set<String> keys = new java.util.HashSet<>();
            for (int y = ya; y <= yb; y++) for (int x = xa; x <= xb; x++) keys.add(tz + "_" + Math.floorMod(x, n) + "_" + y);
            tiles.looking(keys);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(Ui.alpha(th.muted, .3f));
            for (int y = Math.max(0, ya); y <= Math.min(n - 1, yb); y++) for (int x = xa; x <= xb; x++) {
                RectF r = new RectF((float) (W / 2 + (x - cx) * s), (float) (H / 2 + (y - cy) * s), (float) (W / 2 + (x + 1 - cx) * s), (float) (H / 2 + (y + 1 - cy) * s));
                Bitmap b = tiles.get(tz, Math.floorMod(x, n), y);
                if (b != null) c.drawBitmap(b, null, r, sq); else c.drawRect(r, p);
            }
            float ox = sx(lo0), oy = sy(la0);
            p.setColor(th.sand); p.setStrokeWidth(.5f * u);
            c.drawCircle(ox, oy, 1.6f * u, p);   // where it was
            c.drawLine(ox, oy, W / 2, H / 2, p);
            if (car != null) {
                float x = sx(car.lon), y = sy(car.lat);
                p.setStyle(Paint.Style.FILL);
                float m = car.acc < 0 ? 0 : (float) (car.acc * wide() / (40075016.7 * Math.cos(Math.toRadians(car.lat))));
                p.setColor(0x332F80ED); c.drawCircle(x, y, m, p);
                p.setColor(0xFFFFFFFF); c.drawCircle(x, y, 1.7f * u, p);
                p.setColor(0xFF2F80ED); c.drawCircle(x, y, 1.2f * u, p);
            }
            // the pin: its tip is the point
            float x = W / 2, y = H / 2, r = 3.4f * u;
            Path a = new Path();
            a.moveTo(x, y); a.cubicTo(x - .5f * r, y - r, x - r, y - 1.3f * r, x - r, y - 2.1f * r);
            a.arcTo(new RectF(x - r, y - 3.1f * r, x + r, y - 1.1f * r), 180, 180);
            a.cubicTo(x + r, y - 1.3f * r, x + .5f * r, y - r, x, y); a.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFD93025); c.drawPath(a, p);
            p.setStyle(Paint.Style.STROKE); p.setColor(0xFFFFFFFF); p.setStrokeWidth(.4f * u); c.drawPath(a, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(x, y - 2.1f * r, .38f * r, p);
            // whose map it is: always in sight
            String own = "© OpenStreetMap contributors";
            p.setTypeface(Ui.regular(getContext())); p.setTextSize(2.2f * u); p.setTextAlign(Paint.Align.RIGHT);
            float w = p.measureText(own);
            p.setColor(Ui.alpha(th.bg, .8f)); c.drawRect(W - w - 3.4f * u, H - 3.6f * u, W, H, p);
            p.setColor(th.fg); c.drawText(own, W - 2.2f * u, H - 1.2f * u, p);
        }
    }
}
