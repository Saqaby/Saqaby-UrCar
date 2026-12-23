package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/** Colours, fonts (IBM Plex Sans Arabic, OFL), Arabic digits and the drawn icons. */
final class Ui {
    private Ui() {}

    /** The weather's icon for a WMO code (Open-Meteo), the moon for a clear night. */
    static int wxIcon(int code, boolean night) {
        if (code <= 2) return night ? Icon.MOON : Icon.SUN;
        if (code == 45 || code == 48) return Icon.FOG;
        if (code >= 95) return Icon.STORM;
        if (code >= 51) return Icon.RAIN;
        return Icon.CLOUD;
    }

    /** The design chosen in the settings: "classic", or "youth" (another structure, letter and curves). Any colours go with either. */
    static volatile String style = "classic";
    /** The colours chosen after it: "gold" (the first), "silver", "copper", "burgundy", "green", "blue" or "vivid" (a colour for each card). */
    static volatile String palette = "gold";
    static void palette(Context c) {
        String p = Prefs.of(c).getString("palette", "gold");
        style = Prefs.of(c).getString("style", p.equals("youth") ? "youth" : "classic");   // v144-145: one choice held both
        if (p.equals("youth")) p = "vivid";
        palette = p.equals("azure") || p.equals("steel") ? "silver" : p.equals("emerald") ? "green" : p;   // earlier names
    }

    /** «العصري»: the wheel and its wings (Cockpit), a round heavy letter, larger curves. */
    static boolean youth() { return style.equals("youth"); }
    /** «الزاهي»: each card a block of its own colour, no hairlines. */
    static boolean vivid() { return palette.equals("vivid"); }
    /** The cards are coloured blocks: by the colours chosen, or by the design (in tones of the one accent). */
    static boolean blocks() { return youth() || vivid(); }
    /** The cards that can be such blocks. */
    static final int SPEED = 1, CLOCK = 2, PRAYER = 3, QUOTE = 4, OVER = 5, SOUND = 6;
    /** Each of them: {top, foot, accent} by night, then by day. By night deep, so as not to dazzle; by day bright. */
    private static final int[][] BLOCKS = {null,
            {0xff2536d6, 0xff141c86, 0xffc8ff2e, 0xff4a63ff, 0xff2438e6, 0xffd8ff5a},    // cobalt and lime
            {0xffa81d62, 0xff6a0f42, 0xffffd84a, 0xffee3f7e, 0xffc81f5f, 0xfffff07a},    // raspberry and yellow
            {0xff00776b, 0xff00463f, 0xffffd84a, 0xff009484, 0xff00766a, 0xfffff07a},    // teal and yellow
            {0xff5a27b8, 0xff331271, 0xffffa63d, 0xffffdf4d, 0xffffc928, 0xff5b1fb8},   // violet and orange; by day yellow and violet
            {0xffd81733, 0xff8c0a24, 0xffffffff, 0xfff5283f, 0xffc4122c, 0xffffffff},   // over the limit: the speed's whole card turns red
            {0xffbe4a1c, 0xff74260c, 0xffffd84a, 0xffe2561c, 0xffbc3c0e, 0xfffff07a}};   // orange and yellow
    static final int YLINE_NIGHT = 0xff37336f, YLINE_DAY = 0xffd6dbfa;
    /** A block's two colours, top and foot. */
    static int[] block(Theme t) { return new int[]{t.top, t.foot}; }
    /** The speed's blocks from the first (0) to the last (1). */
    static int heat(Theme t, float at) {
        if (t.slot == OVER) return 0xffffffff;
        if (!vivid()) return mix(t.sand, 0xffffffff, at * .45f);
        return at < .5f ? mix(t.sand, 0xffffdc45, at * 2) : mix(0xffffdc45, 0xffff6f9f, at * 2 - 1);
    }
    /** The signs' tiles in «الزاهي»: the six destinations, the four buttons, then the radio, the khatma, the library. */
    private static final int[] TILES = {0xffff6b5e, 0xff43b9ff, 0xff2fe3a4, 0xffffa63d, 0xffffdc45, 0xffc8ff2e,
            0xffff4a4a, 0xff3f8cff, 0xffa77bff, 0xffff79c0, 0xff43b9ff, 0xff2fe3a4, 0xffffa63d};
    static final int TILE_INK = 0xff15112e;
    /** A destination's ground and its sign: its own colour, or the accent (whole on the navigation, a breath of it on the rest). */
    static int tile(int i, Theme t) { return vivid() ? t.day ? TILES[i] : mix(TILES[i], 0xff0c0a20, .16f) : i == 5 ? t.sand : mix(t.panel, t.sand, .2f); }
    static int tileInk(int i, Theme t) { return vivid() ? TILE_INK : i == 5 ? t.sandInk : t.sand; }

