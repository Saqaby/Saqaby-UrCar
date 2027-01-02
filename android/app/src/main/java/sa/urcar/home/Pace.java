package sa.urcar.home;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Handler;
import android.os.Looper;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

/**
 * The podcasts' player for a screen whose own MediaPlayer refuses to change the speed (the owner's answers
 * setPlaybackParams with IllegalArgumentException): Android's decoder, and the app's own change of speed (Stretch),
 * which asks nothing of the screen's player. A MediaPlayer to Listen, which uses it the same way; only what Listen
 * calls is here. One thread reads, decodes and writes; it closes everything itself, so nothing waits on the network.
 */
final class Pace extends MediaPlayer {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();
    private AudioAttributes aa;
    private String src;
    private Map<String, String> headers;
    private OnPreparedListener prepared;
    private OnCompletionListener completed;
    private OnErrorListener failed;
    private volatile boolean ready, playing, gone, done;
    private volatile float speed = 1f;
    private volatile long seekUs = -1, durUs;
    // the end of what was written to the track, in the episode's own time; and that much, in the track's frames
    private volatile long writtenUs, startUs;
    private volatile long written;
    private volatile int rate = 44100, channels = 2;
    private volatile AudioTrack track;

    @Override public void setAudioAttributes(AudioAttributes a) { aa = a; }
    @Override public void setDataSource(android.content.Context c, android.net.Uri u, Map<String, String> hd) { src = u.toString(); headers = hd; }
    @Override public void setDataSource(String path) { src = path; }
    @Override public void setOnPreparedListener(OnPreparedListener l) { prepared = l; }
    @Override public void setOnCompletionListener(OnCompletionListener l) { completed = l; }
    @Override public void setOnErrorListener(OnErrorListener l) { failed = l; }
    @Override public void prepareAsync() { new Thread(this::run, "Pace").start(); }
    @Override public void setPlaybackParams(PlaybackParams p) { speed = Math.max(1f, Math.min(3f, p.getSpeed())); }
    @Override public boolean isPlaying() { return playing && !gone; }
    @Override public int getDuration() { return (int) (durUs / 1000); }
    @Override public int getCurrentPosition() {
        long s = seekUs;
        if (s >= 0) return (int) (s / 1000);
        AudioTrack t = track;
        long waiting = 0;
        try { if (t != null) waiting = Math.max(0, written - (t.getPlaybackHeadPosition() & 0xffffffffL)); } catch (Exception ignored) { }
        return (int) (Math.max(startUs, writtenUs - (long) (waiting * 1000000d / rate * speed)) / 1000);
    }
    @Override public void start() {
        if (!ready || gone) return;
        if (done) { done = false; if (seekUs < 0) seekUs = 0; }
        playing = true;
        try { if (track != null) track.play(); } catch (Exception ignored) { }
        synchronized (lock) { lock.notifyAll(); }
    }
    @Override public void pause() {
        playing = false;
        try { if (track != null) track.pause(); } catch (Exception ignored) { }
    }
    @Override public void seekTo(int ms) {
        seekUs = Math.max(0, ms) * 1000L;
        synchronized (lock) { lock.notifyAll(); }
    }
    @Override public void release() {
        gone = true; playing = false;
        try { if (track != null) track.pause(); } catch (Exception ignored) { }   // silent at once; the thread closes the rest
        synchronized (lock) { lock.notifyAll(); }
        super.release();
    }
    private void tell(Runnable r) { h.post(() -> { if (!gone) r.run(); }); }
    private void nap(long ms) { synchronized (lock) { try { if (!gone && seekUs < 0) lock.wait(ms); } catch (InterruptedException ignored) { } } }

    private MediaExtractor ex;
    private MediaFormat open(long at) throws Exception {
        if (ex != null) ex.release();
        ex = new MediaExtractor();
        if (headers != null) ex.setDataSource(src, headers); else ex.setDataSource(src);
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            String m = f.getString(MediaFormat.KEY_MIME);
            if (m == null || !m.startsWith("audio/")) continue;
            ex.selectTrack(i);
            if (at > 0) ex.seekTo(at, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            return f;
        }
        throw new java.io.IOException("no audio");
    }

