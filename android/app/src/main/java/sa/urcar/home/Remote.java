package sa.urcar.home;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * «جوال الراكب»: one phone, on the same Wi-Fi, chooses what is heard and offers a destination, from a page this app
 * serves itself (RemoteServer). It exists only from the moment the owner opens it until it is ended, by a touch, by
 * itself, or by the guest's mode.
 *
 * The secret is in the picture on the screen only: it is the part of the link after «#», which a browser never sends.
 * Each request is signed with a key made from it (HMAC-SHA256) and numbered, so one who listens to the Wi-Fi can neither
 * join, nor send, nor send again. What a phone may ask for is the short list in answer(), and nothing else is there:
 * no file, no setting, no place, no trip, no khatma's place, no app.
 */
final class Remote {
    static final long LIFE_MS = 3 * 3600_000L, QUIET_MS = 10 * 60_000L, OPEN_MS = 5 * 60_000L;
    static final int MOST = 20;
    /** The session there is; null: no server, nothing listens. */
    static Remote live;

    static final class Ride { String id, name, server, title; int surah; JSONObject json() throws Exception { return new JSONObject().put("t", title).put("by", name); } }

    final String host, secret;
    int port;
    private final Context c;
    private final RemoteServer server;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final long since = now();
    Runnable changed = () -> { };

    private String nonce = "";               // the phone that asks, or that was let in
    private byte[] key;                      // set once it was let in
    private long count, heardAt = now();
    private int bad;
    boolean refused;
    long seenAt;                             // the page was opened by some phone (0: none has reached the screen)
    final List<Ride> queue = new ArrayList<>();
    /** What the passenger offers, waiting for the driver: {the words, «lat,lon» or ""}. */
    String[] wish; long wishAt;
    private String answer = "";              // what became of the last one

    static long now() { return android.os.SystemClock.elapsedRealtime(); }

