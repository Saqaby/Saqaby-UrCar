package sa.urcar.home;

import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The few words of HTTP the passenger's page needs: the page itself, and three short posts, on the Wi-Fi's own address
 * and a port taken by chance. Everything has its limit (length, time, how many at once and in a second); what is not
 * understood is closed. It knows nothing of what is asked: Remote does.
 */
final class RemoteServer {
    private static final int HEAD = 6144, BODY = 2048, A_SECOND = 25;
    private final Remote r;
    private final ServerSocket in;
    private final byte[] page;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 4, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(8), new ThreadPoolExecutor.DiscardPolicy() {
        @Override public void rejectedExecution(Runnable x, ThreadPoolExecutor e) { if (x instanceof One) ((One) x).shut(); }
    });
    final int port;
    private volatile boolean shut;

    RemoteServer(Remote r, InetAddress at, byte[] page) throws Exception {
        this.r = r; this.page = page;
        in = new ServerSocket();
        in.bind(new InetSocketAddress(at, 0), 8);   // this address alone, not every one the screen has
        port = in.getLocalPort();
        Thread t = new Thread(this::listen, "rider");
        t.setDaemon(true);
        t.start();
    }
    private void listen() {
        long second = 0; int n = 0;
        while (!shut) {
            try {
                Socket s = in.accept();
                long t = System.nanoTime() / 1_000_000_000L;
                if (t != second) { second = t; n = 0; }
                if (++n > A_SECOND) { s.close(); continue; }
                s.setSoTimeout(4000);
                pool.execute(new One(s));
            } catch (Exception e) { if (in.isClosed()) return; }
        }
    }
    void close() { shut = true; try { in.close(); } catch (Exception ignored) { } pool.shutdown(); }   // what is being answered is answered

    private final class One implements Runnable {
        private final Socket s;
        One(Socket s) { this.s = s; }
        void shut() { try { s.close(); } catch (Exception ignored) { } }
        @Override public void run() {
            try { talk(); } catch (Exception ignored) { } finally { shut(); }
        }
        private void talk() throws Exception {
            InputStream i = s.getInputStream();
            long until = System.nanoTime() + 6_000_000_000L;   // a phone that sends a letter a second does not hold a place
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            int end = 0;
            while (end < 4) {
                int x = i.read();
                if (x < 0 || b.size() >= HEAD || System.nanoTime() > until) return;
                b.write(x);
                end = x == (end % 2 == 0 ? '\r' : '\n') ? end + 1 : x == '\r' ? 1 : 0;
            }
            String[] l = b.toString("ISO-8859-1").split("\r\n");
            String[] q = l[0].split(" ");
            if (q.length != 3 || !q[2].startsWith("HTTP/1.")) return;
            String host = ""; int len = 0; boolean json = false;
            for (int k = 1; k < l.length; k++) {
                int c = l[k].indexOf(':');
                if (c < 0) continue;
                String n = l[k].substring(0, c).toLowerCase(java.util.Locale.ROOT), v = l[k].substring(c + 1).trim();
                if (n.equals("host")) host = v;
                else if (n.equals("content-length")) len = v.matches("\\d{1,5}") ? Integer.parseInt(v) : -1;
                else if (n.equals("content-type")) json = v.toLowerCase(java.util.Locale.ROOT).startsWith("application/json");
                else if (n.equals("transfer-encoding")) len = -1;
            }
            if (!host.equals(r.host + ":" + port)) { say(403, "text/plain", new byte[0]); return; }   // a name made to point here is not this address
            if (q[0].equals("GET") && q[1].equals("/")) { h.post(r::reached); say(200, "text/html; charset=utf-8", page); return; }
            if (!q[0].equals("POST")) { say(404, "text/plain", new byte[0]); return; }
            if (!json || len <= 0 || len > BODY) { say(400, "text/plain", new byte[0]); return; }
            byte[] body = new byte[len];
            for (int at = 0, n; at < len; at += n) { n = i.read(body, at, len - at); if (n < 0 || System.nanoTime() > until) return; }
            final String said = new String(body, StandardCharsets.UTF_8), path = q[1];
            FutureTask<String> f = new FutureTask<>(() -> { try { return r.hear(path, said); } catch (org.json.JSONException e) { return null; } });
            h.post(f);
            String out = f.get(4, TimeUnit.SECONDS);
            if (out == null) say(400, "text/plain", new byte[0]); else say(200, "application/json; charset=utf-8", out.getBytes(StandardCharsets.UTF_8));
        }
        private void say(int code, String type, byte[] what) throws Exception {
            OutputStream o = s.getOutputStream();
            o.write(("HTTP/1.1 " + code + " .\r\nContent-Type: " + type + "\r\nContent-Length: " + what.length + "\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\n"
                    + "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            o.write(what);
            o.flush();
        }
    }
}
