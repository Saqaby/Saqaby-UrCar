package sa.urcar.home;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.Mac;

/**
 * For the workflows. seal: a test build that only the owner's number opens (see Sealed.java). open: promote.yml has no
 * such number, so the content's key is there a second time under a key made from the signing key, which only GitHub's secret holds.
 *   java -cp out sa.urcar.home.Sealer seal|open <keystore> <in> <out>
 */
public final class Sealer {
    public static void main(String[] a) throws Exception {
        byte[] ours = Sealed.hash("promote", Files.readAllBytes(new File(a[1]).toPath()));
        File in = new File(a[2]), out = new File(a[3]);
        if (a[0].equals("seal")) seal(in, out, ours);
        else {
            byte[] head = Sealed.head(in);
            Sealed.unseal(in, out, Sealed.gcm(Cipher.DECRYPT_MODE, ours, Arrays.copyOfRange(head, 117, 129), Arrays.copyOfRange(head, 129, 177)));
        }
    }
    static void seal(File in, File out, byte[] ours) throws Exception {
        SecureRandom r = new SecureRandom();
        byte[] master = new byte[32], iv = new byte[12];
        r.nextBytes(master); r.nextBytes(iv);
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair k = g.generateKeyPair();
        byte[] from = new byte[65];
        from[0] = 4;
        put(((ECPublicKey) k.getPublic()).getW().getAffineX(), from, 1);
        put(((ECPublicKey) k.getPublic()).getW().getAffineY(), from, 33);
        Mac mac = Sealed.mac(master);
        Cipher c = Sealed.ctr(Cipher.ENCRYPT_MODE, master);
        try (InputStream i = new FileInputStream(in); OutputStream o = new FileOutputStream(out)) {
            for (byte[] b : new byte[][]{Sealed.MAGIC, from, Sealed.gcm(Cipher.ENCRYPT_MODE, Sealed.shared(k.getPrivate(), Sealed.point(Sealed.bytes(Sealed.OWNER)), from), new byte[12], master),
                    iv, Sealed.gcm(Cipher.ENCRYPT_MODE, ours, iv, master)}) { o.write(b); mac.update(b); }
            byte[] buf = new byte[65536];
            for (int n; (n = i.read(buf)) > 0; ) { byte[] x = c.update(buf, 0, n); o.write(x); mac.update(x); }
            o.write(mac.doFinal());
        }
    }
    private static void put(BigInteger v, byte[] to, int at) {
        byte[] b = v.toByteArray();
        int n = Math.min(32, b.length);
        System.arraycopy(b, b.length - n, to, at + 32 - n, n);
    }
}
