package sa.urcar.home;

/**
 * How the car moves, as the GPS last told it: the one place that says «moving», «standing» or «not known». A lost signal
 * is not a car standing: one last heard of at 80 km/h (a tunnel, a covered car park) is «lost», and nobody may take it
 * for stopped from that alone.
 */
final class Motion {
    /** A fix older than this says nothing of now. */
    static final long FRESH_MS = 6000;
    static final int UNKNOWN = 0, STANDING = 1, SLOW = 2, MOVING = 3, LOST = 4;

    float kmh = -1, bearing = -1;   // as last heard; the bearing only while moving (below 5 km/h it wanders)
    float acc = -1;                 // the last fix's own idea of its error, in metres
    long fixAt;                     // when, by the screen's clock; 0: never
    long stoodAt;                   // since when it stands; 0: it moves, or was lost while moving

    boolean fresh(long now) { return fixAt > 0 && now - fixAt < FRESH_MS; }
    /** Lost while moving: neither its speed nor its stopping is known. */
    boolean lost(long now) { return fixAt > 0 && !fresh(now) && kmh >= 4; }
    boolean moving(long now) { return fresh(now) && kmh >= 10; }
    /** Known to stand: heard under 3 km/h now, or last heard of standing and nothing since (the GPS goes quiet in a car at rest). */
    boolean standing(long now) { return fixAt > 0 && (fresh(now) ? kmh < 3 : kmh < 4); }
    /** The speed to show, or -1: not known. */
    float speed(long now) { return fresh(now) ? kmh : fixAt == 0 || kmh >= 4 ? -1 : 0; }
    int state(long now) { return fixAt == 0 ? UNKNOWN : lost(now) ? LOST : moving(now) ? MOVING : standing(now) ? STANDING : SLOW; }
    /** Is the driver driving, as far as reading a page goes? Lost counts for ten minutes: a tunnel is not a place to read. */
    boolean driving(long now) { return fresh(now) ? kmh >= 5 : lost(now) && now - fixAt < 10 * 60_000L; }

    /** A fix with a speed; false: it says nothing (a fix without one, a moment after the car was moving). */
    boolean heard(android.location.Location l, long now) {
        if (!l.hasSpeed() && kmh >= 4 && now - fixAt < 30_000) return false;
        kmh = l.hasSpeed() ? l.getSpeed() * 3.6f : 0;
        acc = l.hasAccuracy() ? l.getAccuracy() : -1;
        return true;
    }
    /** After the trip has taken the fix in. */
    void took(android.location.Location l, long now) { bearing = l.hasBearing() && kmh >= 5 ? l.getBearing() : -1; fixAt = now; }
    /** Each second. */
    void tick(long now) { if (kmh >= 4) stoodAt = 0; else if (stoodAt == 0) stoodAt = now; }
}
