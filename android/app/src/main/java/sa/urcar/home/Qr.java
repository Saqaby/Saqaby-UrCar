package sa.urcar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A QR code of some bytes (ISO/IEC 18004: byte mode, the least correction, any version), for the settings' «أبلغ عن مشكلة». */
final class Qr {
    private static final int[] ECC = {7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30};
    private static final int[] BLOCKS = {1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25};
    final int size;
    final boolean[][] on;   // [y][x]
    private final boolean[][] fixed;
    private final int ver;

    Qr(byte[] data) {
        int v = 1;
        while (v <= 40 && 4 + (v < 10 ? 8 : 16) + data.length * 8 > room(v) * 8) v++;
        if (v > 40) throw new IllegalArgumentException("too long for a QR code");
        ver = v; size = 17 + 4 * v;
        on = new boolean[size][size]; fixed = new boolean[size][size];
        // ---- the bits: the mode, the length, the bytes, the filling
        byte[] cw = new byte[room(v)];
        int[] at = {0};
        put(cw, at, 4, 4); put(cw, at, data.length, v < 10 ? 8 : 16);
        for (byte b : data) put(cw, at, b & 255, 8);
        at[0] = (Math.min(at[0] + 4, cw.length * 8) + 7) / 8 * 8;
        for (int pad = 0xEC; at[0] < cw.length * 8; pad ^= 0xEC ^ 0x11) put(cw, at, pad, 8);
        frame();
        zigzag(interleave(cw));
        int best = 0; long least = Long.MAX_VALUE;
        for (int m = 0; m < 8; m++) { mask(m); format(m); long p = penalty(); if (p < least) { least = p; best = m; } mask(m); }
        mask(best); format(best);
    }
    private static void put(byte[] to, int[] at, int val, int n) { for (int i = n - 1; i >= 0; i--, at[0]++) to[at[0] >> 3] |= (val >> i & 1) << (7 - (at[0] & 7)); }
    private static int raw(int v) {   // every module that is not a pattern
        int r = (16 * v + 128) * v + 64;
        if (v >= 2) { int a = v / 7 + 2; r -= (25 * a - 10) * a - 55; if (v >= 7) r -= 36; }
        return r;
    }
    private static int room(int v) { return raw(v) / 8 - ECC[v - 1] * BLOCKS[v - 1]; }

    // ---------------------------------------------------------------- the correction
    private static int mul(int x, int y) { int z = 0; for (int i = 7; i >= 0; i--) { z = z << 1 ^ (z >> 7) * 0x11D; z ^= (y >> i & 1) * x; } return z; }
    private byte[] interleave(byte[] d) {
        int n = BLOCKS[ver - 1], e = ECC[ver - 1], all = raw(ver) / 8, few = n - all % n, len = all / n;
        int[] gen = new int[e];
        gen[e - 1] = 1;
        for (int i = 0, root = 1; i < e; i++, root = mul(root, 2)) for (int j = 0; j < e; j++) { gen[j] = mul(gen[j], root); if (j + 1 < e) gen[j] ^= gen[j + 1]; }
        byte[][] bl = new byte[n][];
        for (int i = 0, k = 0; i < n; i++) {
            int dl = len - e + (i < few ? 0 : 1);
            byte[] b = new byte[len + 1];
            System.arraycopy(d, k, b, 0, dl);
            int[] rem = new int[e];
            for (int q = 0; q < dl; q++) {
                int f = (d[k + q] & 255) ^ rem[0];
                System.arraycopy(rem, 1, rem, 0, e - 1); rem[e - 1] = 0;
                for (int j = 0; j < e; j++) rem[j] ^= mul(gen[j], f);
            }
            for (int j = 0; j < e; j++) b[len + 1 - e + j] = (byte) rem[j];
            bl[i] = b; k += dl;
        }
        byte[] out = new byte[all];
        for (int i = 0, k = 0; i <= len; i++) for (int j = 0; j < n; j++) if (i != len - e || j >= few) out[k++] = bl[j][i];
        return out;
    }

