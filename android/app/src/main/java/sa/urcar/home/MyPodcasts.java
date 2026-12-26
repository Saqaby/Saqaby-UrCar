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
 * The podcasts added on this screen by «أضف بودكاست» (versions 134 to 141; taken out since at the owner's wish: nothing
 * adds one now). Those already added stay, on that screen alone (a file per show, their list in the preferences): they
 * play, are fetched again once a day, and can be removed.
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

    // ------------------------------------------------------------------ the feed
    private static String enc(String s) throws Exception { return java.net.URLEncoder.encode(s, "UTF-8"); }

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
