package sa.urcar.home;

import android.content.Context;
import android.os.Build;

/**
 * «أبلغ عن مشكلة»: what helps to find a fault on someone's screen, in a code the phone reads: it opens WhatsApp with the
 * words ready, and its owner chooses whom to send them to. The app itself sends nothing. Never in it: the place, the
 * trips, the names of places, any number of the device; of the last fault its kind and where in the app, not its words.
 */
final class Report {
    private Report() {}

    static String text(Context c) {
        StringBuilder b = new StringBuilder();
        String v;
        try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { v = "?"; }
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        b.append("UrCar ").append(v).append(" (").append(Prefs.of(c).getString("channel", "stable")).append(")\n");
        b.append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append(", ").append(m.widthPixels).append('x').append(m.heightPixels).append('\n');
        b.append(Ui.style).append(", ").append(Ui.palette).append(", ").append(Prefs.theme(c)).append(", ").append(Prefs.side(c)).append('\n');
        b.append("nav ").append(Prefs.nav(c)).append(", radio ").append(Prefs.radioSource(c)).append('\n');
        b.append("gps ").append(c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == 0 ? 1 : 0)
                .append(", notif ").append(NotiListener.allowed(c) ? 1 : 0).append(", over ").append(android.provider.Settings.canDrawOverlays(c) ? 1 : 0);
        if (!NotiListener.navSaid.isEmpty()) b.append("\nturn ").append(NotiListener.navSaid);
        b.append("\ndiag ").append(Diag.codes(c));
        String why = Why.recent(c);
        if (!why.isEmpty()) b.append("\nwhy ").append(why);
        String f = fault(Crash.last(c));
        if (!f.isEmpty()) b.append('\n').append(f);
        return b.toString();
    }
    /** «2026-12-22 19:14 NullPointerException Panel.java:120 Drive.java:33» */
    static String fault(String crash) {
        if (crash.isEmpty()) return "";
        String[] l = crash.split("\n");
        StringBuilder b = new StringBuilder("crash ").append(l[0].length() >= 16 ? l[0].substring(0, 16) : l[0]);
        if (l.length > 1) { String k = l[1].split("[:\\s]")[0]; b.append(' ').append(k.substring(k.lastIndexOf('.') + 1)); }
        int n = 0;
        for (String s : l) if (s.startsWith("at sa.urcar") && s.contains("(") && s.endsWith(")") && n++ < 4) b.append(' ').append(s, s.indexOf('(') + 1, s.length() - 1);
        return b.toString();
    }
    static String link(Context c) {
        try { return "https://wa.me/?text=" + java.net.URLEncoder.encode("مشكلة في «سيارتك»: \n\n" + text(c), "UTF-8").replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException e) { return "https://wa.me/"; }
    }
}
