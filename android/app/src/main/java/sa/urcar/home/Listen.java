package sa.urcar.home;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;

/**
 * «المكتبة الصوتية»: one surah by the reciter chosen, played now and to its end, apart from the khatma (which keeps its
 * place). Streamed with a browser's User-Agent, or downloaded first when the screen's player refuses the stream, as
 * the khatma does; only the last surah is kept on the screen, unless the reciter's whole recitation was downloaded
 * (LibStore), which plays without the internet. The adhan or a call pauses it, and it goes on after. Like a player,
 * it remembers the surah and the second it stopped at (by «إيقاف», the car turned off, or the app updated), and the
 * library offers to go on from there; a surah heard to its end is forgotten.
 */
final class Listen {
    private final Context c;
    private final AudioManager am;
    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private AudioFocusRequest focus;
    private boolean paused, pausedByFocus;
    String reciter = "", surah = "", rid = "", server = "";
    int num;
    Runnable changed = () -> { };
    /** The wheel's «next» (+1) and «previous» (-1): the next surah by the same reciter, or the next episode of the show (PanelService). */
    interface Step { void go(int dir); }
    Step step = d -> { };
    private void notifyChanged() { session(); changed.run(); }

    /**
     * The steering wheel's buttons and the car's own display of what plays: a media session for the library, as the
     * khatma has. Play and pause as its buttons, next and previous to the next surah (by the same reciter) or episode;
     * the title, the reciter or show, and the length given to Android, for whatever shows them (the screen's media
     * widget, and the instrument cluster if the car's own app passes on what a media session plays). No command is
     * sent to the car's apps (AGENTS.md).
     */
    private android.media.session.MediaSession ms;
    private void session() {
        try {
            if (ms == null) {
                ms = new android.media.session.MediaSession(c, "UrCarLibrary");
                ms.setCallback(new android.media.session.MediaSession.Callback() {
                    @Override public void onPlay() { if (mp != null) { if (paused) toggle(); } else if (!fetching) resumeLast(); }
                    @Override public void onPause() { if (mp != null && !paused) toggle(); }
                    @Override public void onStop() { stop(); }
                    @Override public void onSkipToNext() { if (on()) step.go(1); }
                    // «previous»: to the start of this one; pressed again within 3 seconds of its start, the one before
                    @Override public void onSkipToPrevious() { if (!on()) return; if (position() > 3000) seekTo(0); else step.go(-1); }
                    @Override public void onSeekTo(long p) { seekTo((int) p); }
                });
            }
            if (!rid.isEmpty()) {
                android.media.MediaMetadata.Builder md = new android.media.MediaMetadata.Builder()
                        .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, episode() ? surah : "سورة " + surah)
                        .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, reciter)
                        .putString(android.media.MediaMetadata.METADATA_KEY_ALBUM, episode() ? "بودكاست" : "المكتبة الصوتية");
                if (duration() > 0) md.putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, duration());
                ms.setMetadata(md.build());
            }
            int st = mp == null ? (fetching ? android.media.session.PlaybackState.STATE_BUFFERING : android.media.session.PlaybackState.STATE_STOPPED)
                    : paused ? android.media.session.PlaybackState.STATE_PAUSED : android.media.session.PlaybackState.STATE_PLAYING;
            ms.setPlaybackState(new android.media.session.PlaybackState.Builder()
                    .setActions(android.media.session.PlaybackState.ACTION_PLAY | android.media.session.PlaybackState.ACTION_PAUSE
                            | android.media.session.PlaybackState.ACTION_PLAY_PAUSE | android.media.session.PlaybackState.ACTION_STOP
                            | android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT | android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
                            | android.media.session.PlaybackState.ACTION_SEEK_TO)
                    .setState(st, position(), st == android.media.session.PlaybackState.STATE_PLAYING ? (episode() ? speed() : 1f) : 0f).build());
            // the wheel's buttons go to one session: the library's while it plays or is paused, the khatma's (whose «play»
            // starts it) when the library has stopped
            boolean live = st != android.media.session.PlaybackState.STATE_STOPPED;
            if (ms.isActive() != live) ms.setActive(live);
            if (PanelService.live != null) PanelService.live.khatmaKeys(!live);
        } catch (Exception ignored) { }
    }

    Listen(Context c) { this.c = c.getApplicationContext(); am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    /** Playing, paused, or its file still coming down (the stream refused): the library shows it, not the last stop. */
    boolean on() { return mp != null || fetching; }
    volatile boolean fetching;
    boolean playing() { try { return mp != null && mp.isPlaying(); } catch (Exception e) { return false; } }
    /** What plays, for the trip's telling. */
    String title() { return episode() ? surah : "سورة " + surah + "، " + reciter; }
    boolean paused() { return mp != null && paused; }

    void play(String reciterId, String reciterName, String server, int s, String surahName) { play(reciterId, reciterName, server, s, surahName, 0); }
    void play(String reciterId, String reciterName, String server, int s, String surahName, int fromMs) {
        stop();
        passing = lent; lent = false;
        reciter = reciterName; surah = surahName; rid = reciterId; this.server = server; num = s; startAt = fromMs;
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(aa).setOnAudioFocusChangeListener(fc -> {
            if (mp == null) return;
            if (fc == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || fc == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) { if (mp.isPlaying()) { mp.pause(); pausedByFocus = true; } }
            else if (fc == AudioManager.AUDIOFOCUS_GAIN) { if (pausedByFocus && !paused) { pausedByFocus = false; mp.start(); } }
            else if (fc == AudioManager.AUDIOFOCUS_LOSS) { mp.pause(); paused = true; notifyChanged(); }
        }).build();
        am.requestAudioFocus(focus);
        // a podcast's episode (s < 0): «server» is its own audio link; a surah: the reciter's folder and its number
        String url = s < 0 ? server : server + String.format(java.util.Locale.US, "%03d.mp3", s);
        File f = new File(c.getCacheDir(), "l_" + reciterId.replaceAll("[^A-Za-z0-9_-]", "_") + "_" + s + ".mp3");
        File kept = LibStore.file(c, reciterId, s);
        if (kept.length() > 0) start(aa, kept.getPath(), false, url, kept);   // the reciter's downloaded recitation
        else if (f.length() > 0) start(aa, f.getPath(), false, url, f);
        else if (s < 0 || Net.redirects(url)) {   // an episode (feeds go through trackers) or archive.org: the file's own server first, then streamed from there
            fetching = true;
            final String want = rid + "/" + num;
            new Thread(() -> { String u = Net.direct(url); h.post(() -> { fetching = false; if (focus != null && want.equals(rid + "/" + num)) start(aa, u, true, url, f); }); }).start();
        }
        else start(aa, url, true, url, f);
        notifyChanged();
    }

    private void start(AudioAttributes aa, String src, boolean stream, String url, File f) {
        try {
            again = () -> start(aa, src, stream, url, f);
            mp = refuses && !paceFails && episode() && speed() != 1f ? new Pace() : new MediaPlayer();
            mp.setAudioAttributes(aa);
            if (stream) {
                java.util.Map<String, String> hd = new java.util.HashMap<>();
                hd.put("User-Agent", "Mozilla/5.0 (Linux; Android 10) UrCar");
                mp.setDataSource(c, android.net.Uri.parse(src), hd);
            } else mp.setDataSource(src);
            mp.setOnPreparedListener(m -> {
                // a stream whose length is not known yet (0 or -1) is sought all the same: it started from its beginning
                int d = m.getDuration();
                if (startAt > 0 && (d <= 0 || startAt < d - 3000)) m.seekTo(startAt);
                startAt = 0;
                if (!paused) { m.start(); applySpeed(); }
                h.removeCallbacks(saver);
                h.postDelayed(saver, 5000);
                notifyChanged();
            });
            mp.setOnCompletionListener(m -> { if (episode() && !Guest.hidesSound(c) && !passing) Prefs.of(c).edit().remove("ep_" + rid.substring(4)).apply(); forget(); release(); ended.run(); });   // heard to its end: nothing to go on from
            mp.setOnErrorListener((m, w, e) -> { int at = position(); if (at > 0) startAt = at; if (m instanceof Pace && at <= 0) { paceFails = true; mp.release(); start(aa, src, stream, url, f); } else if (stream) download(aa, url, f); else fail("الخطأ " + w + "/" + e); return true; });
            mp.prepareAsync();
        } catch (Exception e) { if (stream) download(aa, url, f); else fail(e.getClass().getSimpleName()); }
    }

    private void download(AudioAttributes aa, String url, File f) {
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        Toast.makeText(c, (episode() ? "تُنزَّل " : "تُنزَّل سورة ") + surah + "…", Toast.LENGTH_SHORT).show();
        fetching = true;
        notifyChanged();
        new Thread(() -> {
            try {
                File[] old = c.getCacheDir().listFiles();
                if (old != null) for (File x : old) if (x.getName().startsWith("l_") && !x.equals(f)) x.delete();
                Net.download(url, f);
                h.post(() -> { fetching = false; if (focus != null) start(aa, f.getPath(), false, url, f); });
            } catch (Exception e) { h.post(() -> { fetching = false; fail("لم تُنزَّل: " + e.getMessage()); }); }
        }).start();
    }

    private void fail(String why) {
        stop();
        Toast.makeText(c, "لم تعمل التلاوة: " + why + ". تأكد من الإنترنت ثم أعد المحاولة", Toast.LENGTH_LONG).show();
    }

    /** Played for the passenger's phone: the owner's own place («تابع», each episode's) is neither read nor written. */
    private boolean passing, lent;
    void lend() { lent = true; }
    boolean passing() { return passing; }
    Runnable ended = () -> { };
    private int startAt;
    private final Runnable saver = new Runnable() { @Override public void run() { if (mp != null) { save(); h.postDelayed(this, 5000); } } };

    /** Where it stopped: the reciter, the surah and the second (3 seconds back, so the cut words are heard again). */
    void save() {
        if (Guest.hidesSound(c) || passing) return;   // the owner's place stays the owner's
        try {
            if (mp == null || mp.getCurrentPosition() <= 0) return;
            Prefs.of(c).edit().putString("lib_rid", rid).putString("lib_rname", reciter).putString("lib_server", server)
                    .putInt("lib_s", num).putString("lib_sname", surah).putInt("lib_pos", Math.max(0, mp.getCurrentPosition() - 3000)).apply();
            // each episode keeps its own place, as a podcast player does: tapped again later, it goes on from there
            if (episode()) Prefs.of(c).edit().putInt("ep_" + rid.substring(4), Math.max(0, mp.getCurrentPosition() - 3000)).apply();
        } catch (Exception ignored) { }
    }
    private void forget() { if (Guest.hidesSound(c) || passing) return; Prefs.of(c).edit().remove("lib_s").remove("lib_pos").apply(); }
    /** {surah name, reciter name, position text} of the last stop, or null. */
    String[] last() {
        android.content.SharedPreferences p = Prefs.of(c);
        if (p.getInt("lib_s", 0) == 0 || on() || Guest.hidesSound(c)) return null;
        int sec = p.getInt("lib_pos", 0) / 1000;
        return new String[]{p.getString("lib_sname", ""), p.getString("lib_rname", ""), Ui.ar(String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60))};
    }
    /** Go on from the last stop. */
    void resumeLast() {
        android.content.SharedPreferences p = Prefs.of(c);
        if (p.getInt("lib_s", 0) == 0 || Guest.hidesSound(c)) return;
        play(p.getString("lib_rid", ""), p.getString("lib_rname", ""), p.getString("lib_server", ""), p.getInt("lib_s", 1),
                p.getString("lib_sname", ""), p.getInt("lib_pos", 0));
    }

    /** The place in the surah and its length, in ms (0 before it is ready). */
    int position() { try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Exception e) { return 0; } }
    int duration() { try { return mp != null ? Math.max(0, mp.getDuration()) : 0; } catch (Exception e) { return 0; } }
    /** To that place (the bar in the library); kept at once, so a stop right after goes on from there. */
    void seekTo(int ms) {
        if (mp == null) return;
        try {
            int d = duration();
            if (d <= 0) return;
            mp.seekTo(Math.max(0, Math.min(ms, d - 1000)));
            save();
        } catch (Exception ignored) { }
        notifyChanged();
    }
    /** Forward or back by that many ms (the ±15 s buttons). */
    void skip(int ms) { seekTo(position() + ms); }

    /** A podcast's episode (PodcastActivity): played and remembered like a surah, its link in place of the reciter's folder. */
    void playEpisode(String id, String show, String url, String title, int fromMs) {
        play("pod:" + id, show, url, -1, title, fromMs > 0 ? fromMs : lent ? 0 : episodeAt(id));
    }
    /** Where an episode was left, in ms (0: not begun, or heard to its end). */
    int episodeAt(String id) { return Guest.hidesSound(c) ? 0 : Prefs.of(c).getInt("ep_" + id, 0); }
    boolean episode() { return rid.startsWith("pod:"); }
    /** The last stop was an episode, and which (its id), or "". */
    String lastEpisode() { if (Guest.hidesSound(c)) return ""; String r = Prefs.of(c).getString("lib_rid", ""); return Prefs.of(c).getInt("lib_s", 0) != 0 && r.startsWith("pod:") ? r.substring(4) : ""; }

    /** The speed: 1, 1.5 or 2 (the library's button), kept for the next surah or episode. */
    float speed() { return Prefs.of(c).getFloat("lib_speed", 1f); }
    void nextSpeed() {
        float s = speed();
        Prefs.of(c).edit().putFloat("lib_speed", s < 1.25f ? 1.5f : s < 1.75f ? 2f : 1f).apply();
        applySpeed();
        notifyChanged();
    }
    private static boolean refuses, paceFails;   // the screen's player refused a speed (Pace plays then); and Pace could not play here
    private Runnable again;   // the same source from «startAt»
    /** Set on the player only while it plays (on a paused one, Android would start it); the Quran always at its own pace. */
    private void applySpeed() {
        try {
            if (mp != null && mp.isPlaying())   // fresh parameters (the player's own can refuse a change), the voice's pitch kept
                mp.setPlaybackParams(new android.media.PlaybackParams().setSpeed(episode() ? speed() : 1f).setPitch(1f));
        } catch (Exception e) {
            if (episode() && speed() != 1f && !paceFails && again != null) {   // the screen's player refuses (the owner's does): the app's own goes on from here
                refuses = true;
                startAt = Math.max(1, position());
                try { mp.release(); } catch (Exception ignored) { }
                again.run();
            } else if (episode() && speed() != 1f)   // neither could: said, not hidden (the owner saw the button change and nothing else)
                Toast.makeText(c, "مشغّل الشاشة لا يغيّر السرعة: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    /** Pause or go on. */
    void toggle() {
        if (mp == null) return;
        try {
            if (mp.isPlaying()) { mp.pause(); paused = true; save(); }
            else { paused = false; if (focus != null) am.requestAudioFocus(focus); mp.start(); applySpeed(); }
        } catch (Exception ignored) { }
        notifyChanged();
    }

    void stop() { save(); release(); }   // remembered, to go on from
    private void release() {
        h.removeCallbacks(saver);
        boolean was = mp != null;
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        if (focus != null) { am.abandonAudioFocusRequest(focus); focus = null; }
        paused = pausedByFocus = false;
        if (fetching) { fetching = false; was = true; }   // a stop while it comes down: it is not played when it arrives (focus is gone)
        if (was) notifyChanged();
    }
}
