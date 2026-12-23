package sa.urcar.home;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «مرحبًا بك في الخبر» over whatever app is in front (YouTube, the navigation …), when the home screen is not:
 * the same card as on the home screen, in a window of its own («العرض فوق التطبيقات», the permission the strip
 * uses). It takes no touch, so the app under it goes on working; it comes in, stays four seconds and fades away.
 */
final class CityCard {
    private CityCard() {}

    /** The card itself, the same on the home screen and over an app: the greeting, a rule with a star in it, the city's name in ruq'a. */
    static View view(Context c, String city, boolean day) {
        Ui.Theme th = new Ui.Theme(day).on(Ui.CLOCK);
        android.graphics.Typeface letter = Ui.youth() ? Ui.display(c) : Ui.ruqaa(c);
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        float u = Math.min(m.heightPixels / 720f, m.widthPixels / 1280f);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setMinimumWidth(Math.round(600 * u));
        card.setPadding(Math.round(84 * u), Math.round(38 * u), Math.round(84 * u), Math.round(22 * u));
        card.setBackground(Ui.blocks() ? Ui.card(th, 36 * u, true) : Ui.box(th.panel, th.sand, 36 * u, 2));
        TextView a = Ui.text(c, 46 * u, letter, th.fg);
        a.setIncludeFontPadding(true);
        a.setText("مرحبًا بك في");
        TextView b = Ui.text(c, 138 * u, letter, th.sand);
        b.setIncludeFontPadding(true);   // ruq'a climbs and falls more than the font's plain lines
        b.setText(city);
        float room = m.widthPixels * .8f - 168 * u, w = b.getPaint().measureText(city);
        if (w > room) b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 138 * u * room / w);
        card.addView(a, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Math.round(300 * u), Math.round(26 * u));
        rl.topMargin = Math.round(8 * u);
        card.addView(new Rule(c, th.sand), rl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        bl.topMargin = Math.round(16 * u);
        card.addView(b, bl);
        return card;
    }
    /** A line that fades to its ends, an eight-pointed star in its middle. */
    static final class Rule extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int color;
        Rule(Context c, int color) { super(c); this.color = color; }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), x = w / 2, y = getHeight() / 2f, r = getHeight() * .34f;
            p.setShader(new android.graphics.LinearGradient(0, 0, w, 0, new int[]{Ui.alpha(color, 0), color, color, Ui.alpha(color, 0)}, new float[]{0, .4f, .6f, 1}, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRect(0, y - 1, x - r * 2.2f, y + 1, p);
            cv.drawRect(x + r * 2.2f, y - 1, w, y + 1, p);
            p.setShader(null);
            p.setColor(color);
            for (int i = 0; i < 2; i++) { cv.save(); cv.rotate(i * 45, x, y); cv.drawRect(x - r * .8f, y - r * .8f, x + r * .8f, y + r * .8f, p); cv.restore(); }
        }
    }

    private static long until;
    static boolean up() { return System.currentTimeMillis() < until; }
    /** False when Android does not allow it (no permission): the welcome then waits for the home screen. */
    static boolean show(Context c, String city, boolean day) {
        if (!android.provider.Settings.canDrawOverlays(c)) return false;
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        View card = view(c, city, day);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.CENTER;
        try { wm.addView(card, lp); } catch (Exception e) { return false; }
        until = System.currentTimeMillis() + 7000;
        card.setAlpha(0f); card.setScaleX(.85f); card.setScaleY(.85f);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f)).start();
        card.postDelayed(() -> card.animate().alpha(0f).translationY(-40).setDuration(900)
                .withEndAction(() -> remove(wm, card)).start(), 4700);
        card.postDelayed(() -> remove(wm, card), 7000);   // whatever happens to the animation, gone
        return true;
    }
    private static void remove(WindowManager wm, View v) {
        if (v.isAttachedToWindow()) try { wm.removeView(v); } catch (Exception ignored) { }
    }
}