    private void run() {
        MediaCodec codec = null;
        try {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            MediaFormat f = open(0);
            durUs = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0;
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            Stretch st = null;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean fed = false;
            long read = 0, again = -1;   // the last moment read; and where the source was opened again after it ended early
            tell(() -> { ready = true; if (prepared != null) prepared.onPrepared(this); });
            while (!gone) {
                long s = seekUs;
                if (s >= 0) {
                    ex.seekTo(s, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                    codec.flush();
                    if (track != null) { track.pause(); track.flush(); }
                    written = 0; startUs = writtenUs = s; read = s; again = -1; fed = false; done = false;
                    if (st != null) st.clear();
                    synchronized (lock) { if (seekUs == s) seekUs = -1; }
                    if (playing && track != null) track.play();
                    continue;
                }
                if (!playing || done) { nap(500); continue; }
                if (!fed) {
                    int i = codec.dequeueInputBuffer(5000);
                    if (i >= 0) {
                        ByteBuffer b = codec.getInputBuffer(i);
                        int n = ex.readSampleData(b, 0);
                        // a lost connection reads as an end: well before the length, the source is opened again there. If it
                        // then gives nothing more, that is its real end (the length of some files is only estimated)
                        if (n < 0 && headers != null && durUs > 0 && read < durUs - 5000000 && again != read) {
                            for (int k = 0; n < 0 && k < 4 && !gone && seekUs < 0; k++) {
                                try { open(read); n = ex.readSampleData(b, 0); again = read; break; }
                                catch (Exception e) { if (k == 3) throw e; nap(2000); }
                            }
                            if (gone || seekUs >= 0) { codec.queueInputBuffer(i, 0, 0, 0, 0); continue; }
                        }
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true; }
                        else { long t = ex.getSampleTime(); if (t > read) read = t; codec.queueInputBuffer(i, 0, n, Math.max(0, t), 0); ex.advance(); }
                    }
                }
                int o = codec.dequeueOutputBuffer(info, 5000);
                if (o < 0) continue;
                boolean end = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                short[] pcm = new short[info.size / 2];
                if (info.size > 0) {
                    ByteBuffer b = codec.getOutputBuffer(o);
                    b.position(info.offset); b.limit(info.offset + info.size);
                    b.order(ByteOrder.nativeOrder()).asShortBuffer().get(pcm);
                    MediaFormat of = codec.getOutputFormat();   // told by the decoder: the file's own can be half of it (HE-AAC)
                    int r = of.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (track == null || r != rate || ch != channels) { rate = r; channels = ch; written = 0; openTrack(); st = null; }
                    if (st == null) st = new Stretch(rate, channels);
                }
                codec.releaseOutputBuffer(o, false);
                if (st != null) {
                    short[] out = st.put(pcm, speed, end);
                    if (info.size > 0) startUsOnce(info.presentationTimeUs);
                    long upTo = info.size > 0 ? info.presentationTimeUs + pcm.length / channels * 1000000L / rate - st.held() * 1000000L / rate : writtenUs;
                    if (!write(out)) continue;
                    if (seekUs < 0) writtenUs = Math.max(writtenUs, upTo);
                }
                if (end) finish();
            }
        } catch (Throwable e) {
            tell(() -> { playing = false; if (failed != null) failed.onError(this, 1, 0); });
        } finally {
            try { if (codec != null) codec.release(); } catch (Exception ignored) { }
            try { if (ex != null) ex.release(); } catch (Exception ignored) { }
            AudioTrack t = track; track = null;
            try { if (t != null) t.release(); } catch (Exception ignored) { }
        }
    }
    /** The first sound after a seek: where the file could really be entered. */
    private void startUsOnce(long us) { if (written == 0 && us > 0) { startUs = us; writtenUs = us; } }

