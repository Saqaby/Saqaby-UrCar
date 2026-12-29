package sa.urcar.home;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * While the riding dhikr, the travel du'a or the du'a for entering the home is heard: its words on a large card over
 * the screen (the owner), in the letter of the mushaf, as large as they fit. It leaves with the voice; a touch
 * stops both at once (Hush). On one of the app's own pages it lies in that page; over another app in a window of its
 * own, when Android allows it («العرض فوق التطبيقات»).
 */
final class DuaCard {
    private DuaCard() {}
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static View now, dua;   // dua: the card up is a du'a's, not a reminder's

    /** The words of each, {title, words, source}, from duas.json: riding, travel, home, leave. */
    static java.util.Map<String, String[]> texts(Context c) {
        java.util.Map<String, String[]> out = new java.util.HashMap<>();
        try (java.io.InputStream in = c.getAssets().open("duas.json")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            org.json.JSONObject j = new org.json.JSONObject(b.toString("UTF-8"));
            for (String k : new String[]{"riding", "travel", "home", "leave"}) {
                org.json.JSONObject d = j.optJSONObject(k);
                if (d != null) out.put(k, new String[]{d.getString("title"), d.getString("text"), d.getString("src")});
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** d: {title, words, source}. */
    static View view(Context c, String[] d, boolean day) {
        Ui.Theme th = new Ui.Theme(day).on(Ui.PRAYER);
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        float u = Math.min(m.heightPixels / 720f, m.widthPixels / 1280f);
        int w = Math.round(m.widthPixels * .88f), side = Math.round(64 * u), top = Math.round(26 * u);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setPadding(side, top, side, top);
        if (Ui.blocks()) {   // the block's colours without its shape: nothing runs behind the letters
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, Ui.block(th));
            g.setCornerRadius(54 * u);
            g.setStroke(Math.round(4 * u), th.sand);
            card.setBackground(g);
        } else card.setBackground(Ui.box(th.panel, th.sand, 36 * u, 2));
        TextView a = Ui.text(c, 44 * u, Ui.ruqaa(c), th.sand);
        a.setIncludeFontPadding(true);
        a.setText(d[0]);
        card.addView(a, new LinearLayout.LayoutParams(-2, -2));
        card.addView(new CityCard.Rule(c, th.sand), new LinearLayout.LayoutParams(Math.round(300 * u), Math.round(24 * u)));
        // the largest letter whose lines all fit
        Typeface letter = Ui.quran(c);
        String words = d[1].replace("بِاللَّهِ، اللَّهُمَّ", "بِاللَّهِ\nاللَّهُمَّ").replace("بِسْمِ ", "بِسْمِ\u00a0").replace("فِي ", "فِي\u00a0");   // not parted from what follows by a line's end
        int room = w - 2 * side, tall = Math.round(m.heightPixels * .86f - 2 * top - 150 * u);
        float size = 76 * u;
        while (size > 24 * u && lines(words, letter, size, room) > tall) size -= 2 * u;
        TextView t = Ui.text(c, size, letter, th.fg);
        t.setSingleLine(false);
        t.setIncludeFontPadding(true);
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setText(words);
        card.addView(t, new LinearLayout.LayoutParams(room, -2));
        TextView s = Ui.text(c, 23 * u, Ui.regular(c), th.muted);
        s.setText(d[2]);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = Math.round(8 * u);
        card.addView(s, sl);
        return card;
    }
    private static int lines(String s, Typeface tf, float px, int w) {
        TextPaint p = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        p.setTypeface(tf);
        p.setTextSize(px);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, w).setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).build().getHeight();
    }

    /** host: the app's own page in front, or null (over another app). most: gone after so long even if the voice goes on; 0: with the voice. */
    static boolean show(Context c, String[] d, boolean day, ViewGroup host, long most) {
        View card = view(host != null ? host.getContext() : c, d, day);
        card.setOnClickListener(v -> drop());
        // over another app a touch beside it closes it too; an own page tells of its touches itself
        boolean up = place(c, card, host, most, Math.round(c.getResources().getDisplayMetrics().widthPixels * .88f), host == null);
        if (up) dua = card;
        return up;
    }
    /** A card in the middle of the screen, in place of the one that is up. outside: a touch anywhere but on it takes it away at once (and still reaches what is there). */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    static boolean place(Context c, View it, ViewGroup host, long most, int w, boolean outside) {
        drop();
        View card = it;
        if (outside && host != null) {
            FrameLayout all = new FrameLayout(host.getContext());
            all.addView(it, new FrameLayout.LayoutParams(w, -2, Gravity.CENTER));
            all.setOnTouchListener((v, e) -> { if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) H.post(() -> { if (now == v) drop(); }); return false; });
            it.setClickable(true);   // the card's own ground is not outside it
            card = all;
        } else if (outside) it.setOnTouchListener((v, e) -> { if (e.getActionMasked() == android.view.MotionEvent.ACTION_OUTSIDE) drop(); return false; });
        try {
            if (host != null) {
                card.setElevation(30);
                host.addView(card, outside ? new FrameLayout.LayoutParams(-1, -1) : new FrameLayout.LayoutParams(w, -2, Gravity.CENTER));
            } else {
                if (!android.provider.Settings.canDrawOverlays(c)) return false;
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | (outside ? WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH : 0), PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.CENTER;
                ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).addView(card, lp);
            }
        } catch (Exception e) { return false; }
        now = card;
        card.setAlpha(0f); card.setScaleX(.92f); card.setScaleY(.92f);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(500).start();
        final View up = card;
        H.postDelayed(() -> leave(up), most > 0 ? most : 180_000);   // the voice's end takes it away; this only if that never comes
        return true;
    }
    /** The voice ended: a moment to finish reading, then gone. */
    static void end() { View card = now; if (card != null) H.postDelayed(() -> leave(card), 2500); }
    /** Fades away; only the card meant, not one that came after it. */
    private static void leave(View card) {
        if (now != card) return;
        card.animate().alpha(0f).setDuration(600).start();
        H.postDelayed(() -> { if (now == card) drop(); }, 650);   // whatever happens to the animation, gone
    }
    static void drop() {
        View card = now;
        now = dua = null;
        if (card == null) return;
        card.animate().cancel();
        if (card.getParent() instanceof ViewGroup) ((ViewGroup) card.getParent()).removeView(card);
        else if (card.getParent() != null) try { ((WindowManager) card.getContext().getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(card); } catch (Exception ignored) { }
    }
    static boolean up() { return now != null; }
    static boolean dua() { return now != null && now == dua; }
    /** Touched: gone, once the card itself has taken that touch, so that it presses nothing under it. */
    static void close() { View card = now; if (card != null && card == dua) H.postDelayed(() -> { if (now == card) drop(); }, 120); }
}
