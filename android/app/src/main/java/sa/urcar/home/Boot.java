package sa.urcar.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The screen starts: the service starts with it, whatever app comes to the front (a car screen often returns to the
 * last one: YouTube, the navigation). Before, it started only with the home screen, and the riding dhikr, the travel
 * du'a, the adhan and the rest waited for it, an hour at times.
 */
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try { PanelService.start(c); } catch (Exception ignored) { }
    }
}