    // ---------------------------------------------------------------- the modules
    private void set(int x, int y, boolean b) { on[y][x] = b; fixed[y][x] = true; }
    private void frame() {
        for (int i = 0; i < size; i++) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0); }
        for (int[] c : new int[][]{{3, 3}, {size - 4, 3}, {3, size - 4}})
            for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
                int x = c[0] + dx, y = c[1] + dy, r = Math.max(Math.abs(dx), Math.abs(dy));
                if (x >= 0 && x < size && y >= 0 && y < size) set(x, y, r != 2 && r != 4);
            }
        if (ver > 1) {
            int n = ver / 7 + 2, step = (ver * 8 + n * 3 + 5) / (n * 4 - 4) * 2;
            int[] p = new int[n];
            p[0] = 6;
            for (int i = n - 1, q = size - 7; i > 0; i--, q -= step) p[i] = q;
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                if (i == 0 && j == 0 || i == 0 && j == n - 1 || i == n - 1 && j == 0) continue;
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) set(p[i] + dx, p[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
        }
        format(0);
        if (ver >= 7) {
            int rem = ver;
            for (int i = 0; i < 12; i++) rem = rem << 1 ^ (rem >> 11) * 0x1F25;
            int bits = ver << 12 | rem;
            for (int i = 0; i < 18; i++) { boolean b = (bits >> i & 1) != 0; int a = size - 11 + i % 3, c = i / 3; set(a, c, b); set(c, a, b); }
        }
    }
    private void format(int mask) {
        int d = 1 << 3 | mask, rem = d;   // 1: the least correction
        for (int i = 0; i < 10; i++) rem = rem << 1 ^ (rem >> 9) * 0x537;
        int bits = (d << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) set(8, i, (bits >> i & 1) != 0);
        set(8, 7, (bits >> 6 & 1) != 0); set(8, 8, (bits >> 7 & 1) != 0); set(7, 8, (bits >> 8 & 1) != 0);
        for (int i = 9; i < 15; i++) set(14 - i, 8, (bits >> i & 1) != 0);
        for (int i = 0; i < 8; i++) set(size - 1 - i, 8, (bits >> i & 1) != 0);
        for (int i = 8; i < 15; i++) set(8, size - 15 + i, (bits >> i & 1) != 0);
        set(8, size - 8, true);
    }
    private void zigzag(byte[] d) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int v = 0; v < size; v++) for (int j = 0; j < 2; j++) {
                int x = right - j, y = (right + 1 & 2) == 0 ? size - 1 - v : v;
                if (!fixed[y][x] && i < d.length * 8) { on[y][x] = (d[i >> 3] >> (7 - (i & 7)) & 1) != 0; i++; }
            }
        }
    }
    private void mask(int m) {
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            if (fixed[y][x]) continue;
            int k = m == 0 ? (x + y) % 2 : m == 1 ? y % 2 : m == 2 ? x % 3 : m == 3 ? (x + y) % 3 : m == 4 ? (x / 3 + y / 2) % 2
                    : m == 5 ? x * y % 2 + x * y % 3 : m == 6 ? (x * y % 2 + x * y % 3) % 2 : ((x + y) % 2 + x * y % 3) % 2;
            on[y][x] ^= k == 0;
        }
    }
    /** How hard it is to read: long runs, blocks of one colour, false corners, too dark or too light. */
    private long penalty() {
        long r = 0; int dark = 0;
        for (int way = 0; way < 2; way++) for (int a = 0; a < size; a++) {
            int run = 0, last = 0; boolean was = false;
            for (int b = 0; b < size; b++) {
                boolean c = way == 0 ? on[a][b] : on[b][a];
                if (b > 0 && c == was) { if (++run == 5) r += 3; else if (run > 5) r++; } else { run = 1; was = c; }
                last = (last << 1 | (c ? 1 : 0)) & 0x7FF;
                if (b >= 10 && (last == 0x5D0 || last == 0x05D)) r += 40;
                if (way == 0 && c) dark++;
            }
        }
        for (int y = 1; y < size; y++) for (int x = 1; x < size; x++) if (on[y][x] == on[y - 1][x] && on[y][x] == on[y][x - 1] && on[y][x] == on[y - 1][x - 1]) r += 3;
        return r + 10L * (Math.abs(dark * 20 - size * size * 10) / (size * size));
    }

    /** The code black on white with its margin, each module whole pixels. */
    static final class Look extends View {
        private final Qr q;
        private final int cell;
        private final Paint p = new Paint();
        Look(Context c, Qr q, int most) { super(c); this.q = q; cell = Math.max(2, most / (q.size + 8)); }
        @Override protected void onMeasure(int w, int h) { int s = cell * (q.size + 8); setMeasuredDimension(s, s); }
        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xffffffff);
            p.setColor(0xff000000);
            for (int y = 0; y < q.size; y++) for (int x = 0; x < q.size; x++)
                if (q.on[y][x]) c.drawRect((x + 4) * cell, (y + 4) * cell, (x + 5) * cell, (y + 5) * cell, p);
        }
    }
}
