package sa.urcar.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The next turn: what the navigation app's notification says of it, made ready to be shown large. Its arrow is the app's
 * own picture, cut to its edges and off its background; ours is drawn only when the app sends none and its words say the
 * way outright. No arrow is better than a wrong one.
 */
final class Turn extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap b;
    private int color;
    Turn(Context c) { super(c); setVisibility(GONE); }
    /** null: gone, with its room. */
    void set(Bitmap icon, int c) {
        if (icon != b || c != color) {
            b = icon; color = c;
            p.setColorFilter(new PorterDuffColorFilter(c, PorterDuff.Mode.SRC_IN));
            invalidate();
        }
        int v = icon == null ? GONE : VISIBLE;
        if (getVisibility() != v) setVisibility(v);
    }
    boolean any() { return b != null; }
    @Override protected void onDraw(Canvas c) { if (b != null) c.drawBitmap(b, null, new RectF(0, 0, getWidth(), getHeight()), p); }

    // ---------------------------------------------------------------- the words
    private static final String MARKS = "[\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069\\u00a0\\s]*";
    private static final Pattern DIST = Pattern.compile("^" + MARKS + "(?:(?:على بعد|بعد|خلال|in)\\s+)?([0-9٠-٩]+(?:[.,٫][0-9٠-٩]+)?" + MARKS
            + "(?:كيلومتر|كم|مترًا|مترا|متر|ميل|قدم|م|km|mi|ft|yd|m))(?![\\p{L}\\p{M}0-9])\\.?" + MARKS, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /**
     * The notification's title, text and sub-text as {how far, what to do, the arrival}. A distance is taken as the
     * turn's only where it opens the title or is the whole of the text: «٥ كم · ١٢ دقيقة» there is what is left of the way.
     */
    static String[] read(String title, String text, String sub) {
        title = digits(title.trim()); text = digits(text.trim()); sub = sub.trim();
        Matcher m = DIST.matcher(title);
        if (m.find()) {
            String rest = title.substring(m.end()).replaceFirst("^[\\s·•|،,:\\-–—]+", "").trim();
            return new String[]{Ui.ar(m.group(1).trim()), rest.isEmpty() ? text : text.isEmpty() || text.contains(rest) ? (text.isEmpty() ? rest : text) : rest + "، " + text, digits(sub)};
        }
        m = DIST.matcher(text);
        if (m.find() && m.end() == text.length()) return new String[]{Ui.ar(m.group(1).trim()), title, digits(sub)};
        return new String[]{"", title.isEmpty() ? text : text.isEmpty() ? title : title + "، " + text, digits(sub)};
    }
    private static String digits(String s) {   // «Ui.ar» would turn the full stops of the words too
        StringBuilder b = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) b.append(ch >= '0' && ch <= '9' ? (char) ('٠' + ch - '0') : ch);
        return b.toString().replaceAll("\\s*[·•]\\s*", "، ");   // a dot beside «٨» reads as a zero: «٨٠ كم»
    }

    static final int NONE = 0, RIGHT = 1, LEFT = 2, BACK = 3, ROUND = 4, ON = 5;
    private static final Pattern SIDE = Pattern.compile("(?:^|[\\s،,])(?:و|ثم )?(?:انعطف|انعطاف|اتجه|انحرف|الزم|التزم|ابق|لف|خذ|اسلك)\\s+(?:(?:قليلا|بحدة|بشدة|الي|الى|على|نحو|جهة|ناحية|اقصى|المخرج|منعطفا|حادا)\\s+){0,3}(?:ال)?(يمين|يسار)(?:ا)?(?![\\p{L}])");
    private static final Pattern SIDE_EN = Pattern.compile("\\b(?:turn|keep|bear|exit|merge)\\s+(?:(?:slight|slightly|sharp|on|to|the)\\s+){0,3}(right|left)\\b");
    /** The way the words say outright, else NONE. The first that is said counts: «انعطف يمينًا ثم يسارًا» is right. */
    static int way(String step) {
        String s = step.toLowerCase(java.util.Locale.ROOT).replaceAll("[\\u064b-\\u0652\\u0640]", "").replaceAll("[أإآ]", "ا");
        if (Pattern.compile("(?:^|\\s)(?:عند|في|ادخل|ادخل الى) الدوار(?!\\p{L})|\\broundabout\\b").matcher(s).find()) return ROUND;
        if (Pattern.compile("(?:استدر|الدوران|دوران|لف|ارجع) (?:الى |لل)?(?:ال)?خلف|\\bu-?turn\\b").matcher(s).find()) return BACK;
        Matcher a = SIDE.matcher(s), e = SIDE_EN.matcher(s);
        if (a.find()) return a.group(1).equals("يمين") ? RIGHT : LEFT;
        if (e.find()) return e.group(1).equals("right") ? RIGHT : LEFT;
        return Pattern.compile("^(?:تابع|استمر|واصل|continue|head straight)(?![\\p{L}])").matcher(s).find() ? ON : NONE;
    }

    // ---------------------------------------------------------------- the picture
    private static final int N = 192;
    /** What the last arrow was made of, for the fault report: «96x96 cut», «96x96», «words», «none». */
    static volatile String made = "";
    private static int[] lastPx;
    private static Bitmap last;
    /** The arrow of this step; the same bitmap again while nothing changed. */
    static synchronized Bitmap arrow(Drawable d, String step) {
        int[] px = d == null ? null : clean(d);
        String from = d == null ? "" : d.getIntrinsicWidth() + "x" + d.getIntrinsicHeight();
        if (px == null) {
            int w = way(step);
            made = (from + (w == NONE ? " none" : " words")).trim();
            if (w == NONE) { lastPx = null; last = null; return null; }
            px = drawn(w);
        } else made = from + (cut ? " cut" : "");
        if (last == null || !java.util.Arrays.equals(px, lastPx)) { lastPx = px; last = Bitmap.createBitmap(px, N, N, Bitmap.Config.ARGB_8888); }
        return last;
    }
    private static boolean cut;
    /** The app's arrow alone, white on nothing and as large as the square lets it; null: nothing to be seen in it. */
    private static int[] clean(Drawable d) {
        cut = false;
        int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight();
        if (w <= 0 || h <= 0) { w = N; h = N; }
        float k = (float) N / Math.max(w, h);
        w = Math.max(1, Math.round(w * k)); h = Math.max(1, Math.round(h * k));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Rect was = new Rect(d.getBounds());
        d.setBounds(0, 0, w, h); d.draw(new Canvas(b)); d.setBounds(was);
        int[] a = new int[w * h];
        b.getPixels(a, 0, w, 0, 0, w, h);
        Rect r = edges(a, w, h);
        if (r == null) return null;
        // a filled ground (a square, a disc) under the arrow: tinted whole it would be a blot. Its colour is the commonest
        // of what is filled; the arrow is what differs from it
        int[] count = new int[4096];
        int full = 0, most = 0;
        for (int c : a) if (Color.alpha(c) > 200) { full++; int i = bin(c); if (++count[i] > count[most]) most = i; }
        if (full > .62f * r.width() * r.height()) {
            long rr = 0, gg = 0, bb = 0; int n = 0;
            for (int c : a) if (Color.alpha(c) > 200 && bin(c) == most) { rr += Color.red(c); gg += Color.green(c); bb += Color.blue(c); n++; }
            int gr = (int) (rr / n), gn = (int) (gg / n), bl = (int) (bb / n), ink = 0;
            int[] o = new int[a.length];
            for (int i = 0; i < a.length; i++) {
                int c = a[i];
                if (Color.alpha(c) < 200) continue;   // the ground's own soft edge
                int far = Math.max(Math.abs(Color.red(c) - gr), Math.max(Math.abs(Color.green(c) - gn), Math.abs(Color.blue(c) - bl)));
                int al = Math.max(0, Math.min(255, (far - 24) * 3));
                o[i] = al << 24 | 0xffffff;
                if (al > 128) ink++;
            }
            if (ink > .03f * full) { a = o; cut = true; r = edges(a, w, h); if (r == null) return null; }
        }
        int side = Math.max(r.width(), r.height());
        Bitmap in = Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888), out = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        float z = (float) N / side, x = (N - r.width() * z) / 2, y = (N - r.height() * z) / 2;
        new Canvas(out).drawBitmap(in, r, new RectF(x, y, x + r.width() * z, y + r.height() * z), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[N * N];
        out.getPixels(px, 0, N, 0, 0, N, N);
        return px;
    }
    private static int bin(int c) { return Color.red(c) >> 4 << 8 | Color.green(c) >> 4 << 4 | Color.blue(c) >> 4; }
    private static Rect edges(int[] a, int w, int h) {
        int l = w, t = h, r = -1, b = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (Color.alpha(a[y * w + x]) > 40) {
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; b = y;
        }
        return r - l < 4 && b - t < 4 ? null : new Rect(l, t, r + 1, b + 1);
    }

    /** Our own arrow, for an app that sends words only. */
    private static int[] drawn(int way) {
        Bitmap b = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (way == LEFT) c.scale(-1, 1, N / 2f, 0);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(0xffffffff);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(28); q.setStrokeJoin(Paint.Join.ROUND); q.setStrokeCap(Paint.Cap.BUTT);
        Path l = new Path(), head = new Path();
        if (way == RIGHT || way == LEFT) {
            l.moveTo(48, 188); l.lineTo(48, 104); l.quadTo(48, 66, 86, 66); l.lineTo(126, 66);
            head.moveTo(122, 14); head.lineTo(186, 66); head.lineTo(122, 118);
        } else if (way == BACK) {   // to the left, as the traffic keeps to the right
            l.moveTo(146, 188); l.lineTo(146, 76); l.arcTo(new RectF(52, 22, 146, 116), 0, -180); l.lineTo(52, 120);
            head.moveTo(2, 116); head.lineTo(52, 180); head.lineTo(102, 116);
        } else if (way == ROUND) {
            c.drawCircle(96, 74, 56, q);
            l.moveTo(96, 190); l.lineTo(96, 130);
        } else {
            l.moveTo(96, 188); l.lineTo(96, 76);
            head.moveTo(38, 80); head.lineTo(96, 8); head.lineTo(154, 80);
        }
        c.drawPath(l, q);
        head.close();
        q.setStyle(Paint.Style.FILL);
        c.drawPath(head, q);   // a roundabout has none: the words say which exit
        int[] px = new int[N * N];
        b.getPixels(px, 0, N, 0, 0, N, N);
        return px;
    }
}