    static final class Theme {
        final int bg, panel, panel2, line, fg, muted, sand, sandInk, go;
        final boolean day;
        final int slot;
        int top, foot;   // a block's two colours
        Theme(boolean day) { this(day, 0); }
        /** The same look on one of the coloured cards; every other look has one for all. */
        Theme on(int slot) { return vivid() ? new Theme(day, slot) : youth() ? new Theme(new Theme(day), slot) : this; }
        /** A block in tones of the chosen accent: the speed's the strongest, the rest told apart by how much of it they hold. */
        private Theme(Theme b, int slot) {
            day = b.day; this.slot = slot; go = b.go;
            boolean strong = slot == SPEED || slot == OVER;
            if (slot == OVER) { int k = day ? 3 : 0; top = BLOCKS[OVER][k]; foot = BLOCKS[OVER][k + 1]; }
            else if (strong) { top = day ? b.sand : mix(b.bg, b.sand, .36f); foot = mix(day ? b.sand : mix(b.bg, b.sand, .18f), 0xff000000, day ? .3f : 0); }
            else {
                float t = slot == CLOCK ? .2f : slot == SOUND ? .15f : slot == PRAYER ? .11f : .07f;
                top = mix(b.panel, b.sand, t + .04f); foot = mix(b.panel, b.sand, t - .04f);
            }
            bg = foot;
            fg = strong ? 0xffffffff : b.fg;
            sand = slot == OVER ? 0xffffffff : strong && day ? mix(b.sand, 0xffffffff, .72f) : b.sand;
            sandInk = strong ? TILE_INK : b.sandInk;
            panel = mix(bg, fg, .05f); panel2 = strong ? mix(bg, fg, .15f) : mix(bg, b.sand, .14f); line = mix(bg, fg, .2f);
            muted = strong ? mix(bg, fg, .8f) : mix(b.muted, b.fg, .25f);
        }
        private Theme(boolean day, int slot) {
            this.day = day;
            this.slot = slot;
            if (vivid()) {
                if (slot > 0) {
                    int[] b = BLOCKS[slot];
                    int k = day ? 3 : 0;
                    boolean ink = day && slot == QUOTE;   // dark letters on the yellow
                    top = b[k]; foot = b[k + 1];
                    bg = foot;
                    fg = ink ? 0xff1d1238 : 0xffffffff;
                    panel = mix(bg, fg, .07f); panel2 = mix(bg, fg, .15f); line = mix(bg, fg, .24f); muted = mix(bg, fg, .78f);
                    sand = b[k + 2]; sandInk = ink ? 0xffffffff : TILE_INK; go = 0xff2fe3a4;
                } else if (day) {
                    bg = 0xffe9ecff; panel = 0xffffffff; panel2 = 0xfff1f3ff; line = YLINE_DAY;
                    fg = 0xff15112e; muted = 0xff5b5885; sand = 0xff3246f0; sandInk = 0xffffffff; go = 0xff00866f;
                } else {
                    bg = 0xff0c0a20; panel = 0xff1b1840; panel2 = 0xff282457; line = YLINE_NIGHT;
                    fg = 0xffffffff; muted = 0xffaca8dc; sand = 0xffc8ff2e; sandInk = TILE_INK; go = 0xff2fe3a4;
                }
                return;
            }
            // like the gold: a dark ground with little colour in it, and one muted, warm or cool accent (a car screen
            // seen at night: no bright, saturated colour); the first blue and emerald (v106) were too loud
            if (palette.equals("silver")) {   // silver, the accent a dark lead grey by day, silver on gunmetal by night
                if (day) {
                    bg = 0xffe6e8eb; panel = 0xfff4f5f7; panel2 = 0xffffffff; line = 0xffc9cdd2;
                    fg = 0xff1c1f23; muted = 0xff5f656c; sand = 0xff3c4148; sandInk = 0xfff4f5f7; go = 0xff1d8a62;
                } else {
                    bg = 0xff15171a; panel = 0xff1f2226; panel2 = 0xff2a2e33; line = 0xff3a3f45;
                    fg = 0xfff2f3f5; muted = 0xff9aa0a7; sand = 0xffc9ced4; sandInk = 0xff15171a; go = 0xff58c49a;
                }
                return;
            }
            if (palette.equals("burgundy")) {   // deep burgundy grounds, a muted wine-rose accent
                if (day) {
                    bg = 0xfff5eef0; panel = 0xffffffff; panel2 = 0xfffaf5f6; line = 0xffe5d3d8;
                    fg = 0xff1f1215; muted = 0xff745c62; sand = 0xff7d1f35; sandInk = 0xffffffff; go = 0xff1d8a62;
                } else {
                    bg = 0xff140a0d; panel = 0xff1e1014; panel2 = 0xff28151b; line = 0xff3d2129;
                    fg = 0xfff4ecee; muted = 0xffad959b; sand = 0xffc2536b; sandInk = 0xff1a070c; go = 0xff58c49a;
                }
                return;
            }
            if (palette.equals("green")) {   // greens from forest to sage, gold the second colour
                if (day) {
                    bg = 0xffeef3ef; panel = 0xffffffff; panel2 = 0xfff5f9f6; line = 0xffd3e0d6;
                    fg = 0xff122018; muted = 0xff5b6c61; sand = 0xff2f6b45; sandInk = 0xffffffff; go = 0xff9a6d1c;
                } else {
                    bg = 0xff0b120e; panel = 0xff121c16; panel2 = 0xff18261d; line = 0xff26382c;
                    fg = 0xffecf2ee; muted = 0xff92a598; sand = 0xff7fbf8e; sandInk = 0xff07130b; go = 0xffd9b46a;
                }
                return;
            }
            if (palette.equals("blue")) {   // midnight grounds and a calm sky blue: the first blue (v106) was too loud
                if (day) {
                    bg = 0xffecf1f8; panel = 0xffffffff; panel2 = 0xfff4f7fc; line = 0xffcfdaea;
                    fg = 0xff111b29; muted = 0xff58677c; sand = 0xff24589a; sandInk = 0xffffffff; go = 0xff1d8a62;
                } else {
                    bg = 0xff0a0f18; panel = 0xff111927; panel2 = 0xff172236; line = 0xff263651;
                    fg = 0xffebf0f7; muted = 0xff92a1b8; sand = 0xff74a9e6; sandInk = 0xff06101d; go = 0xff58c49a;
                }
                return;
            }
            if (palette.equals("copper")) {   // warm charcoal and copper
                if (day) {
                    bg = 0xfff4efea; panel = 0xffffffff; panel2 = 0xfffaf6f2; line = 0xffe0d6cd;
                    fg = 0xff1d1714; muted = 0xff6f625a; sand = 0xffa25a2a; sandInk = 0xffffffff; go = 0xff1d8a62;
                } else {
                    bg = 0xff110e0d; panel = 0xff1a1514; panel2 = 0xff221b19; line = 0xff342925;
                    fg = 0xfff1ebe6; muted = 0xffa3958c; sand = 0xffd4915f; sandInk = 0xff1c0f07; go = 0xff58c49a;
                }
                return;
            }
            if (day) {
                // white with a cool cast: car screens render warm, and the owner saw the old grey-green as light brown
                bg = 0xffeef2f6; panel = 0xffffffff; panel2 = 0xfff6f8fb; line = 0xffd3dbe3;
                fg = 0xff122022; muted = 0xff5b6b67; sand = 0xff9a6d1c; sandInk = 0xfffffaf0; go = 0xff1d8a62;
            } else {
                bg = 0xff0b1314; panel = 0xff121d1f; panel2 = 0xff18272a; line = 0xff24383b;
                fg = 0xffeef1ea; muted = 0xff93a39f; sand = 0xffd9b46a; sandInk = 0xff1b1408; go = 0xff58c49a;
            }
        }
    }

