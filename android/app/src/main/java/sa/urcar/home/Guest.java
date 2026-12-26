package sa.urcar.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.function.Consumer;

import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * «وضع الضيف»: for the workshop and the valet. While it is on, what is the owner's own (the home, the work, the places,
 * the trips, the guesses, the decisions' record, and by choice what was listened to) is neither shown nor kept, and it
 * ends with a number only. It covers this app's data, not Android nor the car's other apps.
 *
 * The number is never written: with it a key made in Android's keystore, which does not leave it, signs a text, and the
 * signature is kept. A screen whose keystore does not work gets PBKDF2 instead. The recovery code is always kept by
 * PBKDF2, so it does not fall with the keystore.
 */
final class Guest {
    private Guest() {}
    private static final String KEY = "urcar_guest";
    static final int OK = 0, WRONG = 1, WAIT = 2;

    static boolean on(Context c) { return Prefs.of(c).getBoolean("guest_on", false); }
    /** What was listened to is hidden as well (the khatma's place, «تابع», the favourites, the podcasts added here). */
    static boolean hidesSound(Context c) { return on(c) && Prefs.of(c).getBoolean("guest_sound", true); }
    /** The guest's trips are not kept, unless chosen. */
    static boolean skipsTrips(Context c) { return on(c) && !Prefs.of(c).getBoolean("guest_trips", false); }
    static boolean hasPin(Context c) { return Prefs.of(c).contains("guest_pin"); }

    static void enter(Context c) {
        if (!hasPin(c)) return;
        Prefs.of(c).edit().putBoolean("guest_on", true).commit();   // at once: the power may go the next moment
        if (PanelService.live != null) PanelService.live.guestChanged(true);
    }
    private static void leave(Context c) {
        Prefs.of(c).edit().putBoolean("guest_on", false).putInt("guest_bad", 0).remove("guest_until").commit();
        if (PanelService.live != null) PanelService.live.guestChanged(false);
    }

    // ---------------------------------------------------------------- the number
    /** Keeps the number (four digits or more) and answers with a new recovery code of ten digits, shown this once. */
    static void setPin(Context c, String pin, Consumer<String> code) {
        final Context app = c.getApplicationContext();
        Store.thread().post(() -> {
            SecureRandom r = new SecureRandom();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 10; i++) b.append((char) ('0' + r.nextInt(10)));
            byte[] salt = new byte[16], salt2 = new byte[16];
            r.nextBytes(salt); r.nextBytes(salt2);
            String kind = "ks", tag;
            try { newKey(); tag = sign(salt, pin); if (!tag.equals(sign(salt, pin))) throw new Exception(); }
            catch (Exception e) { kind = "pb"; tag = slow(salt, pin); }
            String rec = slow(salt2, b.toString());
            boolean kept = tag != null && rec != null && Prefs.of(app).edit().putString("guest_kind", kind).putString("guest_salt", b64(salt)).putString("guest_pin", tag)
                    .putString("guest_salt2", b64(salt2)).putString("guest_rec", rec).putInt("guest_bad", 0).remove("guest_until").commit();
            main(() -> code.accept(kept ? b.toString() : null));
        });
    }
    /** The number, or the recovery code (which also forgets the number: a new one is to be chosen). Right: the mode ends. */
    static void tryOut(Context c, String digits, boolean recovery, Consumer<Integer> answer) {
        final Context app = c.getApplicationContext();
        if (waitMs(app) > 0) { answer.accept(WAIT); return; }
        Store.thread().post(() -> {
            boolean right = matches(app, digits, recovery);
            main(() -> {
                if (right) {
                    leave(app);
                    if (recovery) forgetPin(app);
                    answer.accept(OK);
                } else { bad(app); answer.accept(waitMs(app) > 0 ? WAIT : WRONG); }
            });
        });
    }
    static void forgetPin(Context c) {
        Prefs.of(c).edit().remove("guest_pin").remove("guest_salt").remove("guest_kind").remove("guest_rec").remove("guest_salt2").commit();
        try { KeyStore k = KeyStore.getInstance("AndroidKeyStore"); k.load(null); k.deleteEntry(KEY); } catch (Exception ignored) { }
    }
    static boolean matches(Context c, String digits, boolean recovery) {
        SharedPreferences p = Prefs.of(c);
        String want = p.getString(recovery ? "guest_rec" : "guest_pin", ""), salt = p.getString(recovery ? "guest_salt2" : "guest_salt", "");
        if (want.isEmpty()) return false;
        try {
            byte[] s = Base64.decode(salt, Base64.NO_WRAP);
            String got = recovery || p.getString("guest_kind", "pb").equals("pb") ? slow(s, digits) : sign(s, digits);
            return got != null && MessageDigest.isEqual(got.getBytes("UTF-8"), want.getBytes("UTF-8"));
        } catch (Exception e) { return false; }
    }

    // ---------------------------------------------------------------- guessing: five tries, then a wait that grows
    private static final long[] WAITS = {30_000, 60_000, 5 * 60_000, 15 * 60_000, 60 * 60_000};
    private static long untilUp;   // by the time since the start, which the screen's clock settings do not move
    private static void bad(Context c) {
        int n = Prefs.of(c).getInt("guest_bad", 0) + 1;
        SharedPreferences.Editor e = Prefs.of(c).edit().putInt("guest_bad", n);
        if (n >= 5) {
            long w = WAITS[Math.min(n - 5, WAITS.length - 1)];
            untilUp = android.os.SystemClock.elapsedRealtime() + w;
            e.putLong("guest_until", System.currentTimeMillis() + w);
        }
        e.commit();
    }
    /** How long until the next try; it goes on over a restart. */
    static long waitMs(Context c) {
        long wall = Prefs.of(c).getLong("guest_until", 0) - System.currentTimeMillis();
        return Math.max(0, Math.max(Math.min(wall, WAITS[WAITS.length - 1]), untilUp - android.os.SystemClock.elapsedRealtime()));
    }

    // ---------------------------------------------------------------- the keys
    private static void newKey() throws Exception {
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN).build());
        g.generateKey();
    }
    private static String sign(byte[] salt, String digits) throws Exception {
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        Mac m = Mac.getInstance("HmacSHA256");
        m.init((SecretKey) k.getKey(KEY, null));
        m.update(salt);
        return b64(m.doFinal(digits.getBytes("UTF-8")));
    }
    private static String slow(byte[] salt, String digits) {
        try { return b64(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(digits.toCharArray(), salt, 60_000, 256)).getEncoded()); }
        catch (Exception e) { return null; }
    }
    private static String b64(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }
    private static void main(Runnable r) { new android.os.Handler(android.os.Looper.getMainLooper()).post(r); }
}
