package sa.urcar.home;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * The city the car is in, offline: assets/cities.json, the Gulf's inhabited places with their Arabic names from
 * GeoNames (CC BY 4.0; src/cities_for_app.py). A place reaches as far as its size suggests (3 km for a town, 30 km
 * for Riyadh: 3 + √population / 60, at most 30), and the car is in the one whose reach it is deepest inside.
 */
final class Cities {
    double[] lat = new double[0], lon = new double[0], reach = new double[0];
    String[] name = new String[0];
    private String[] region = new String[0];   // «SA المنطقة الشرقية»

    Cities(Context c) {
        try (InputStream in = c.getAssets().open("cities.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            JSONObject all = new JSONObject(b.toString("UTF-8"));
            JSONArray a = all.getJSONArray("places"), g = all.optJSONArray("regions");
            int n = a.length();
            lat = new double[n]; lon = new double[n]; reach = new double[n]; name = new String[n]; region = new String[n];
            for (int i = 0; i < n; i++) {
                JSONArray e = a.getJSONArray(i);
                int k = e.optInt(4, -1);
                region[i] = g == null || k < 0 ? "" : g.getJSONArray(k).getString(0) + " " + g.getJSONArray(k).getString(1);
                name[i] = e.getString(0).equals("المدينة") ? "المدينة المنورة" : e.getString(0); lat[i] = e.getDouble(1); lon[i] = e.getDouble(2);
                reach[i] = Math.min(30, 3 + Math.sqrt(e.getDouble(3)) / 60);
            }
        } catch (Exception ignored) { }
    }

    /** The city at a place, or "" outside them all. */
    String at(double la, double lo) {
        String best = "";
        double depth = 1;
        for (int i = 0; i < name.length; i++) {
            if (Math.abs(lat[i] - la) > .3 || Math.abs(lon[i] - lo) > .35) continue;   // cheap first
            double d = Day.km(la, lo, lat[i], lon[i]) / reach[i];
            if (d < depth) { depth = d; best = name[i]; }
        }
        return best;
    }
    int find(String city) { for (int i = 0; i < name.length; i++) if (name[i].equals(city)) return i; return -1; }
    /** Its region with the country's letters before it, or "". */
    String region(String city) { int i = find(city); return i < 0 ? "" : region[i]; }
}
