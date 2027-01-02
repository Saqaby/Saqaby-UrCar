package sa.urcar.home;

/** What changes slowly and is worth a line in «لماذا حدث هذا؟»: looked at with the service's own second, no timer of its own. */
final class Watch {
    private final PanelService s;
    Watch(PanelService s) { this.s = s; }

    private boolean gpsLost, limitWas, limitSaid;
    private long limitGoneAt;
    private String dust = "";

    void tick(long now) {
        gps(now); limit(now); mosque(now); dusty(now);
    }
    private void gps(long now) {
        Motion m = s.m;
        if (m.lost(now)) { if (!gpsLost && now - m.fixAt > 15_000) { gpsLost = true; Why.note(s, "gps", "تظهر السرعة «—»", "انقطعت إشارة GPS والسيارة تسير، فلا يُعرف هل توقفت"); } }
        else if (gpsLost && m.fresh(now)) { gpsLost = false; Why.note(s, "gps", "عادت السرعة والاتجاه", "عادت إشارة GPS"); }
    }
    /** Gone for ten seconds while moving: said, with the reason. */
    private void limit(long now) {
        if (s.limitNow() > 0) { limitWas = true; limitGoneAt = 0; limitSaid = false; return; }
        if (!limitWas || limitSaid) return;
        if (limitGoneAt == 0) { limitGoneAt = now; return; }
        if (now - limitGoneAt < 10_000) return;
        limitSaid = true;
        if (!Prefs.of(s).getBoolean("limit_on", true)) return;   // turned off by hand: no decision of ours
        if (s.m.moving(now)) Why.note(s, "limit", "اختفى حد السرعة", "لا بيانات موثوقة لحد هذا الطريق في الخريطة المحفوظة");
        else if (s.m.lost(now)) Why.note(s, "limit", "اختفى حد السرعة", "لا موقع حديث: انقطعت إشارة GPS");
        else limitWas = false;   // standing: nothing to explain
    }
    private void mosque(long now) {
        if (s.nearAdhan(now) && s.m.lost(now) && now - s.m.fixAt > 15_000) Why.note(s, "mosque", "لم يظهر المسجد القريب", "لا موقع حديث: انقطعت إشارة GPS");
    }
    private void dusty(long now) {
        String d = s.dusty(now) ? "y" : "n";
        if (d.equals("y") && dust.equals("n")) Why.note(s, "alert", "ظهر تنبيه الغبار", "الغبار مرتفع والرؤية دون ٥ كم، بلا مطر ولا ضباب");
        dust = d;
    }
}