    private void openTrack() {
        AudioTrack old = track;
        if (old != null) old.release();
        int mask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
        int min = AudioTrack.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t = new AudioTrack.Builder().setAudioAttributes(aa)
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(mask).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(min * 2, rate * channels * 2 * 2 / 5)).setTransferMode(AudioTrack.MODE_STREAM).build();
        track = t;
        if (playing) t.play();
    }
    /** All of it to the track, waiting while it is paused; false: left for a seek or the close. */
    private boolean write(short[] a) {
        int at = 0;
        while (at < a.length) {
            if (gone || seekUs >= 0) return false;
            if (!playing) { nap(500); continue; }
            int n = track.write(a, at, Math.min(a.length - at, rate * channels / 10));
            if (n < 0) throw new IllegalStateException("write " + n);
            at += n; written += n / channels;
            if (n == 0) nap(20);
        }
        return true;
    }
    /** What is left in the track is heard, then «completed». */
    private void finish() {
        AudioTrack t = track;
        long left = t == null ? 0 : Math.max(0, written - (t.getPlaybackHeadPosition() & 0xffffffffL)) * 1000 / rate + 150;
        if (t != null) t.stop();
        while (left > 0 && !gone && seekUs < 0) { long n = System.nanoTime(); nap(50); if (playing) left -= (System.nanoTime() - n) / 1000000; }
        if (gone || seekUs >= 0) return;
        done = true; playing = false;
        tell(() -> { if (completed != null) completed.onCompletion(this); });
    }

    /**
     * Faster speech at the same pitch: whole periods of the voice are taken out, each joined to the one after it by a
     * cross-fade (the pitch-synchronous overlap-add of the «sonic» library, written for speeds from 1 to 3).
     */
    static final class Stretch {
        private final int ch, min, max, skip;
        private short[] in = new short[0];
        private int copy;   // frames to pass as they are before the next join
        private double owed;
        Stretch(int rate, int channels) { ch = channels; min = rate / 400; max = rate / 65; skip = Math.max(1, rate / 4000); }
        void clear() { in = new short[0]; copy = 0; owed = 0; }
        /** Frames kept for the next call. */
        int held() { return in.length / ch; }
        short[] put(short[] pcm, float speed, boolean end) {
            short[] a = new short[in.length + pcm.length];
            System.arraycopy(in, 0, a, 0, in.length);
            System.arraycopy(pcm, 0, a, in.length, pcm.length);
            int n = a.length / ch, at = 0, w = 0;
            if (speed < 1.01f) { in = new short[0]; copy = 0; owed = 0; return a; }
            short[] out = new short[a.length];
            while (true) {
                if (copy > 0) {
                    int k = Math.min(copy, n - at);
                    System.arraycopy(a, at * ch, out, w * ch, k * ch);
                    at += k; w += k; copy -= k;
                    if (copy > 0) break;
                }
                if (n - at < 2 * max) break;
                int p = period(a, at);
                double exact = speed >= 2f ? p / (speed - 1) : p;
                int fade = Math.max(1, (int) exact);
                if (speed < 2f) { double c = p * (2 - speed) / (speed - 1) + owed; copy = (int) c; owed = c - copy; }
                for (int i = 0; i < fade; i++) for (int c = 0; c < ch; c++)
                    out[(w + i) * ch + c] = (short) ((a[(at + i) * ch + c] * (fade - i) + a[(at + p + i) * ch + c] * i) / fade);
                w += fade; at += p + fade;
            }
            if (end) { int k = n - at; System.arraycopy(a, at * ch, out, w * ch, k * ch); w += k; at = n; copy = 0; }
            in = java.util.Arrays.copyOfRange(a, at * ch, n * ch);
            return java.util.Arrays.copyOf(out, w * ch);
        }
        /** The voice's period here, in frames: the shift at which the sound is most like itself; found coarsely, then closely. */
        private int period(short[] a, int at) {
            int p = best(a, at, min, max, skip);
            return skip == 1 ? p : best(a, at, Math.max(min, p - skip * 4), Math.min(max, p + skip * 4), 1);
        }
        private int best(short[] a, int at, int from, int to, int step) {
            int found = from; double least = Double.MAX_VALUE;
            for (int p = from; p <= to; p += step) {
                long d = 0; int k = 0;
                for (int i = 0; i < p; i += step, k++) d += Math.abs(mix(a, at + i) - mix(a, at + p + i));
                double v = (double) d / k;
                if (v < least) { least = v; found = p; }
            }
            return found;
        }
        private int mix(short[] a, int f) { return ch == 1 ? a[f] : (a[f * ch] + a[f * ch + 1]) / 2; }
    }
}
