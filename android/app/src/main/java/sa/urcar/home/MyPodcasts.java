package sa.urcar.home;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * «أضف بودكاست»: the podcasts a screen's own driver adds, kept on that screen only (the app's private storage: a file
 * per show in its files folder and their list in its preferences); nothing is sent to the app's repository or to any
 * server of ours, so no other screen sees them. A show is its public RSS feed, given as the feed's link, an Apple
 * Podcasts link (its feed from Apple's free lookup), or a YouTube playlist link: YouTube's sound cannot be played by
 * the app, so the playlist's title is looked for among the podcasts (Apple's free search) and the driver picks the
 * show. Episodes play from the feed's own links, as the shows that come with the app; each show is fetched again once
 * a day when the podcasts page opens.
 */
final class MyPodcasts {
    private MyPodcasts() {}

    private static final String LIST = "my_pods";
    static final long REFRESH_MS = 24 * 3600_000L;

    /** The shows added on this screen, as the page lists them («mine»: true). */
    static List<JSONObject> shows(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray ids = new JSONArray(Prefs.of(c).getString(LIST, "[]"));
            for (int i = 0; i < ids.length(); i++) {
                File f = file(c, ids.optString(i));
                if (f.length() > 0) out.add(new JSONObject(read(f)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    static void remove(Context c, String id) {
        try {
            JSONArray ids = new JSONArray(Prefs.of(c).getString(LIST, "[]")), keep = new JSONArray();
            for (int i = 0; i < ids.length(); i++) if (!ids.optString(i).equals(id)) keep.put(ids.optString(i));
            Prefs.put(c, LIST, keep.toString());
        } catch (Exception ignored) { }
        file(c, id).delete();
    }

    /** Fetches the feed and keeps the show on the screen; the show, or an exception with a message for the driver. */
    static JSONObject add(Context c, String feed) throws Exception {
        String id = "u" + Integer.toHexString(feed.hashCode());
        JSONObject s = fetch(feed, id);
        write(file(c, id), s.toString());
        JSONArray ids = new JSONArray(Prefs.of(c).getString(LIST, "[]"));
        boolean have = false;
        for (int i = 0; i < ids.length(); i++) if (ids.optString(i).equals(id)) have = true;
        if (!have) { ids.put(id); Prefs.put(c, LIST, ids.toString()); }
        return s;
    }

    /** The shows fetched more than a day ago, fetched again (on a thread). True when one changed. */
    static boolean refreshOld(Context c) {
        boolean changed = false;
        for (JSONObject s : shows(c)) {
            if (System.currentTimeMillis() - s.optLong("fetched") < REFRESH_MS) continue;
            try { write(file(c, s.optString("id")), fetch(s.optString("feed"), s.optString("id")).toString()); changed = true; }
            catch (Exception ignored) { }   // offline, or the feed gone for now: the episodes already kept stay
        }
        return changed;
    }

    // ------------------------------------------------------------------ what the driver pasted
    static boolean youtube(String link) { return link.contains("youtube.com/") || link.contains("youtu.be/"); }

    /** An Apple Podcasts link's feed, or the link itself (an RSS feed). */
    static String feedOf(String link) throws Exception {
        Matcher m = Pattern.compile("podcasts\\.apple\\.com/.*?id(\\d+)").matcher(link);
        if (!m.find()) return link;
        JSONArray r = new JSONObject(get("https://itunes.apple.com/lookup?id=" + m.group(1))).optJSONArray("results");
        String f = r != null && r.length() > 0 ? r.optJSONObject(0).optString("feedUrl") : "";
        if (f.isEmpty()) throw new Exception("لم أجد رابط هذا البودكاست في Apple Podcasts");
        return f;
    }

    /** A YouTube playlist's title (from YouTube's public feed of it), without «(اكتملت السلسلة)» and the like. */
    static String playlistTitle(String link) throws Exception {
        Matcher m = Pattern.compile("[?&]list=([A-Za-z0-9_-]+)").matcher(link);
        if (!m.find()) throw new Exception("الرابط ليس قائمة تشغيل. انسخ رابط القائمة نفسها (فيه list=)");
        XmlPullParser p = android.util.Xml.newPullParser();
        p.setInput(new java.io.StringReader(get("https://www.youtube.com/feeds/videos.xml?playlist_id=" + m.group(1))));
        for (int e = p.getEventType(); e != XmlPullParser.END_DOCUMENT; e = p.next())
            if (e == XmlPullParser.START_TAG && "title".equals(p.getName()))
                return p.nextText().replaceAll("[(\\[（][^)\\]）]*[)\\]）]", " ").replaceAll("\\s+", " ").trim();
        throw new Exception("لم أقرأ اسم القائمة من يوتيوب");
    }

    /** The feeds already added on this screen. */
    static java.util.Set<String> feeds(Context c) {
        java.util.Set<String> f = new java.util.HashSet<>();
        for (JSONObject s : shows(c)) f.add(s.optString("feed"));
        return f;
    }

    /**
     * The shows whose name or whose author's name matches, from three directories at once: Apple Podcasts (free, no
     * key), Podcast Index (free, the app's key from the build: none, it is left out) and archive.org (free, no key:
     * the audio collections, after the podcasts). {name, by, feed, count, source} each, a show found twice kept once.
     * Nothing about the driver is sent: only the words searched for.
     */
    static List<String[]> search(String term) throws Exception {
        final List<String[]>[] got = new List[3];
        final Exception[] err = new Exception[3];
        Thread[] t = new Thread[3];
        for (int k = 0; k < 3; k++) {
            final int kk = k;
            t[k] = new Thread(() -> {
                try { got[kk] = kk == 0 ? apple(term) : kk == 1 ? podcastIndex(term) : archive(term); }
                catch (Exception e) { err[kk] = e; }
            });
            t[k].start();
        }
        for (Thread x : t) x.join(35000);
        List<String[]> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (List<String[]> l : got) {
            if (l == null) continue;
            for (String[] r : l) {
                String f = r[2].toLowerCase(java.util.Locale.US).replaceFirst("^https?://", "").replaceFirst("/+$", "");
                String n = (r[0] + "|" + r[1]).replaceAll("\\s+", "");
                if (seen.add(f) & seen.add(n)) out.add(r);
            }
        }
        if (out.isEmpty() && got[0] == null && got[1] == null && got[2] == null && err[0] != null) throw err[0];   // all failed: offline
        return out;
    }
    private static List<String[]> apple(String term) throws Exception {
        List<String[]> out = new ArrayList<>();
        JSONArray r = new JSONObject(get("https://itunes.apple.com/search?media=podcast&country=SA&limit=30&term=" + enc(term))).optJSONArray("results");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.optJSONObject(i);
            if (o.optString("feedUrl").isEmpty()) continue;
            out.add(new String[]{o.optString("collectionName"), o.optString("artistName"), o.optString("feedUrl"), String.valueOf(o.optInt("trackCount")), "Apple Podcasts"});
        }
        return out;
    }
    /** Podcast Index's search (its API: the key, the time and SHA-1 of key + secret + time in the headers). */
    private static List<String[]> podcastIndex(String term) throws Exception {
        List<String[]> out = new ArrayList<>();
        String key = BuildConfig.PI_KEY, secret = BuildConfig.PI_SECRET;
        if (key.isEmpty() || secret.isEmpty()) return out;
        String now = String.valueOf(System.currentTimeMillis() / 1000);
        byte[] d = java.security.MessageDigest.getInstance("SHA-1").digest((key + secret + now).getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (byte b : d) hex.append(String.format("%02x", b));
        java.util.Map<String, String> hd = new java.util.HashMap<>();
        hd.put("X-Auth-Date", now); hd.put("X-Auth-Key", key); hd.put("Authorization", hex.toString());
        JSONArray r = new JSONObject(get("https://api.podcastindex.org/api/1.0/search/byterm?max=30&q=" + enc(term), hd)).optJSONArray("feeds");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.optJSONObject(i);
            if (o.optString("url").isEmpty()) continue;
            out.add(new String[]{o.optString("title"), o.optString("author"), o.optString("url"), String.valueOf(o.optInt("episodeCount")), "Podcast Index"});
        }
        return out;
    }
    /** archive.org's audio items whose title or creator matches; the feed is «archive:<identifier>». */
    private static List<String[]> archive(String term) throws Exception {
        List<String[]> out = new ArrayList<>();
        String w = term.replaceAll("[\"():\\[\\]{}^~*?\\\\/!+-]", " ").replaceAll("\\s+", " ").trim();
        if (w.isEmpty()) return out;
        String q = "(title:(" + w + ") OR creator:(" + w + ")) AND mediatype:(audio)";
        JSONObject j = new JSONObject(get("https://archive.org/advancedsearch.php?fl[]=identifier&fl[]=title&fl[]=creator&rows=15&output=json&q=" + enc(q)));
        JSONArray r = j.optJSONObject("response") == null ? null : j.optJSONObject("response").optJSONArray("docs");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.optJSONObject(i);
            String c = o.opt("creator") instanceof JSONArray ? o.optJSONArray("creator").optString(0) : o.optString("creator");
            out.add(new String[]{o.optString("title"), c, "archive:" + o.optString("identifier"), "0", "أرشيف الإنترنت"});
        }
        return out;
    }
    private static String enc(String s) throws Exception { return java.net.URLEncoder.encode(s, "UTF-8"); }

    // ------------------------------------------------------------------ the feed
    private static JSONObject fetch(String feed, String id) throws Exception {
        if (feed.startsWith("archive:")) return fetchArchive(feed, id);
        XmlPullParser p = android.util.Xml.newPullParser();
        p.setInput(new java.io.StringReader(get(feed)));
        String name = "", by = "";
        List<JSONObject> eps = new ArrayList<>();
        JSONObject item = null;
        int order = 0;
        boolean allNumbered = true;
        java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", java.util.Locale.US);
        for (int e = p.getEventType(); e != XmlPullParser.END_DOCUMENT; e = p.next()) {
            if (e == XmlPullParser.START_TAG) {
                // Android's parser reads namespaces: iTunes' own tags by their namespace, named «itunes:…» here
                String t = "http://www.itunes.com/dtds/podcast-1.0.dtd".equals(p.getNamespace()) ? "itunes:" + p.getName() : p.getName();
                if ("item".equals(t)) { item = new JSONObject(); item.put("order", order++); }
                else if (item == null) {
                    if ("title".equals(t) && name.isEmpty()) name = p.nextText().trim();
                    else if ("itunes:author".equals(t) && by.isEmpty()) by = p.nextText().trim();
                }
                else if ("title".equals(t)) item.put("title", p.nextText().trim());
                else if ("guid".equals(t)) item.put("guid", p.nextText().trim());
                else if ("pubDate".equals(t)) { try { item.put("at", df.parse(p.nextText().trim()).getTime() / 1000); } catch (Exception ignored) { } }
                else if ("itunes:episode".equals(t)) { try { item.put("ep", Integer.parseInt(p.nextText().trim())); } catch (Exception ignored) { } }
                else if ("itunes:duration".equals(t)) item.put("dur", p.nextText().trim());
                else if ("enclosure".equals(t) && p.getAttributeValue(null, "url") != null) item.put("url", p.getAttributeValue(null, "url"));
            } else if (e == XmlPullParser.END_TAG && "item".equals(p.getName()) && item != null) {
                if (!item.optString("url").isEmpty()) { eps.add(item); if (!item.has("ep")) allNumbered = false; }
                item = null;
            }
        }
        if (eps.isEmpty()) throw new Exception("لا حلقات صوتية في هذا الرابط. تأكد أنه رابط بودكاست");
        // in order: by the feed's own episode numbers when every episode has a different one, else oldest first
        // (a feed lists the newest first, so the same date keeps the feed's order reversed)
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (JSONObject x : eps) if (allNumbered && !seen.add(x.optInt("ep"))) allNumbered = false;
        final boolean byNumber = allNumbered;
        Collections.sort(eps, (a, b) -> byNumber ? Integer.compare(a.optInt("ep"), b.optInt("ep"))
                : a.optLong("at") != b.optLong("at") ? Long.compare(a.optLong("at"), b.optLong("at")) : Integer.compare(b.optInt("order"), a.optInt("order")));
        JSONArray parts = new JSONArray();
        int per = 100;
        for (int i = 0; i < eps.size(); i += per) {
            JSONArray list = new JSONArray();
            for (int k = i; k < Math.min(i + per, eps.size()); k++) {
                JSONObject x = eps.get(k);
                String key = x.optString("guid", x.optString("url"));
                list.put(new JSONObject().put("id", id + "-" + Integer.toHexString(key.hashCode())).put("n", k + 1)
                        .put("title", x.optString("title", "الحلقة " + (k + 1))).put("url", x.optString("url")).put("dur", x.optString("dur")));
            }
            String pn = eps.size() <= per ? "الحلقات" : Ui.ar(i + 1) + "–" + Ui.ar(Math.min(i + per, eps.size()));
            parts.put(new JSONObject().put("name", pn).put("episodes", list));
        }
        return new JSONObject().put("id", id).put("name", name.isEmpty() ? "بودكاست" : name).put("by", by)
                .put("source", "أضفته أنت").put("feed", feed).put("mine", true).put("fetched", System.currentTimeMillis()).put("parts", parts);
    }

    /** An archive.org item: its own audio files (not the copies it makes), in the order of their numbers, else of their names. */
    private static JSONObject fetchArchive(String feed, String id) throws Exception {
        String item = feed.substring(8);
        JSONObject d = new JSONObject(get("https://archive.org/metadata/" + enc(item)));
        JSONArray fs = d.optJSONArray("files");
        List<JSONObject> eps = new ArrayList<>();
        for (int i = 0; fs != null && i < fs.length(); i++) {
            JSONObject f = fs.optJSONObject(i);
            String n = f.optString("name"), low = n.toLowerCase(java.util.Locale.US);
            if (!"original".equals(f.optString("source")) || !(low.endsWith(".mp3") || low.endsWith(".m4a") || low.endsWith(".ogg"))) continue;
            eps.add(f);
        }
        if (eps.isEmpty()) throw new Exception("لا ملفات صوتية في هذه المادة من الأرشيف");
        final Pattern num = Pattern.compile("(\\d+)");
        Collections.sort(eps, (a, b) -> {
            Matcher x = num.matcher(a.optString("name")), y = num.matcher(b.optString("name"));
            if (x.find() && y.find()) { int c = Long.compare(Long.parseLong(x.group(1)), Long.parseLong(y.group(1))); if (c != 0) return c; }
            return a.optString("name").compareTo(b.optString("name"));
        });
        JSONArray parts = new JSONArray();
        int per = 100;
        for (int i = 0; i < eps.size(); i += per) {
            JSONArray list = new JSONArray();
            for (int k = i; k < Math.min(i + per, eps.size()); k++) {
                JSONObject f = eps.get(k);
                String n = f.optString("name");
                String t = f.optString("title", "").replaceFirst("^\\d+[_\\s.-]*", "").trim();
                if (t.isEmpty()) t = n.replaceFirst("\\.[^.]+$", "").replace('_', ' ').trim();
                int sec = (int) f.optDouble("length", 0);
                StringBuilder path = new StringBuilder();
                for (String seg : n.split("/")) path.append(path.length() > 0 ? "/" : "").append(enc(seg).replace("+", "%20"));
                list.put(new JSONObject().put("id", id + "-" + Integer.toHexString(n.hashCode())).put("n", k + 1).put("title", t)
                        .put("url", "https://archive.org/download/" + item + "/" + path).put("dur", sec > 0 ? String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60) : ""));
            }
            parts.put(new JSONObject().put("name", eps.size() <= per ? "الحلقات" : Ui.ar(i + 1) + "–" + Ui.ar(Math.min(i + per, eps.size()))).put("episodes", list));
        }
        JSONObject md = d.optJSONObject("metadata");
        String name = md == null ? item : md.opt("title") instanceof JSONArray ? md.optJSONArray("title").optString(0) : md.optString("title", item);
        String by = md == null ? "" : md.opt("creator") instanceof JSONArray ? md.optJSONArray("creator").optString(0) : md.optString("creator", "");
        return new JSONObject().put("id", id).put("name", name).put("by", by).put("source", "أضفته أنت، من أرشيف الإنترنت")
                .put("feed", feed).put("mine", true).put("fetched", System.currentTimeMillis()).put("parts", parts);
    }

    // ------------------------------------------------------------------ the screen's own files
    private static File file(Context c, String id) { return new File(c.getFilesDir(), "mypod_" + id.replaceAll("[^A-Za-z0-9_-]", "_") + ".json"); }
    private static String read(File f) throws Exception {
        try (InputStream in = new java.io.FileInputStream(f)) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }
    private static void write(File f, String s) throws Exception {
        File part = new File(f.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) { out.write(s.getBytes("UTF-8")); }
        if (!part.renameTo(f)) throw new Exception("لم يُحفظ");
    }
    private static String get(String url) throws Exception { return get(url, null); }
    private static String get(String url, java.util.Map<String, String> headers) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        if (headers != null) for (java.util.Map.Entry<String, String> e : headers.entrySet()) h.setRequestProperty(e.getKey(), e.getValue());
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setInstanceFollowRedirects(true);
        h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) UrCar");
        int code = h.getResponseCode();
        if (code >= 400) { h.disconnect(); throw new Exception("لم يفتح الرابط (" + code + ")"); }
        try (InputStream in = h.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { h.disconnect(); }
    }
}
