package sa.urcar.home;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The owner's own test builds. The repository is public, so a test build is published sealed: app-apk.yml seals it
 * (tools/Sealer.java) to the public point below, and only the number that point was made from opens it. The number is
 * written nowhere here. tools/new-code.py makes another. Nothing of Android in this class: the workflows compile it too.
 *
 * The file: «URC1», the sender's point (65), the content's key for the owner (48), the same for promote.yml (12 + 48),
 * the content (AES-CTR), and an HMAC of all that is before it (32).
 */
final class Sealed {
    private Sealed() {}
    static final String OWNER = "04ab55f382c1629652363d335c2cbbb8860cd841112c40b5243bef188d0a2d179f1f383fadab7f3b8c2c21b1360edac9a485229206cbd5cd987236c14c6754b5c9";
    static final String SALT = "UrCar test channel 1";
    static final int ROUNDS = 200_000, DIGITS = 16, HEAD = 4 + 65 + 48 + 60, TAG = 32;
    static final byte[] MAGIC = {'U', 'R', 'C', '1'};

    /** The digits of a number typed any way: Arabic or not, with spaces or dashes. */
    static String digits(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (Character.digit(c, 10) >= 0) b.append((char) ('0' + Character.digit(c, 10)));
        return b.toString();
    }
    /** The key a number makes, in hex, or null when it is not the owner's number. Takes a second or more: not on the main thread. */
    static String key(String typed) throws Exception {
        String code = digits(typed);
        if (code.length() != DIGITS) return null;
        byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(code.toCharArray(), SALT.getBytes("UTF-8"), ROUNDS, 256)).getEncoded();
        String k = new BigInteger(1, raw).mod(curve().getOrder().subtract(BigInteger.ONE)).add(BigInteger.ONE).toString(16);
        return fits(k) ? k : null;
    }
    /** Whether the key is the pair of the point above: what it signs, the point confirms. */
    static boolean fits(String key) {
        try {
            byte[] what = SALT.getBytes("UTF-8");
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initSign(mine(key));
            s.update(what);
            byte[] signed = s.sign();
            s = Signature.getInstance("SHA256withECDSA");
            s.initVerify(point(bytes(OWNER)));
            s.update(what);
            return s.verify(signed);
        } catch (Exception e) { return false; }
    }
    /** Opens a sealed build with the owner's key. */
    static void open(File in, File out, String key) throws Exception {
        byte[] head = head(in), from = Arrays.copyOfRange(head, 4, 69);
        byte[] master = gcm(Cipher.DECRYPT_MODE, shared(mine(key), point(from), from), new byte[12], Arrays.copyOfRange(head, 69, 117));
        unseal(in, out, master);
    }

    // ---------------------------------------------------------------- shared with tools/Sealer.java
    static byte[] head(File in) throws Exception {
        byte[] head = new byte[HEAD];
        try (DataInputStream d = new DataInputStream(new FileInputStream(in))) { d.readFully(head); }
        if (!Arrays.equals(Arrays.copyOf(head, 4), MAGIC)) throw new IOException("ليس ملف تحديث");
        return head;
    }
    /** The HMAC first, over the whole file; only then is anything written. */
    static void unseal(File in, File out, byte[] master) throws Exception {
        long body = in.length() - HEAD - TAG;
        if (body <= 0) throw new IOException("الملف ناقص");
        Mac mac = mac(master);
        byte[] buf = new byte[65536], tag = new byte[TAG];
        try (DataInputStream d = new DataInputStream(new BufferedInputStream(new FileInputStream(in)))) {
            for (long left = in.length() - TAG; left > 0; ) { int n = (int) Math.min(left, buf.length); d.readFully(buf, 0, n); mac.update(buf, 0, n); left -= n; }
            d.readFully(tag);
        }
        if (!MessageDigest.isEqual(tag, mac.doFinal())) throw new IOException("الملف ناقص أو تالف");
        Cipher c = ctr(Cipher.DECRYPT_MODE, master);
        try (DataInputStream d = new DataInputStream(new BufferedInputStream(new FileInputStream(in))); OutputStream o = new BufferedOutputStream(new FileOutputStream(out))) {
            d.readFully(new byte[HEAD]);
            for (long left = body; left > 0; ) { int n = (int) Math.min(left, buf.length); d.readFully(buf, 0, n); byte[] x = c.update(buf, 0, n); if (x != null) o.write(x); left -= n; }
            byte[] x = c.doFinal();
            if (x != null) o.write(x);
        }
    }
    static Mac mac(byte[] master) throws Exception { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(hash("mac", master), "HmacSHA256")); return m; }
    /** The master is new for each build, so the counter may start at nought. */
    static Cipher ctr(int mode, byte[] master) throws Exception { Cipher c = Cipher.getInstance("AES/CTR/NoPadding"); c.init(mode, new SecretKeySpec(hash("enc", master), "AES"), new IvParameterSpec(new byte[16])); return c; }
    static byte[] gcm(int mode, byte[] key, byte[] iv, byte[] what) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        return c.doFinal(what);
    }
    /** What the two pairs have in common, bound to the sender's point (new for each build). */
    static byte[] shared(PrivateKey mine, PublicKey theirs, byte[] from) throws Exception {
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(mine);
        a.doPhase(theirs, true);
        return hash("wrap", a.generateSecret(), from, bytes(OWNER));
    }
    static byte[] hash(String what, byte[]... of) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        d.update(what.getBytes("UTF-8"));
        for (byte[] b : of) d.update(b);
        return d.digest();
    }
    /** The curve as a made pair tells it: not every Android gives it by name. */
    private static ECParameterSpec curve() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return ((ECPublicKey) g.generateKeyPair().getPublic()).getParams();
    }
    private static PrivateKey mine(String key) throws Exception { return KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(key, 16), curve())); }
    static PublicKey point(byte[] p) throws Exception {
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(new BigInteger(1, Arrays.copyOfRange(p, 1, 33)), new BigInteger(1, Arrays.copyOfRange(p, 33, 65))), curve()));
    }
    static byte[] bytes(String hex) {
        byte[] b = new byte[hex.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        return b;
    }
}