    private Remote(Context a, String host) throws Exception {
        c = a.getApplicationContext(); this.host = host;
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        secret = hex(b);
        server = new RemoteServer(this, InetAddress.getByName(host), page(c));
        port = server.port;
    }
    /** null, or why it cannot be. On the main thread; only from the screen's own page. */
    static String open(Context c) {
        if (live != null) return null;
        if (Guest.on(c) || PanelService.live == null) return "لا يعمل الآن";
        String at = here();
        if (at == null) return "الشاشة ليست على شبكة Wi-Fi";
        try { live = new Remote(c, at); live.h.postDelayed(live.watch, 15_000); return null; } catch (Exception e) { return "تعذّر فتح الاتصال: " + e.getClass().getSimpleName(); }
    }
    static void end() {
        Remote r = live;
        if (r == null) return;
        live = null;
        r.h.removeCallbacksAndMessages(null);
        r.server.close();
        r.queue.clear();
        r.wish = null; r.key = null;
        r.changed.run();
    }
    /** Ends itself: the code not used, the phone gone, its time over, the network left. */
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (live != Remote.this) return;
            long t = now();
            String at = here();
            if (t - since > LIFE_MS || t - heardAt > (key == null ? OPEN_MS : QUIET_MS) || !host.equals(at)) { end(); return; }
            if (wish != null && t - wishAt > 3 * 60_000L) { wish = null; answer = "لم يُجب السائق"; changed.run(); }
            h.postDelayed(this, 15_000);
        }
    };

    /** The screen's own address on a Wi-Fi (joined, or made by it); never the SIM's. */
    static String here() {
        if (test != null) return test;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || !n.getName().matches("(wlan|ap|swlan|softap|wifi)\\d*.*")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        } catch (Exception ignored) { }
        return null;
    }
    static String test;   // the tests' own address

    long heard() { return heardAt; }
    String link() { return "http://" + host + ":" + port + "/#" + secret; }
    boolean asks() { return key == null && !nonce.isEmpty(); }
    boolean on() { return key != null; }
    /** The four digits both show, so the phone let in is the one in the hand. */
    String digits() { return nonce.isEmpty() ? "" : four(secret, nonce); }
    static String four(String secret, String nonce) { return String.format(java.util.Locale.US, "%04d", Integer.parseInt(mac(bytes(secret), "code|" + nonce).substring(0, 6), 16) % 10000); }
    void allow(boolean yes) {
        if (!asks()) return;
        if (yes) { key = bytes(mac(bytes(secret), "key|" + nonce)); count = 0; heardAt = now(); Why.note(c, "rider", "اتصل جوال الراكب", "سمحت له من الشاشة"); changed.run(); }
        else { refused = true; changed.run(); h.postDelayed(Remote::end, 4000); }   // the phone hears «no» first
    }

    // ---------------------------------------------------------------- the phone's words
    static byte[] bytes(String s) { return s.getBytes(java.nio.charset.StandardCharsets.UTF_8); }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16)); return s.toString(); }
    static String mac(byte[] key, String s) {
        try { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256")); return hex(m.doFinal(bytes(s))); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static boolean same(String a, String b) { return MessageDigest.isEqual(bytes(a), bytes(b)); }
    private String no(String why) throws Exception { return new JSONObject().put("e", why).toString(); }

    /** A request's body, on the main thread; null: not one of ours. */
    String hear(String path, String body) throws Exception {
        if (live != this) return null;
        JSONObject j = new JSONObject(body);
        if (path.equals("/p") || path.equals("/w")) {
            String n = j.optString("n"), what = path.equals("/p") ? "pair|" : "wait|";
            if (!n.matches("[0-9a-f]{32}") || !same(j.optString("h"), mac(bytes(secret), what + n))) return wrong();
            if (!nonce.isEmpty() && !nonce.equals(n)) return no("busy");
            if (nonce.isEmpty()) { if (what.equals("wait|")) return no("gone"); nonce = n; heardAt = now(); changed.run(); }
            return new JSONObject().put("s", key != null ? "yes" : refused ? "no" : "wait").toString();
        }
        if (!path.equals("/a")) return null;
        String said = j.optString("b"); long i = j.optLong("i");
        if (key == null || !same(j.optString("h"), mac(key, i + "|" + said))) return wrong();
        if (i <= count) return no("old");
        count = i; heardAt = now(); bad = 0;
        JSONObject r = answer(new JSONObject(said));
        return r == null ? no("?") : r.toString();
    }
    private String wrong() throws Exception { if (++bad >= 20) { h.post(Remote::end); Why.note(c, "rider", "أُنهي اتصال الراكب", "طلبات كثيرة غير صحيحة"); } return no("no"); }

    private Khatma book() { return PanelService.live.khatmaPlayer(); }
    private JSONObject reciter(String id) { JSONArray a = book().reciters(); for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optString("id").equals(id)) return a.optJSONObject(i); return null; }

    /** All that can be asked. */
    private JSONObject answer(JSONObject q) throws Exception {
        PanelService s = PanelService.live;
        if (s == null || Guest.on(c)) { h.post(Remote::end); return null; }
        JSONObject r = new JSONObject();
        switch (q.optString("c")) {
            case "now": return state();
            case "reciters": {
                JSONArray a = new JSONArray(), all = book().reciters();
                for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); JSONObject x = new JSONObject().put("id", o.optString("id")).put("t", o.optString("name")); if (o.has("surahs")) x.put("s", o.optJSONArray("surahs")); a.put(x); }
                JSONArray n = new JSONArray();
                for (int i = 1; i <= 114; i++) n.put(book().name(i));
                return r.put("reciters", a).put("surahs", n);
            }
            case "shows": {
                JSONArray a = new JSONArray(), all = shows();
                for (int i = 0; i < all.length(); i++) a.put(new JSONObject().put("t", all.optJSONObject(i).optString("name")).put("by", all.optJSONObject(i).optString("by")));
                return r.put("shows", a);
            }
            case "episodes": {
                JSONObject sh = shows().optJSONObject(q.optInt("i", -1));
                if (sh == null) return null;
                JSONArray parts = new JSONArray(), all = sh.optJSONArray("parts");
                for (int p = 0; all != null && p < all.length(); p++) {
                    JSONArray e = new JSONArray(), from = all.optJSONObject(p).optJSONArray("episodes");
                    for (int k = 0; from != null && k < from.length(); k++) e.put(PodcastActivity.name(from.optJSONObject(k)));
                    parts.put(new JSONObject().put("t", all.optJSONObject(p).optString("name")).put("e", e));
                }
                return r.put("parts", parts);
            }
            case "play": case "add": {
                Ride x = ride(q);
                if (x == null) return null;
                if (q.optString("c").equals("add") && s.libraryPlayer().on()) { if (queue.size() >= MOST) return r.put("e", "القائمة ممتلئة"); queue.add(x); changed.run(); return state(); }
                String no = s.busyVoice();
                if (no != null) return r.put("e", no);
                play(x);
                return state();
            }
            case "pause": { String no = s.busyVoice(); if (no != null) return r.put("e", no); if (s.libraryPlayer().on()) s.libraryPlayer().toggle(); return state(); }
            case "next": { String no = s.busyVoice(); if (no != null) return r.put("e", no); if (!queue.isEmpty()) play(queue.remove(0)); return state(); }
            case "drop": { int i = q.optInt("i", -1); if (i >= 0 && i < queue.size()) queue.remove(i); changed.run(); return state(); }
            case "go": {
                String t = q.optString("t").replaceAll("\\p{Cntrl}", " ").trim();
                if (t.isEmpty() || t.length() > 300) return r.put("e", "اكتب اسم المكان، أو الصق إحداثياته");
                if (wish != null) return r.put("e", "اقتراح سابق ينتظر السائق");
                String at = point(t);
                if (at.isEmpty() && t.contains("://")) return r.put("e", "هذا الرابط لا يحمل إحداثيات. اكتب اسم المكان بدله");
                if (at.isEmpty() && t.length() > 80) return r.put("e", "الاسم طويل");
                wish = new String[]{at.isEmpty() ? t : "مكان على الخريطة", at}; wishAt = now(); answer = "";
                changed.run();
                return state();
            }
            case "bye": h.post(Remote::end); return r.put("ok", 1);
            default: return null;
        }
    }
    private JSONArray all;   // the app's own podcasts, not the ones the owner added here
    private JSONArray shows() { if (all == null) all = PodcastActivity.own(c); return all; }
    private Ride ride(JSONObject q) {
        Ride x = new Ride();
        if (q.has("show")) {
            JSONObject sh = shows().optJSONObject(q.optInt("show", -1)), p = sh == null || sh.optJSONArray("parts") == null ? null : sh.optJSONArray("parts").optJSONObject(q.optInt("part", -1)),
                    e = p == null || p.optJSONArray("episodes") == null ? null : p.optJSONArray("episodes").optJSONObject(q.optInt("e", -1));
            if (e == null) return null;
            x.id = e.optString("id"); x.name = sh.optString("name"); x.server = e.optString("url"); x.title = PodcastActivity.name(e); x.surah = -1;
            return x;
        }
        JSONObject o = reciter(q.optString("r")); int s = q.optInt("s");
        if (o == null || s < 1 || s > 114 || !Khatma.has(o, s)) return null;
        x.id = o.optString("id"); x.name = o.optString("name"); x.server = o.optString("server"); x.surah = s; x.title = book().name(s);
        return x;
    }
    private void play(Ride x) {
        PanelService s = PanelService.live;
        s.libraryPlayer().lend();
        if (x.surah < 0) s.listenEpisode(x.id, x.name, x.server, x.title); else s.listen(x.id, x.name, x.server, x.surah, x.title);
        changed.run();
    }
    /** What played came to its end: the next that waits. */
    void ended() { if (queue.isEmpty() || PanelService.live == null || PanelService.live.busyVoice() != null) return; play(queue.remove(0)); }

    private JSONObject state() throws Exception {
        Listen l = PanelService.live.libraryPlayer();
        JSONObject r = new JSONObject();
        boolean mine = l.on() && l.passing();   // what the owner plays by himself is said to play, not what it is
        if (l.on()) r.put("t", mine ? (l.episode() ? l.surah : "سورة " + l.surah) : "مقطع اختاره السائق").put("by", mine ? l.reciter : "").put("p", l.paused()).put("wait", l.fetching);
        else r.put("k", book().on ? 1 : 0);
        JSONArray a = new JSONArray();
        for (Ride x : queue) a.put(x.json());
        return r.put("q", a).put("wish", wish == null ? "" : wish[0]).put("ans", answer);
    }

    // ---------------------------------------------------------------- the destination
    /** «26.43,50.10» alone or within a map's long link; "": no point in it. */
    static String point(String t) {
        String s = t;
        try { s = java.net.URLDecoder.decode(t.replace("+", " "), "UTF-8"); } catch (Exception ignored) { }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:^|[@=/:\\s])(-?\\d{1,2}\\.\\d{3,})\\s*[,،]\\s*(-?\\d{1,3}\\.\\d{3,})").matcher(s);
        java.util.regex.Matcher d = java.util.regex.Pattern.compile("!3d(-?\\d{1,2}\\.\\d{3,})!4d(-?\\d{1,3}\\.\\d{3,})").matcher(s);   // the place's own point, before the map's middle
        java.util.regex.Matcher g = d.find() ? d : m.find() ? m : null;
        if (g == null) return "";
        double la = Double.parseDouble(g.group(1)), lo = Double.parseDouble(g.group(2));
        return Math.abs(la) > 85 || Math.abs(lo) > 180 ? "" : String.format(java.util.Locale.US, "%.6f,%.6f", la, lo);
    }
    /** The driver's answer. */
    void wish(boolean yes) {
        String[] w = wish;
        if (w == null) return;
        wish = null;
        answer = yes ? "وافق السائق على الوجهة" : "لم يوافق السائق";
        if (yes && PanelService.live != null) {
            Why.note(c, "rider", "بدأ مسار من الراكب", "وافقت عليه من الشاشة");
            if (w[1].isEmpty()) PanelService.live.goToName(w[0]);
            else { String[] p = w[1].split(","); PanelService.live.goTo(Double.parseDouble(p[0]), Double.parseDouble(p[1]), "وجهة الراكب"); }
        }
        changed.run();
    }

    private static byte[] page(Context c) throws Exception {
        try (java.io.InputStream in = c.getAssets().open("remote.html")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toByteArray();
        }
    }
    void reached() { if (seenAt == 0) { seenAt = now(); changed.run(); } }
}
