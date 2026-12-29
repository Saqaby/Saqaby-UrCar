package sa.urcar.home;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * «المكتبة الصوتية» (the headphones on the panel): the reciters on one side, each with «تنزيل الكل» (its progress, or a
 * tick when all 114 are on the screen) and «حذف»; the 114 surahs on the other, a surah playing at once by the reciter
 * chosen (Listen), with «إيقاف مؤقت» and «إيقاف» at the top. At the bottom, when nothing plays, «تابع» goes on with
 * the last surah from the second it stopped. The reciter is remembered.
 */
public class LibraryActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private Ui.Theme th;
    private LinearLayout reciters;
    private GridLayout surahs;
    private TextView now, resume, space;
    private PlayerBar bar;   // ⟲١٥ ‖/▶ ⟳١٥ ■, the speed, the bar and the time (the podcasts page has the same)
    private final TextView[] surahViews = new TextView[114];
    private String keptFor = "";   // the reciter whose downloaded surahs the frames show
    private final boolean[] kept = new boolean[114];
    private final java.util.List<Object[]> rows = new java.util.ArrayList<>();   // {reciter id, progress text, delete cell, download icon}
    private JSONArray rec, sur;

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { Hush.touch(e); return super.dispatchTouchEvent(e); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = new Ui.Theme(PanelService.live != null && PanelService.live.dayNow());
        Khatma k = PanelService.live != null ? PanelService.live.khatmaPlayer() : new Khatma(this);
        rec = favourites(k.reciters());
        sur = k.surahs();
        if (Ui.youth()) { round(); return; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(th.bg);
        root.setPadding(36, 22, 36, 18);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, 32, Ui.medium(this), th.fg);
        title.setText("المكتبة الصوتية");
        top.addView(title);
        now = Ui.text(this, 22, Ui.regular(this), th.sand);
        now.setSingleLine(true);
        now.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1);
        nl.setMarginStart(28);
        top.addView(now, nl);
        // at any speed: the owner recites while driving with a passenger following on the screen, or the passenger recites
        top.addView(chip("بودكاست", false, () -> startActivity(new android.content.Intent(this, PodcastActivity.class))));
        top.addView(chip("ملقّن القرآن", false, () -> startActivity(new android.content.Intent(this, PrompterActivity.class))));
        top.addView(chip("رجوع", false, this::finish));
        root.addView(top);

        LinearLayout body = new LinearLayout(this);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ScrollView rs = new ScrollView(this);
        reciters = new LinearLayout(this);
        reciters.setOrientation(LinearLayout.VERTICAL);
        rs.addView(reciters);
        body.addView(rs, new LinearLayout.LayoutParams(0, -1, 0.9f));
        ScrollView ss = new ScrollView(this);
        surahs = new GridLayout(this);
        surahs.setColumnCount(4);
        ss.addView(surahs);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -1, 2.1f);
        sl.setMarginStart(24);
        body.addView(ss, sl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, 0, 1);
        bl.topMargin = 16;
        root.addView(body, bl);
        // the surah (or episode) playing: its player at its bar
        bar = new PlayerBar(this, th);
        bar.changed = this::refresh;
        LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, -2);
        srl.topMargin = 12;
        root.addView(bar, srl);
        LinearLayout bottom = new LinearLayout(this);   // go on from the last stop; the room left on the screen
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        resume = Ui.text(this, 24, Ui.medium(this), th.sandInk);
        resume.setPadding(26, 14, 26, 14);
        resume.setBackground(Ui.box(th.sand, 0, 14));
        resume.setOnClickListener(v -> { if (PanelService.live != null) PanelService.live.listenOn(); refresh(); });
        bottom.addView(resume);
        space = Ui.text(this, 19, Ui.regular(this), th.muted);
        LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(0, -2, 1);
        spl.setMarginStart(20);
        bottom.addView(space, spl);
        LinearLayout.LayoutParams bol = new LinearLayout.LayoutParams(-1, -2);
        bol.topMargin = 12;
        root.addView(bottom, bol);
        setContentView(root);
        build();
    }

    // ---------------------------------------------------------------- «العصري»: the player a disc, the reciters and the surahs belts beside it
    private Round.Disc disc;
    private Round.Belt people, belt;
    private Round.Page page;
    private TextView[] say;
    private LinearLayout getAll, erase, love;
    private final java.util.List<Object[]> faces = new java.util.ArrayList<>();   // {reciter id, ring}
    private final TextView[] numbers = new TextView[114];
    private int playingSurah = -1;

    private void round() {
        page = new Round.Page(this, th, this::finish);
        float u = page.u;
        boolean left = !Round.right(this);
        int d = Math.round(Math.min(76 * u, getResources().getDisplayMetrics().widthPixels * .36f)), m = Math.round(2.4f * u);
        disc = new Round.Disc(this, th, Ui.SOUND, d, "اختر القارئ ثم السورة");
        disc.changed = this::refresh;
        android.widget.FrameLayout.LayoutParams dl = new android.widget.FrameLayout.LayoutParams(d, d, Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
        dl.leftMargin = dl.rightMargin = m;
        page.stage.addView(disc, dl);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        float g = 1.4f * u, c = (getResources().getDisplayMetrics().widthPixels - d - 3 * m - 4 * g) / 5 - 1;   // five whole circles: no name cut at an edge
        people = new Round.Belt(this, 1, c, g);
        people.setHorizontalFadingEdgeEnabled(false);
        col.addView(people, new LinearLayout.LayoutParams(-1, Math.round(Math.min(c, 27 * u))));
        belt = new Round.Belt(this, 5, 27 * u, 1.3f * u);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, 0, 1);
        bl.topMargin = Math.round(1.6f * u);
        col.addView(belt, bl);
        android.widget.FrameLayout.LayoutParams cl = new android.widget.FrameLayout.LayoutParams(-1, -1);
        cl.leftMargin = left ? d + 2 * m : m; cl.rightMargin = left ? m : d + 2 * m; cl.topMargin = m;
        page.stage.addView(col, cl);

        say = page.say(th);
        love = page.word(Ui.Icon.STAR, "مفضلة", th, false, () -> favour(chosen()));
        getAll = page.word(Ui.Icon.DOWNLOAD, "تنزيل", th, false, () -> { JSONObject r = reciter(); if (r != null) download(r, r.optString("id"), r.optString("name"), r.optString("server")); });
        erase = page.word(Ui.Icon.TRASH, "حذف", th, false, () -> { JSONObject r = reciter(); if (r != null) delete(r.optString("id"), r.optString("name")); });
        page.word(Ui.Icon.BOOK, "الملقّن", th, false, () -> startActivity(new android.content.Intent(this, PrompterActivity.class)));
        page.word(Ui.Icon.MIC, "بودكاست", th, true, () -> startActivity(new android.content.Intent(this, PodcastActivity.class)));
        setContentView(page);

        for (int i = 0; i < sur.length(); i++) {
            final int s = i + 1;
            final String name = sur.optJSONObject(i).optString("name");
            LinearLayout row = new LinearLayout(this);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Math.round(1.1f * u), 0, Math.round(2 * u), 0);
            TextView n = Ui.text(this, 2.9f * u, Ui.display(this), th.fg), t = Ui.text(this, 3.3f * u, Ui.medium(this), th.fg);
            n.setText(Ui.ar(s)); n.setGravity(Gravity.CENTER);
            t.setText(name); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(n, new LinearLayout.LayoutParams(Math.round(7.4f * u), Math.round(7.4f * u)));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.setMarginStart(Math.round(1.4f * u));
            row.addView(t, tl);
            row.setOnClickListener(v -> play(s, name));
            belt.cells.addView(row);
            numbers[i] = n; surahViews[i] = t;
        }
        roundReciters();
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(chosen())) people.from(i < 5 ? 0 : i);   // the first five together, the favourites among them
        Listen l = listen();
        int at = l != null && l.on() && !l.episode() ? l.num : 0;
        if (at > 0) belt.show(at - 1);
    }
    private JSONObject reciter() {
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(chosen())) return rec.optJSONObject(i);
        return null;
    }
    /** The reciters: a circle each with the name in it, the ring round it how much of their recitation is on the screen. */
    private void roundReciters() {
        float u = page.u;
        people.cells.removeAllViews();
        faces.clear();
        for (int i = 0; i < rec.length(); i++) {
            JSONObject r = rec.optJSONObject(i);
            final String id = r.optString("id"), name = r.optString("name");
            boolean on = id.equals(chosen());
            int hue = Ui.vivid() ? Ui.mix(Round.hue(th, i), 0xff000000, th.day ? .4f : .5f) : Ui.mix(th.panel, th.sand, .14f);
            Ring ring = new Ring(this, name, on ? th.sand : hue, on ? th.sandInk : Ui.vivid() ? 0xffffffff : th.fg, th, r);
            ring.star = fav(id);
            ring.setContentDescription(name);
            ring.setOnClickListener(v -> { Prefs.put(this, "lib_reciter", id); build(); });
            people.cells.addView(ring);
            faces.add(new Object[]{id, ring});
        }
        keptFor = "";
        roundRefresh();
    }
    private void roundRefresh() {
        disc.update();
        String id = chosen();
        boolean fav = fav(id);
        if (!Boolean.valueOf(fav).equals(love.getTag())) {   // lit: one of the favourites
            love.setTag(fav);
            ((Ui.Icon) love.getChildAt(0)).set(Ui.Icon.STAR, fav ? th.sand : th.fg);
            love.setContentDescription(fav ? "أزل القارئ من المفضلة" : "أضف القارئ إلى المفضلة");
        }
        JSONObject r = reciter();
        for (Object[] f : faces) ((Ring) f[1]).have(LibStore.count(this, (String) f[0]));
        int have = LibStore.count(this, id), total = r == null ? 114 : Khatma.total(r);
        Integer busy = LibStore.running.get(id);
        say[0].setText(r == null ? "" : r.optString("name"));
        say[1].setText(busy != null ? "يُنزَّل: " + Ui.ar(have) + " من " + Ui.ar(total) + "، اضغط للإيقاف" : have >= total ? "كامل على الشاشة، يعمل بلا إنترنت"
                : (have > 0 ? Ui.ar(have) + " من " + Ui.ar(total) + " على الشاشة" : "يعمل عبر الإنترنت") + "، المتاح " + LibStore.gb(LibStore.free(this)));
        ((TextView) getAll.getChildAt(1)).setText(busy != null ? "إيقاف" : "تنزيل");
        ((Ui.Icon) getAll.getChildAt(0)).set(busy != null ? Ui.Icon.STOP : Ui.Icon.DOWNLOAD, th.fg);
        getAll.setVisibility(have >= total && busy == null ? View.GONE : View.VISIBLE);
        erase.setVisibility(have > 0 || busy != null ? View.VISIBLE : View.GONE);
        Listen l = listen();
        int now = l != null && l.on() && !l.episode() && l.rid.equals(id) ? l.num : 0;
        boolean all = !id.equals(keptFor) || now != playingSurah;
        keptFor = id; playingSurah = now;
        float u = page.u;
        for (int i = 0; i < 114; i++) {   // the number filled: that surah is on the screen; the whole pill lit: it plays
            if (numbers[i] == null) continue;
            boolean k = LibStore.has(this, id, i + 1), on = i + 1 == now;
            if (!all && k == kept[i]) continue;
            kept[i] = k;
            View row = (View) numbers[i].getParent();
            row.setAlpha(r == null || Khatma.has(r, i + 1) ? 1 : .3f);
            row.setBackground(Ui.box(on ? th.sand : th.panel, 0, 10 * u));
            surahViews[i].setTextColor(on ? th.sandInk : th.fg);
            numbers[i].setBackground(Ui.box(on ? th.sandInk : k ? th.sand : Ui.mix(th.panel2, th.fg, .06f), 0, 8 * u));
            numbers[i].setTextColor(on ? th.sand : k ? th.sandInk : th.muted);
        }
    }
    /** A reciter: the first name over the family name, in ruq'a, in a circle. */
    private static final class Ring extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final String first, family;
        private final int fill, ink, total;
        private final Ui.Theme th;
        private int have = -1;
        boolean star;   // a favourite
        Ring(android.content.Context c, String name, int fill, int ink, Ui.Theme th, JSONObject r) {
            super(c);
            String[] w = name.replaceAll("\\s*\\(.*?\\)", "").trim().split("\\s+");   // the names between are left to the line at the bottom
            first = w[0];
            family = w.length < 2 ? "" : w.length > 2 && w[w.length - 2].equals("بو") ? "بو " + w[w.length - 1] : w[w.length - 1];
            this.fill = fill; this.ink = ink; this.th = th; total = Math.max(1, Khatma.total(r));
        }
        void have(int n) { if (n != have) { have = n; invalidate(); } }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float r = Math.min(getWidth(), getHeight()) / 2f, x = getWidth() / 2f, y = getHeight() / 2f, w = r * .05f;
            p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(fill); c.drawCircle(x, y, r * .9f, p);
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(th.line); c.drawCircle(x, y, r - w / 2, p);
            if (have > 0) { p.setColor(th.sand); c.drawArc(new android.graphics.RectF(x - r + w / 2, y - r + w / 2, x + r - w / 2, y + r - w / 2), -90, 360f * Math.min(1, have / (float) total), false, p); }
            if (star) {   // at the foot of the circle, on its rim
                android.graphics.Path s = new android.graphics.Path();
                float sy = y + r * .84f, q = r * .13f;
                for (int i = 0; i < 10; i++) { double a = Math.PI * i / 5; float d = i % 2 == 0 ? q : q * .45f; float px = x + (float) Math.sin(a) * d, py = sy - (float) Math.cos(a) * d; if (i == 0) s.moveTo(px, py); else s.lineTo(px, py); }
                s.close();
                p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(th.bg); c.drawCircle(x, sy, r * .16f, p);
                p.setColor(0xfff5c21b); c.drawPath(s, p);
            }
            p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(ink); p.setTypeface(Ui.ruqaa(getContext())); p.setTextAlign(android.graphics.Paint.Align.CENTER);
            p.setTextSize(r * .46f);
            float wide = Math.max(p.measureText(first), p.measureText(family));
            if (wide > r * 1.42f) p.setTextSize(r * .46f * r * 1.42f / wide);
            android.graphics.Rect a = new android.graphics.Rect(), b = new android.graphics.Rect();
            p.getTextBounds(first, 0, first.length(), a); p.getTextBounds(family, 0, family.length(), b);   // by what is drawn: this hand climbs and falls much
            float lift = 0;   // «العجمي»: the word climbs and leaves its alef far below: the alef goes up to the lam
            String rest = family.startsWith("ال") ? family.substring(1) : "";
            if (!rest.isEmpty()) {
                android.graphics.Rect e = new android.graphics.Rect(), f = new android.graphics.Rect();
                p.getTextBounds("ا", 0, 1, e); p.getTextBounds(rest, 0, rest.length(), f);
                lift = e.top - f.top;
                if (lift < r * .1f) lift = 0; else b.set(b.left, f.top, b.right, Math.max(f.bottom, Math.round(e.bottom - lift)));
            }
            float gap = family.isEmpty() ? 0 : r * .1f, top = y - (a.height() + gap + b.height()) / 2f;
            c.drawText(first, x, top - a.top, p);
            float base = top + a.height() + gap - b.top;
            if (lift == 0) { c.drawText(family, x, base, p); return; }
            float al = p.measureText("ا"), all = al + p.measureText(rest);
            c.drawText(rest, x - al / 2, base, p);
            c.drawText("ا", x + all / 2 - al / 2, base - lift, p);
        }
    }

    // ---------------------------------------------------------------- the favourites: «,id,id,» in the order they were chosen, first in the list
    private boolean fav(String id) { return !Guest.hidesSound(this) && Prefs.of(this).getString("lib_fav", "").contains("," + id + ","); }
    private JSONArray favourites(JSONArray all) {
        JSONArray out = new JSONArray();
        for (String id : (Guest.hidesSound(this) ? "" : Prefs.of(this).getString("lib_fav", "")).split(","))
            for (int i = 0; i < all.length(); i++) if (!id.isEmpty() && all.optJSONObject(i).optString("id").equals(id)) out.put(all.optJSONObject(i));
        for (int i = 0; i < all.length(); i++) if (!fav(all.optJSONObject(i).optString("id"))) out.put(all.optJSONObject(i));
        return out;
    }
    private void favour(String id) {
        if (Guest.hidesSound(this)) return;
        String s = Prefs.of(this).getString("lib_fav", "");
        boolean was = fav(id);
        s = was ? s.replace("," + id + ",", ",") : (s.isEmpty() ? "," : s) + id + ",";
        Prefs.put(this, "lib_fav", s.equals(",") ? "" : s);
        rec = favourites((PanelService.live != null ? PanelService.live.khatmaPlayer() : new Khatma(this)).reciters());
        build();
        if (people != null) for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(id)) people.from(i < 5 ? 0 : i);
        android.widget.Toast.makeText(this, was ? "أُزيل من المفضلة" : "صار في أول القائمة", android.widget.Toast.LENGTH_SHORT).show();
    }

    private Listen listen() { return PanelService.live != null ? PanelService.live.libraryPlayer() : null; }
    private String chosen() {
        String id = Prefs.of(this).getString("lib_reciter", "");
        return id.isEmpty() ? "asim-luhaidan" : id;
    }

    private void build() {
        if (disc != null) { roundReciters(); return; }
        reciters.removeAllViews();
        rows.clear();
        for (int i = 0; i < rec.length(); i++) {
            JSONObject r = rec.optJSONObject(i);
            final String id = r.optString("id"), name = r.optString("name"), server = r.optString("server");
            boolean on = id.equals(chosen());
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = chip(fav(id) ? "★ " + name : name, on, () -> { Prefs.put(this, "lib_reciter", id); build(); });
            t.setOnLongClickListener(v -> { favour(id); return true; });   // no room for a star of its own beside the names
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            row.addView(t, tl);
            // «تنزيل الكل»: an arrow, its progress («٢٣/١١٤») while it runs, a tick when all are here
            LinearLayout dl = iconCell(Ui.Icon.DOWNLOAD);
            TextView prog = Ui.text(this, 17, Ui.medium(this), th.sand);
            prog.setVisibility(View.GONE);
            dl.addView(prog);
            dl.setOnClickListener(v -> download(r, id, name, server));
            row.addView(dl, cellLp());
            LinearLayout del = iconCell(Ui.Icon.TRASH);
            del.setOnClickListener(v -> delete(id, name));
            row.addView(del, cellLp());
            rows.add(new Object[]{id, prog, del, dl.getChildAt(0), Khatma.total(r)});
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.bottomMargin = 10;
            reciters.addView(row, l);
        }
        surahs.removeAllViews();
        for (int i = 0; i < sur.length(); i++) {
            final int s = i + 1;
            final String name = sur.optJSONObject(i).optString("name");
            TextView t = chip(Ui.ar(s) + ". " + name, false, () -> play(s, name));
            t.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams l = new GridLayout.LayoutParams();
            l.width = 0;
            l.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            l.setMargins(5, 5, 5, 5);
            surahs.addView(t, l);
            surahViews[i] = t;
        }
        keptFor = "";
        refresh();
    }

    private void play(int s, String name) {
        PanelService ps = PanelService.live;
        if (ps == null) return;
        JSONObject r = null;
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(chosen())) r = rec.optJSONObject(i);
        if (r == null) return;
        if (!Khatma.has(r, s)) { android.widget.Toast.makeText(this, "سورة " + name + " ليست بصوت " + r.optString("name") + " في mp3quran.net", android.widget.Toast.LENGTH_SHORT).show(); return; }
        ps.listen(r.optString("id"), r.optString("name"), r.optString("server"), s, name);
        refresh();
    }

    /** A gold frame around each surah of the chosen reciter that is on the screen (it plays without the internet). */
    private void frames() {
        String id = chosen();
        JSONObject chosenR = null;
        for (int i = 0; i < rec.length(); i++) if (rec.optJSONObject(i).optString("id").equals(id)) chosenR = rec.optJSONObject(i);
        boolean all = !id.equals(keptFor);
        keptFor = id;
        for (int i = 0; i < surahViews.length; i++) {
            TextView t = surahViews[i];
            if (t == null) continue;
            t.setAlpha(chosenR == null || Khatma.has(chosenR, i + 1) ? 1f : .3f);   // not by this reciter
            boolean k = LibStore.has(this, id, i + 1);
            if (!all && k == kept[i]) continue;
            kept[i] = k;
            t.setBackground(k ? Ui.box(th.panel, th.sand, 14, 4) : Ui.box(th.panel, th.line, 14));
        }
    }

    private LinearLayout iconCell(int kind) {
        LinearLayout cell = new LinearLayout(this);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(14, 10, 14, 10);
        cell.setBackground(Ui.box(th.panel, th.line, 14));
        cell.addView(new Ui.Icon(this, kind, th.sand), new LinearLayout.LayoutParams(40, 40));
        return cell;
    }
    private LinearLayout.LayoutParams cellLp() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -1);
        l.setMarginStart(8);
        return l;
    }

    /** All 114 surahs of a reciter onto the screen, after saying how much room it needs; pressed again, it stops. */
    private void download(JSONObject r, String id, String name, String server) {
        if (LibStore.running.containsKey(id)) { LibStore.downloadAll(this, id, name, server, r); refresh(); return; }
        if (LibStore.count(this, id) >= Khatma.total(r)) { android.widget.Toast.makeText(this, "تلاوات " + name + " كاملة على الشاشة", android.widget.Toast.LENGTH_SHORT).show(); return; }
        new android.app.AlertDialog.Builder(this)
                .setTitle("تنزيل تلاوات " + name)
                .setMessage("تُنزَّل السور الـ١١٤ لتعمل بلا إنترنت، في المكتبة والختمة. تأخذ عادة بين نصف غيغابايت وغيغابايتين بحسب القارئ، "
                        + "ومن باقة الجوال إن كانت الشاشة متصلة به. المتاح على الشاشة: " + LibStore.gb(LibStore.free(this)) + ".")
                .setPositiveButton("نزّل", (d, w) -> { LibStore.downloadAll(this, id, name, server, r); refresh(); })
                .setNegativeButton("لا", null).show();
    }
    private void delete(String id, String name) {
        if (Guest.on(this)) { android.widget.Toast.makeText(this, "الحذف متوقف في وضع الضيف", android.widget.Toast.LENGTH_SHORT).show(); return; }
        new android.app.AlertDialog.Builder(this)
                .setTitle("حذف تلاوات " + name)
                .setMessage("تُحذف من الشاشة " + Ui.ar(LibStore.count(this, id)) + " سورة (" + LibStore.gb(LibStore.bytes(this, id)) + "). تبقى تعمل عبر الإنترنت.")
                .setPositiveButton("احذف", (d, w) -> { LibStore.delete(this, id); refresh(); })
                .setNegativeButton("لا", null).show();
    }

    private void refresh() {
        if (disc != null) { roundRefresh(); return; }
        Listen l = listen();
        boolean on = l != null && l.on();
        now.setText(on ? (l.episode() ? l.surah : "سورة " + l.surah) + "، " + l.reciter + (l.paused() ? " (موقوفة)" : "") : "اختر القارئ ثم السورة");
        bar.update();
        String[] last = l == null ? null : l.last();
        resume.setVisibility(last == null ? View.GONE : View.VISIBLE);
        if (last != null) resume.setText(l.lastEpisode().isEmpty() ? "▶  تابع سورة " + last[0] + " بصوت " + last[1] + " من " + last[2]
                : "▶  تابع " + last[1] + ": " + PodcastActivity.label(last[0]) + " من " + last[2]);
        space.setText("الإطار الذهبي: تعمل بلا إنترنت.  ضغطة مطولة على القارئ: مفضلة.  المتاح على الشاشة " + LibStore.gb(LibStore.free(this)));
        frames();
        for (Object[] r : rows) {   // each reciter's download: its progress, a tick when complete; the bin when there is something
            String id = (String) r[0];
            Integer at = LibStore.running.get(id);
            int have = LibStore.count(this, id);
            TextView prog = (TextView) r[1];
            Ui.Icon icon = (Ui.Icon) r[3];
            prog.setVisibility(at != null ? View.VISIBLE : View.GONE);
            int total = (Integer) r[4];
            if (at != null) prog.setText(Ui.ar(have) + "/" + Ui.ar(total));
            icon.setVisibility(at != null ? View.GONE : View.VISIBLE);
            if (at == null) icon.set(have >= total ? Ui.Icon.DONE : Ui.Icon.DOWNLOAD, th.sand);
            ((View) r[2]).setVisibility(have > 0 || at != null ? View.VISIBLE : View.INVISIBLE);
        }
    }
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); h.postDelayed(this, 1000); } };
    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private TextView chip(String text, boolean on, Runnable r) {
        TextView t = Ui.text(this, 22, Ui.medium(this), on ? th.sandInk : th.fg);
        t.setText(text);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(22, 14, 22, 14);
        t.setBackground(on ? Ui.box(th.sand, 0, 14) : Ui.box(th.panel, th.line, 14));
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(10);
        t.setLayoutParams(l);
        return t;
    }
}