    private static Typeface regular, medium, display;
    private static Typeface yRegular, yMedium, yDisplay;
    private static Typeface baloo(Context c, int weight) {
        try {
            Typeface t = new Typeface.Builder(c.getAssets(), "fonts/BalooBhaijaan2.ttf").setFontVariationSettings("'wght' " + weight).build();
            return t != null ? t : Typeface.DEFAULT_BOLD;
        } catch (Exception e) { return Typeface.DEFAULT_BOLD; }
    }
    /** For the verses, the hadith and the sayings, whatever the look: the calm letter. */
    static Typeface calm(Context c) { if (medium == null) medium = load(c, "IBMPlexSansArabic-Medium.otf"); return medium; }
    static Typeface regular(Context c) { if (youth()) { if (yRegular == null) yRegular = baloo(c, 500); return yRegular; } if (regular == null) regular = load(c, "IBMPlexSansArabic-Regular.otf"); return regular; }
    static Typeface medium(Context c) { if (youth()) { if (yMedium == null) yMedium = baloo(c, 700); return yMedium; } return calm(c); }
    private static Typeface quran;
    /** Amiri Quran: the verses on the welcome when the screen starts. */
    static Typeface quran(Context c) { if (quran == null) quran = load(c, "AmiriQuran-Regular.ttf"); return quran; }
    private static Typeface ruqaa;
    /** Aref Ruqaa: the city's name on its welcome card. */
    static Typeface ruqaa(Context c) { if (ruqaa == null) ruqaa = load(c, "ArefRuqaa-Bold.ttf"); return ruqaa; }
    static Typeface display(Context c) { if (youth()) { if (yDisplay == null) yDisplay = baloo(c, 800); return yDisplay; } if (display == null) display = load(c, "IBMPlexSansArabic-Bold.otf"); return display; }
    private static Typeface load(Context c, String f) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/" + f); } catch (Exception e) { return Typeface.DEFAULT; }
    }

    private static final char[] AR = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
    static String ar(Object o) {
        String s = String.valueOf(o);
        StringBuilder b = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            if (ch >= '0' && ch <= '9') b.append(AR[ch - '0']);
            else if (ch == '.') b.append('٫');
            else b.append(ch);
        }
        return b.toString();
    }
    static String pad(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    /** «٤:٥٨ ص» */
    static String clock12(int h, int m) {
        h %= 24;
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return ar(h12 + ":" + pad(m)) + (h < 12 ? " ص" : " م");
    }

    /** Arabic counting: «دقيقتين»، «٥ دقائق»، «١١ دقيقة» */
    static String qty(int n, String one, String two, String few) {
        if (n == 1) return one;
        if (n == 2) return two;
        if (n >= 3 && n <= 10) return ar(n) + " " + few;
        return ar(n) + " " + one;
    }
    static String minutes(int n) { return qty(n, "دقيقة", "دقيقتين", "دقائق"); }
    static String hours(int n) { return qty(n, "ساعة", "ساعتين", "ساعات"); }
    /** «ساعتين و ١٢ دقيقة» from seconds */
    static String remaining(long sec) {
        int h = (int) (sec / 3600), m = (int) ((sec % 3600) / 60);
        if (h > 0 && m > 0) return hours(h) + " و " + minutes(m);
        if (h > 0) return hours(h);
        return minutes(Math.max(1, m));
    }

    static TextView text(Context c, float px, Typeface tf, int color) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
        t.setTypeface(tf);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        return t;
    }

    /**
     * Every card and button: a soft light from above (the top a little lighter than the foot), a hairline round it, and
     * an answer under the finger where it can be pressed (there was none: a tap in a moving car was not seen to land).
     */
    static android.graphics.drawable.Drawable box(int fill, int stroke, float radius) { return box(fill, stroke, radius, 1); }
    static android.graphics.drawable.Drawable box(int fill, int stroke, float radius, int width) {
        if (vivid() && radius <= 16 && (stroke == YLINE_NIGHT || stroke == YLINE_DAY)) fill = mix(fill, 0xff7d78ff, stroke == YLINE_DAY ? .1f : .2f);   // a button on a card, with no hairline to tell it
        GradientDrawable g = Color.alpha(fill) == 255
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{mix(fill, 0xffffffff, .045f), fill}) : new GradientDrawable();
        if (Color.alpha(fill) != 255) g.setColor(fill);
        g.setCornerRadius(youth() ? radius * 1.5f : radius);
        if (stroke != 0 && !(vivid() && (stroke == YLINE_NIGHT || stroke == YLINE_DAY))) g.setStroke(youth() ? width + 2 : width, stroke);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x40909090), g, null);
    }
    /** One of the large cards: the plain one, or its block of colour with a large shape cut into it. hot: ringed. */
    static android.graphics.drawable.Drawable card(Theme th, float radius, boolean hot) {
        if (th.slot == 0) return box(hot ? th.panel2 : th.panel, hot ? th.sand : th.line, radius);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, block(th));
        g.setCornerRadius(radius * 1.5f);
        if (hot) g.setStroke(4, th.sand);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x40ffffff),
                new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{g, new Shape(th.slot, th.fg, radius * 1.5f)}), null);
    }
    /** The ground of a page opened from one of those cards. */
    static void ground(View v, Theme th) { if (th.slot == 0) v.setBackgroundColor(th.bg); else v.setBackground(card(th, 0, false)); }
    /** The shape on a coloured card: bands on the speed, rings on the clock, the eight-pointed star on the prayer and the quote. */
    private static final class Shape extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int slot;
        private final float radius;
        Shape(int slot, int color, float radius) { this.slot = slot; this.radius = radius; p.setColor(color); p.setAlpha(16); }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float h = b.height(), w = b.width();
            c.save();
            Path clip = new Path();
            clip.addRoundRect(new RectF(b), radius, radius, Path.Direction.CW);
            c.clipPath(clip);
            c.translate(b.left, b.top);
            if (slot == SPEED || slot == OVER) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(h * .16f);
                for (int i = 0; i < 3; i++) { float x = w * .02f + i * h * .34f; c.drawLine(x - h * .2f, h * 1.1f, x + h * .7f, -h * .1f, p); }
            } else if (slot == CLOCK) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(h * .13f);
                for (int i = 1; i < 5; i++) c.drawCircle(w * .5f, h * 1.05f, h * .26f * i, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                float x = slot == PRAYER ? w * .3f : w * .12f, y = slot == PRAYER ? h * .3f : h * .8f;
                for (float r : new float[]{h * .46f, h * .28f}) for (int i = 0; i < 2; i++) {
                    c.save(); c.rotate(i * 45, x, y); c.drawRect(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, p); c.restore();
                }
            }
            c.restore();
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
    /** a with t of b in it. */
    static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** A card with the eight-pointed star, very faint, running off its far foot: the quote's. */
    static final class StarCard extends android.graphics.drawable.LayerDrawable {
        StarCard(Theme th, float radius) { super(new android.graphics.drawable.Drawable[]{box(th.panel, th.line, radius), new Star(th.sand)}); }
    }
    private static final class Star extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Star(int color) { p.setColor(color); p.setAlpha(26); p.setStyle(Paint.Style.STROKE); }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float r = b.height() * .52f, x = b.left + r * .62f, y = b.bottom - r * .5f;
            c.save();
            c.clipRect(b.left + 2, b.top + 2, b.right - 2, b.bottom - 2);
            for (float k : new float[]{1, .74f, .48f}) {
                p.setStrokeWidth(k == 1 ? 2.4f : 1.4f);
                float a = r * k * .7071f;
                for (int i = 0; i < 2; i++) { c.save(); c.rotate(i * 45, x, y); c.drawRect(x - a, y - a, x + a, y + a, p); c.restore(); }
            }
            c.restore();
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** The icons of the panel, drawn on a 24-unit grid like the preview's SVGs. */
    static final class Icon extends View {
        static final int PLAY = 1, PAUSE = 2, PREV = 3, NEXT = 4, YOUTUBE = 5, BT = 6, GEAR = 7, APPS = 8, RADIO = 9,
                PIN = 10, SUN = 11, MOON = 12, CLOUD = 13, PHONES = 14, HOUSE = 15, BRIEFCASE = 16, MOSQUE = 17, FUEL = 18, DOWNLOAD = 19, TRASH = 20, DONE = 21, RAIN = 22, STORM = 23, FOG = 24, NAVI = 25, STAR = 26, CAR = 27, CLOCK = 28, STOP = 29, BACK15 = 30, FWD15 = 31, EDIT = 32,
                BACK = 33, MAP = 34, NEXTUP = 35, MIC = 36, SCREEN = 37, BOOK = 38, INFO = 39, LOCK = 40, WHY = 41, PULSE = 42, SHOW = 43, ROAD = 44, GRID = 45, OUT = 46, COLORS = 47, LETTERS = 48, BOLT = 49, SOUND = 50, DOOR = 51, CRESCENT = 52, AUTO = 53;
        int kind;
        int[] four;   // APPS: a colour for each square; null: one colour
        boolean solid;   // YOUTUBE: filled, its arrow white, as its own sign is
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Context c, int kind, int color) {
            super(c);
            this.kind = kind;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        void set(int kind, int color) { this.kind = kind; p.setColor(color); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()) / 24f;
            c.save();
            c.translate((getWidth() - 24 * s) / 2, (getHeight() - 24 * s) / 2);
            c.scale(s, s);
            p.setStrokeWidth(1.8f);
            Path path = new Path();
            switch (kind) {
                case PLAY: fill(); path.moveTo(7, 4); path.lineTo(20, 12); path.lineTo(7, 20); path.close(); c.drawPath(path, p); break;
                case PAUSE: fill(); c.drawRect(6, 4, 10, 20, p); c.drawRect(14, 4, 18, 20, p); break;
                case PREV: fill(); c.drawRect(6, 5, 8, 19, p); path.moveTo(20, 5); path.lineTo(20, 19); path.lineTo(9, 12); path.close(); c.drawPath(path, p); break;
                case NEXT: fill(); c.drawRect(16, 5, 18, 19, p); path.moveTo(4, 5); path.lineTo(4, 19); path.lineTo(15, 12); path.close(); c.drawPath(path, p); break;
                case YOUTUBE: if (solid) {
                        fill(); int own = p.getColor(); c.drawRoundRect(new RectF(1.6f, 4.4f, 22.4f, 19.6f), 4.6f, 4.6f, p);
                        path.moveTo(9.8f, 8.4f); path.lineTo(15.8f, 12); path.lineTo(9.8f, 15.6f); path.close(); p.setColor(0xffffffff); c.drawPath(path, p); p.setColor(own); break;
                    }
                    stroke(); c.drawRoundRect(new RectF(2.5f, 5, 21.5f, 19), 4, 4, p);
                    fill(); path.moveTo(10, 9); path.lineTo(15, 12); path.lineTo(10, 15); path.close(); c.drawPath(path, p); break;
                case BT: stroke(); path.moveTo(7, 7); path.lineTo(17, 17); path.lineTo(12, 21); path.lineTo(12, 3); path.lineTo(17, 7); path.lineTo(7, 17); c.drawPath(path, p); break;
                case GEAR: stroke(); c.drawCircle(12, 12, 3, p); c.drawCircle(12, 12, 7, p);
                    for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4;
                        c.drawLine((float) (12 + 7 * Math.cos(a)), (float) (12 + 7 * Math.sin(a)), (float) (12 + 9.5 * Math.cos(a)), (float) (12 + 9.5 * Math.sin(a)), p); }
                    break;
                case APPS: fill(); float r = 1.5f;
                    for (int i = 0; i < 4; i++) {
                        if (four != null) p.setColor(four[i]);
                        float x = i % 2 == 0 ? 4 : 14, y = i < 2 ? 4 : 14;
                        c.drawRoundRect(new RectF(x, y, x + 6, y + 6), r, r, p);
                    }
                    break;
                case RADIO: stroke(); c.drawRoundRect(new RectF(3, 8, 21, 20), 2, 2, p); c.drawLine(7, 8, 17, 3, p); c.drawCircle(15.5f, 14, 2.5f, p); break;
                case PIN: stroke(); path.moveTo(12, 21); path.cubicTo(12, 21, 19, 14.8f, 19, 9.5f); path.arcTo(new RectF(5, 2.5f, 19, 16.5f), 0, -180);
                    path.cubicTo(5, 14.8f, 12, 21, 12, 21); c.drawPath(path, p); c.drawCircle(12, 9.5f, 2.5f, p); break;
                case SUN: stroke(); c.drawCircle(12, 12, 4.2f, p);
                    for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4;
                        c.drawLine((float) (12 + 7 * Math.cos(a)), (float) (12 + 7 * Math.sin(a)), (float) (12 + 9.5 * Math.cos(a)), (float) (12 + 9.5 * Math.sin(a)), p); }
                    break;
                case MOON: stroke(); path.addCircle(11, 12, 7.5f, Path.Direction.CW); c.drawPath(path, p); break;
                case CLOUD: stroke(); c.drawRoundRect(new RectF(3, 9, 21, 18.5f), 4.75f, 4.75f, p); c.drawCircle(10, 10, 4, p); break;
                case PHONES: stroke(); path.moveTo(4, 15); path.arcTo(new RectF(4, 4, 20, 20), 180, 180); c.drawPath(path, p);   // headphones
                    fill(); c.drawRoundRect(new RectF(2.5f, 13, 7.5f, 21), 1.8f, 1.8f, p); c.drawRoundRect(new RectF(16.5f, 13, 21.5f, 21), 1.8f, 1.8f, p); break;
                case HOUSE: stroke(); path.moveTo(2.5f, 11.5f); path.lineTo(12, 3.5f); path.lineTo(21.5f, 11.5f);   // the roof
                    path.moveTo(5, 9.5f); path.lineTo(5, 20.5f); path.lineTo(19, 20.5f); path.lineTo(19, 9.5f); c.drawPath(path, p);
                    c.drawRect(10, 14.5f, 14, 20.5f, p); break;
                case BRIEFCASE: stroke(); c.drawRoundRect(new RectF(3, 7.5f, 21, 20), 2.2f, 2.2f, p);
                    c.drawRoundRect(new RectF(9, 4, 15, 7.5f), 1.2f, 1.2f, p); c.drawLine(3, 13, 21, 13, p);
                    fill(); c.drawRect(10.8f, 11.8f, 13.2f, 14.4f, p); break;
                case MOSQUE: fill(); path.arcTo(new RectF(5.3f, 6.9f, 16.7f, 18.3f), 180, 180); path.close(); c.drawPath(path, p);   // the dome
                    c.drawRect(4.2f, 13.8f, 17.8f, 21, p);
                    c.drawRect(18.6f, 8.5f, 21.4f, 21, p);   // the minaret
                    path.reset(); path.moveTo(18.6f, 8.5f); path.lineTo(20, 5); path.lineTo(21.4f, 8.5f); path.close(); c.drawPath(path, p);
                    stroke(); c.drawLine(11, 7, 11, 4.8f, p); fill(); c.drawCircle(11, 3.6f, 1.1f, p); break;   // the finial
                case FUEL: stroke(); c.drawRoundRect(new RectF(4, 3.5f, 14, 21), 1.6f, 1.6f, p); c.drawLine(2.5f, 21, 15.5f, 21, p);
                    fill(); c.drawRect(6.3f, 6, 11.7f, 10.5f, p);
                    stroke(); path.moveTo(14, 9); path.lineTo(17, 9); path.lineTo(19.5f, 11.5f); path.lineTo(19.5f, 17.5f);
                    path.arcTo(new RectF(16.5f, 16, 19.5f, 19), 0, 180); path.lineTo(16.5f, 13); path.lineTo(14, 13); c.drawPath(path, p); break;
                case DOWNLOAD: stroke(); c.drawLine(12, 3.5f, 12, 15, p); path.moveTo(7, 10.5f); path.lineTo(12, 15.5f); path.lineTo(17, 10.5f);
                    c.drawPath(path, p); c.drawLine(4.5f, 20, 19.5f, 20, p); break;
                case TRASH: stroke(); c.drawLine(4, 6.5f, 20, 6.5f, p); c.drawRect(9.5f, 3.5f, 14.5f, 6.5f, p);
                    path.moveTo(6, 6.5f); path.lineTo(7.2f, 20.5f); path.lineTo(16.8f, 20.5f); path.lineTo(18, 6.5f); c.drawPath(path, p);
                    c.drawLine(10.2f, 10, 10.2f, 17, p); c.drawLine(13.8f, 10, 13.8f, 17, p); break;
                case EDIT: stroke(); path.moveTo(4, 20); path.lineTo(5.2f, 15.2f); path.lineTo(16, 4.4f); path.lineTo(19.6f, 8); path.lineTo(8.8f, 18.8f); path.close();   // a pencil
                    c.drawPath(path, p); c.drawLine(13.4f, 7, 17, 10.6f, p); break;
                case DONE: stroke(); path.moveTo(4.5f, 12.5f); path.lineTo(9.5f, 17.5f); path.lineTo(19.5f, 6.5f); c.drawPath(path, p); break;
                case RAIN: stroke(); c.drawRoundRect(new RectF(3, 5, 21, 14.5f), 4.75f, 4.75f, p);
                    c.drawLine(8, 17, 7, 21, p); c.drawLine(12.5f, 17, 11.5f, 21, p); c.drawLine(17, 17, 16, 21, p); break;
                case STORM: stroke(); c.drawRoundRect(new RectF(3, 4, 21, 13.5f), 4.75f, 4.75f, p);
                    path.moveTo(13, 14); path.lineTo(10, 18); path.lineTo(14, 18); path.lineTo(11, 22.5f); c.drawPath(path, p); break;
                case FOG: stroke(); c.drawLine(4, 8, 20, 8, p); c.drawLine(3, 12, 21, 12, p); c.drawLine(5, 16, 19, 16, p); break;
                case NAVI: fill(); path.moveTo(12, 2.5f); path.lineTo(20.5f, 21); path.lineTo(12, 16.6f); path.lineTo(3.5f, 21); path.close(); c.drawPath(path, p); break;   // the navigation arrow
                case CAR: stroke(); p.setStrokeWidth(1.9f);   // the welcome's mark: a car from the front
                    path.moveTo(5, 16.5f); path.lineTo(5, 12); path.lineTo(6.8f, 7.4f); path.quadTo(7.3f, 6, 8.7f, 6); path.lineTo(15.3f, 6);
                    path.quadTo(16.7f, 6, 17.2f, 7.4f); path.lineTo(19, 12); path.lineTo(19, 16.5f); c.drawPath(path, p);
                    c.drawRoundRect(new RectF(4, 12, 20, 17.5f), 1, 1, p);
                    c.drawLine(6.5f, 17.5f, 6.5f, 19, p); c.drawLine(17.5f, 17.5f, 17.5f, 19, p);
                    fill(); c.drawCircle(7.8f, 14.7f, .9f, p); c.drawCircle(16.2f, 14.7f, .9f, p); break;
                case COLORS: stroke(); c.drawCircle(12, 12, 9, p); fill(); for (int i = 0; i < 4; i++) c.drawCircle(12 + 5 * (float) Math.cos(Math.PI * (i + .5f) / 3 - Math.PI), 12.6f + 5 * (float) Math.sin(Math.PI * (i + .5f) / 3 - Math.PI), 1.5f, p); break;
                case LETTERS: stroke(); p.setStrokeWidth(2); c.drawLine(3, 6, 14, 6, p); c.drawLine(8.5f, 6, 8.5f, 19, p); c.drawLine(14, 12, 21, 12, p); c.drawLine(17.5f, 12, 17.5f, 19, p); break;
                case BOLT: fill(); path.moveTo(13.5f, 2.5f); path.lineTo(5, 13.5f); path.lineTo(11, 13.5f); path.lineTo(10, 21.5f); path.lineTo(19, 10); path.lineTo(12.8f, 10); path.close(); c.drawPath(path, p); break;
                case SOUND: fill(); path.moveTo(3, 9); path.lineTo(7, 9); path.lineTo(12, 4.5f); path.lineTo(12, 19.5f); path.lineTo(7, 15); path.lineTo(3, 15); path.close(); c.drawPath(path, p);
                    stroke(); c.drawArc(new RectF(10.5f, 8, 17, 16), -55, 110, false, p); c.drawArc(new RectF(9, 4.5f, 21, 19.5f), -52, 104, false, p); break;
                case DOOR: stroke(); path.moveTo(13, 4); path.lineTo(20, 4); path.lineTo(20, 20); path.lineTo(13, 20); c.drawPath(path, p); c.drawLine(15, 12, 4, 12, p); path.reset(); path.moveTo(8, 8); path.lineTo(4, 12); path.lineTo(8, 16); c.drawPath(path, p); break;
                case CRESCENT: fill(); path.addCircle(11.5f, 12, 8.6f, Path.Direction.CW); { Path bite = new Path(); bite.addCircle(16, 8.6f, 7.4f, Path.Direction.CW); path.op(bite, Path.Op.DIFFERENCE); } c.drawPath(path, p); break;
                case AUTO: stroke(); c.drawArc(new RectF(3.5f, 3.5f, 20.5f, 20.5f), -60, 130, false, p); c.drawArc(new RectF(3.5f, 3.5f, 20.5f, 20.5f), 120, 130, false, p);   // round by itself
                    fill(); path.moveTo(11.5f, 1.8f); path.lineTo(17.6f, 4.3f); path.lineTo(12.6f, 8.4f); path.close(); path.moveTo(12.5f, 22.2f); path.lineTo(6.4f, 19.7f); path.lineTo(11.4f, 15.6f); path.close(); c.drawPath(path, p); break;
                case OUT: stroke(); path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19); c.drawPath(path, p); break;   // onward, in a page read from the right
                case CLOCK: stroke(); p.setStrokeWidth(2); c.drawCircle(12, 12, 9, p); path.moveTo(12, 7); path.lineTo(12, 12); path.lineTo(15, 14); c.drawPath(path, p); break;
                case STOP: fill(); c.drawRoundRect(new RectF(5.5f, 5.5f, 18.5f, 18.5f), 2, 2, p); break;
                case BACK15: case FWD15: {   // a circle that is an arrow, «١٥» inside: back turns left, forward right
                    boolean fwd = kind == FWD15;
                    stroke(); p.setStrokeWidth(1.8f);
                    RectF o = new RectF(3, 3.5f, 21, 21.5f);
                    if (fwd) c.drawArc(o, -60, 300, false, p); else c.drawArc(o, -120, -300, false, p);
                    fill();   // the arrow's head at the top
                    path.reset();
                    if (fwd) { path.moveTo(16.2f, 1.6f); path.lineTo(19.6f, 5.6f); path.lineTo(14.6f, 6.6f); }
                    else { path.moveTo(7.8f, 1.6f); path.lineTo(4.4f, 5.6f); path.lineTo(9.4f, 6.6f); }
                    path.close(); c.drawPath(path, p);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTypeface(medium(getContext()));
                    p.setTextSize(7.6f);
                    Paint.FontMetrics fm = p.getFontMetrics();
                    c.drawText("١٥", 12, 12.6f - (fm.ascent + fm.descent) / 2, p);
                    break;
                }
                case STAR: fill(); path.moveTo(12, 3); path.lineTo(14.35f, 9.26f); path.lineTo(21.03f, 9.56f); path.lineTo(15.8f, 13.74f);
                    path.lineTo(17.58f, 20.19f); path.lineTo(12, 16.5f); path.lineTo(6.42f, 20.19f); path.lineTo(8.2f, 13.74f);
                    path.lineTo(2.97f, 9.56f); path.lineTo(9.65f, 9.26f); path.close(); c.drawPath(path, p); break;
                case BACK: stroke(); p.setStrokeWidth(2.6f); c.drawLine(4.5f, 12, 19, 12, p); path.moveTo(12.8f, 5.6f); path.lineTo(19.2f, 12); path.lineTo(12.8f, 18.4f); c.drawPath(path, p); break;   // back is to the right
                case NEXTUP: stroke(); p.setStrokeWidth(2.6f); path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19); c.drawPath(path, p); break;   // on is to the left
                case MAP: stroke(); path.moveTo(3, 6.5f); path.lineTo(9, 4); path.lineTo(15, 6.5f); path.lineTo(21, 4); path.lineTo(21, 17.5f); path.lineTo(15, 20); path.lineTo(9, 17.5f); path.lineTo(3, 20); path.close();
                    c.drawPath(path, p); c.drawLine(9, 4, 9, 17.5f, p); c.drawLine(15, 6.5f, 15, 20, p); break;
                case MIC: stroke(); c.drawRoundRect(new RectF(8.5f, 2.5f, 15.5f, 14), 3.5f, 3.5f, p); c.drawArc(new RectF(5, 5, 19, 18), 0, 180, false, p); c.drawLine(12, 18, 12, 21.5f, p); break;
                case SCREEN: stroke(); c.drawRoundRect(new RectF(2.5f, 4.5f, 21.5f, 17), 2, 2, p); c.drawLine(8, 20.5f, 16, 20.5f, p); break;
                case BOOK: stroke(); path.moveTo(12, 6.5f); path.quadTo(8, 3.8f, 2.8f, 5); path.lineTo(2.8f, 18.5f); path.quadTo(8, 17.3f, 12, 20); path.quadTo(16, 17.3f, 21.2f, 18.5f); path.lineTo(21.2f, 5); path.quadTo(16, 3.8f, 12, 6.5f);
                    path.lineTo(12, 20); c.drawPath(path, p); break;
                case INFO: stroke(); c.drawCircle(12, 12, 9, p); c.drawLine(12, 11, 12, 16.5f, p); fill(); c.drawCircle(12, 7.6f, 1.3f, p); break;
                case LOCK: stroke(); c.drawRoundRect(5.5f, 10.5f, 18.5f, 20.5f, 2.4f, 2.4f, p); c.drawArc(8, 3.5f, 16, 13.5f, 180, 180, false, p); c.drawLine(8, 8.5f, 8, 10.5f, p); c.drawLine(16, 8.5f, 16, 10.5f, p); fill(); c.drawCircle(12, 15.4f, 1.5f, p); break;
                case WHY: stroke(); c.drawCircle(12, 12, 9, p); c.drawArc(9, 6.6f, 15, 12.6f, 180, 230, false, p); c.drawLine(12, 12.6f, 12, 13.8f, p); fill(); c.drawCircle(12, 16.8f, 1.2f, p); break;
                case PULSE: stroke(); c.drawLine(3, 13, 7.5f, 13, p); c.drawLine(7.5f, 13, 10, 5.5f, p); c.drawLine(10, 5.5f, 14, 18.5f, p); c.drawLine(14, 18.5f, 16.4f, 13, p); c.drawLine(16.4f, 13, 21, 13, p); break;
                case SHOW: stroke(); c.drawRoundRect(3, 5, 21, 17, 2.4f, 2.4f, p); c.drawLine(9, 20, 15, 20, p); fill(); { Path tri = new Path(); tri.moveTo(10, 8); tri.lineTo(15.4f, 11); tri.lineTo(10, 14); tri.close(); c.drawPath(tri, p); } break;
                case ROAD: stroke(); c.drawLine(8.5f, 4, 4.5f, 20, p); c.drawLine(15.5f, 4, 19.5f, 20, p); c.drawLine(12, 5, 12, 7.4f, p); c.drawLine(12, 11, 12, 13.6f, p); c.drawLine(12, 17, 12, 20, p); break;
                case GRID: stroke(); c.drawRoundRect(4, 4, 20, 20, 3.4f, 3.4f, p); c.drawLine(8, 9, 16, 9, p); c.drawLine(8, 12.4f, 16, 12.4f, p); c.drawLine(8, 15.8f, 13, 15.8f, p); break;
                default: break;
            }
            c.restore();
        }
        private void fill() { p.setStyle(Paint.Style.FILL); }
        private void stroke() { p.setStyle(Paint.Style.STROKE); }
    }

    static int alpha(int color, float a) { return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color)); }
}
