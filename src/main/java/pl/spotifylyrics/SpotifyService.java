/*
 * Decompiled with CFR 0.152.
 */
package pl.spotifylyrics;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import pl.spotifylyrics.Config;
import pl.spotifylyrics.Cover;
import pl.spotifylyrics.LyricLine;
import pl.spotifylyrics.Lyrics;
import pl.spotifylyrics.Smtc;
import pl.spotifylyrics.WindowTitle;

public final class SpotifyService {
    public static volatile Track track;
    public static volatile String status;
    private static volatile String coverKey;
    private static volatile String coverPath;
    private static ExecutorService lyricsExec;

    private SpotifyService() {
    }

    public static void start() {
        ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "SpotifyLyrics-Poller");
            t.setDaemon(true);
            return t;
        });
        lyricsExec = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "SpotifyLyrics-Lyrics");
            t.setDaemon(true);
            return t;
        });
        Smtc.start();
        exec.scheduleWithFixedDelay(() -> {
            try {
                SpotifyService.poll();
            }
            catch (Throwable e) {
                status = "B\u0142\u0105d: " + e.getMessage();
            }
        }, 1L, 1L, TimeUnit.SECONDS);
    }

    public static void resync() {
        Track t = track;
        if (t != null) {
            t.clock = new Clock(0L, System.nanoTime(), t.clock.playing());
        }
    }

    public static void onSmtc(String title, String artist, long pos, long dur, boolean playing, long lu) {
        if (!Config.get().enabled || title == null || title.isBlank()) {
            return;
        }
        long nowN = System.nanoTime();
        String id = artist + "|" + title;
        Track cur = track;
        if (cur == null || !cur.id.equals(id)) {
            Track n = new Track(id, title, artist);
            n.durationMs = dur;
            n.lastLu = lu;
            // Spotify zmienia tytul szybciej niz oś czasu - jesli znacznik czasu jest ten sam
            // co przy poprzedniej piosence, to pozycja jest jeszcze stara: zaczynamy od zera.
            boolean stale = cur != null && lu != 0L && lu == cur.lastLu;
            n.clock = new Clock(stale ? 0L : pos, nowN, playing);
            track = n;
            SpotifyService.fetchLyrics(n);
            if (id.equals(coverKey)) {
                Cover.load(id, coverPath);
            }
        } else {
            Clock c = cur.clock;
            if (dur > 0L) {
                cur.durationMs = dur;
            }
            boolean fresh = lu == 0L || lu != cur.lastLu;
            if (Config.get().debug && (fresh || Math.abs(pos - (c.progressMs() + (nowN - c.nanos()) / 1000000L)) > 400L)) {
                long predDbg = c.progressMs() + (nowN - c.nanos()) / 1000000L;
                Debug.log("smtc id=" + id + " pos=" + pos + " lu=" + lu + " playing=" + playing + " fresh=" + fresh + " pred=" + predDbg + " err=" + (pos - predDbg));
            }
            cur.lastLu = lu;
            if (c.playing() && playing) {
                long pred = c.progressMs() + (nowN - c.nanos()) / 1000000L;
                long err = pos - pred;
                if (fresh) {
                    // nowa próbka ze Spotify (np. po przewinięciu) - zawsze jej ufamy
                    long base = Math.abs(err) > 120L ? pos : pred + err / 2L;
                    cur.clock = new Clock(base, nowN, true);
                } else if (Math.abs(err) > 1000L) {
                    cur.clock = new Clock(pos, nowN, true);
                } else {
                    // brak nowych danych - zegar leci sam, nic nie ruszamy
                    cur.clock = new Clock(pred, nowN, true);
                }
            } else {
                cur.clock = new Clock(pos, nowN, playing);
            }
        }
        status = "Po\u0142\u0105czono \u2714 (dok\u0142adna synchronizacja)";
    }

    public static void onCover(String key, String path) {
        coverKey = key;
        coverPath = path;
        Track t = track;
        if (t != null && t.id.equals(key)) {
            Cover.load(key, path);
        }
    }

    private static void poll() {
        if (!Config.get().enabled) {
            return;
        }
        if (System.currentTimeMillis() - Smtc.lastOk < 2500L) {
            return;
        }
        if (!WindowTitle.supported()) {
            status = "Ten tryb dzia\u0142a tylko na Windowsie";
            track = null;
            return;
        }
        String title = WindowTitle.find();
        if (title == null) {
            track = null;
            status = "Nie wykryto aplikacji Spotify na komputerze";
            return;
        }
        int sep = title.indexOf(" - ");
        Track cur = track;
        if (sep < 0) {
            if (cur != null && cur.playing()) {
                cur.clock = new Clock(cur.position(), System.nanoTime(), false);
            }
            status = cur == null ? "Spotify otwarty - nic nie gra" : "Pauza";
            return;
        }
        status = "Wykryto (tytu\u0142 okna, przybli\u017cona synchronizacja): " + title;
        if (cur == null || !cur.id.equals(title)) {
            Track n = new Track(title, title.substring(sep + 3).trim(), title.substring(0, sep).trim());
            n.clock = new Clock(0L, System.nanoTime(), true);
            track = n;
            SpotifyService.fetchLyrics(n);
        } else if (!cur.playing()) {
            cur.clock = new Clock(cur.clock.progressMs(), System.nanoTime(), true);
        }
    }

    private static void fetchLyrics(Track t) {
        lyricsExec.submit(() -> {
            Lyrics.Result r = Lyrics.fetch(t.artist, t.title, t.durationMs);
            if (t.durationMs <= 0L) {
                t.durationMs = r.durationMs();
            }
            t.lyrics = r.lines();
            t.lyricsState = r.lines().isEmpty() ? 2 : 1;
        });
    }

    static {
        status = "Szukam aplikacji Spotify...";
        coverKey = "";
        coverPath = "";
    }

    public static final class Track {
        public final String id;
        public final String title;
        public final String artist;
        public volatile long durationMs;
        public volatile Clock clock = new Clock(0L, System.nanoTime(), false);
        public volatile List<LyricLine> lyrics = List.of();
        public volatile int lyricsState = 0;
        public volatile long lastLu = 0L;

        Track(String id, String title, String artist) {
            this.id = id;
            this.title = title;
            this.artist = artist;
        }

        public boolean playing() {
            return this.clock.playing();
        }

        public long position() {
            Clock c = this.clock;
            long p = c.progressMs();
            if (c.playing()) {
                p += (System.nanoTime() - c.nanos()) / 1000000L;
            }
            if (this.durationMs > 0L) {
                p = Math.min(p, this.durationMs);
            }
            return Math.max(0L, p);
        }
    }

    public record Clock(long progressMs, long nanos, boolean playing) {
    }
}

