package pl.spotifylyrics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.StringVisitable;
import pl.spotifylyrics.Config;
import pl.spotifylyrics.Cover;
import pl.spotifylyrics.Floating;
import pl.spotifylyrics.LyricLine;
import pl.spotifylyrics.Rounded;
import pl.spotifylyrics.SettingsScreen;
import pl.spotifylyrics.SpotifyService;
import pl.spotifylyrics.Theme;

public final class Hud {
    public static final String[][] FONTS = new String[][]{{"minecraft:default", "Standardowa"}, {"minecraft:uniform", "Unifont"}, {"spotifylyrics:roboto", "Roboto"}, {"spotifylyrics:opensans", "Open Sans"}, {"spotifylyrics:montserrat", "Montserrat"}, {"spotifylyrics:poppins", "Poppins"}, {"spotifylyrics:fira", "Fira"}, {"spotifylyrics:carlito", "Carlito"}, {"spotifylyrics:dm", "DM Sans"}, {"spotifylyrics:liberation", "Liberation"}};
    public static volatile long lastP = 0L;
    public static volatile String lastTid = "";
    private static final List<LyricLine> DEMO = List.of(new LyricLine(0L, "To jest przyk\u0142adowy tekst piosenki"), new LyricLine(4000L, "Tak b\u0119d\u0105 wygl\u0105da\u0107 linijki w grze"), new LyricLine(8000L, "Przeci\u0105gnij okienko myszk\u0105, \u017ceby je przesun\u0105\u0107"), new LyricLine(12000L, "Zmie\u0144 motyw przyciskami obok"));
    private static String animTid = "";
    private static int animIdx = -2;
    private static boolean animActive = false;
    private static long animStart = 0L;

    private Hud() {
    }

    public static int fontIndex(Config c) {
        Object id;
        Object object = id = c.font == null ? "" : c.font;
        if (!((String)id).contains(":")) {
            id = "minecraft:" + (String)id;
        }
        for (int i = 0; i < FONTS.length; ++i) {
            if (!FONTS[i][0].equals(id)) continue;
            return i;
        }
        return 0;
    }

    public static Style style(Config c) {
        Style s = Style.EMPTY.withFont(Identifier.of((String)FONTS[Hud.fontIndex(c)][0]));
        if (c.bold) {
            s = s.withBold(Boolean.valueOf(true));
        }
        return s;
    }

    public static Text T(String s, Style st) {
        return Text.literal((String)s).setStyle(st);
    }

    public static int tw(TextRenderer tr, String s, Style st) {
        return tr.getWidth((StringVisitable)Hud.T(s, st));
    }

    public static int alpha(int c, float f) {
        return (int)((float)(c >>> 24) * Math.max(0.0f, Math.min(1.0f, f))) << 24 | c & 0xFFFFFF;
    }

    static int lerp(int a, int b, float t) {
        t = Math.max(0.0f, Math.min(1.0f, t));
        int r = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int x = a >>> sh & 0xFF;
            int y = b >>> sh & 0xFF;
            r |= ((int)((float)x + (float)(y - x) * t) & 0xFF) << sh;
        }
        return r;
    }

    private static String fit(TextRenderer tr, String s, int max, Style st) {
        if (Hud.tw(tr, s, st) <= max) {
            return s;
        }
        String r = s;
        while (!r.isEmpty() && Hud.tw(tr, r + "\u2026", st) > max) {
            r = r.substring(0, r.length() - 1);
        }
        return r + "\u2026";
    }

    private static List<String> wrap(TextRenderer tr, String s, int max, Style st, int maxLines) {
        ArrayList<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            String test;
            String string = test = cur.length() == 0 ? word : String.valueOf(cur) + " " + word;
            if (cur.length() == 0 || Hud.tw(tr, test, st) <= max) {
                cur = new StringBuilder(test);
                continue;
            }
            out.add(cur.toString());
            cur = new StringBuilder(word);
        }
        if (cur.length() > 0) {
            out.add(cur.toString());
        }
        if (out.size() > maxLines) {
            ArrayList<String> cut = new ArrayList<String>(out.subList(0, maxLines));
            cut.set(maxLines - 1, cut.get(maxLines - 1) + " \u2026");
            out = cut;
        }
        ArrayList<String> res = new ArrayList<String>();
        for (String l : out) {
            res.add(Hud.fit(tr, l, max, st));
        }
        return res;
    }

    private static void drawS(DrawContext ctx, TextRenderer tr, String s, float x, float y, int color, boolean shadow, float ts, Style st) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0.0f);
        m.scale(ts, ts, 1.0f);
        ctx.drawText(tr, Hud.T(s, st), 0, 0, color, shadow);
        m.pop();
    }

    private static void centeredS(DrawContext ctx, TextRenderer tr, String s, int W, float y, int color, float ts, Style st) {
        Hud.drawS(ctx, tr, s, ((float)W - (float)Hud.tw(tr, s, st) * ts) / 2.0f, y, color, false, ts, st);
    }

    private static void drawKaraoke(DrawContext ctx, TextRenderer tr, String s, float x, float y, int base, int sung, double n, float ts, Style st) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0.0f);
        m.scale(ts, ts, 1.0f);
        ctx.drawText(tr, Hud.T(s, st), 0, 0, base, false);
        if (n >= (double)s.length()) {
            ctx.drawText(tr, Hud.T(s, st), 0, 0, sung, false);
        } else if (n > 0.0) {
            int whole = (int)Math.floor(n);
            if (whole > 0) {
                ctx.drawText(tr, Hud.T(s.substring(0, whole), st), 0, 0, sung, false);
            }
            int px = Hud.tw(tr, s.substring(0, whole), st);
            ctx.drawText(tr, Hud.T(s.substring(whole, whole + 1), st), px, 0, Hud.lerp(base, sung, (float)(n - (double)whole)), false);
        }
        m.pop();
    }

    static long singDuration(List<LyricLine> lines, int idx, int chars) {
        long start = lines.get(idx).timeMs();
        long nextT = idx + 1 < lines.size() ? lines.get(idx + 1).timeMs() : start + 5000L;
        long gap = Math.max(1L, nextT - start);
        if (gap <= 7000L) {
            return Math.max(300L, (long)((double)gap * 0.9));
        }
        return Math.min((long)((double)gap * 0.9), Math.max(3000L, (long)chars * 100L));
    }

    static double weighted(String s, double f) {
        int len = s.length();
        if (len == 0) {
            return 0.0;
        }
        double[] w = new double[len];
        double total = 0.0;
        for (int i = 0; i < len; ++i) {
            char ch = s.charAt(i);
            double v = ch == ' ' ? 0.5 : (",.;:!?\u2026\u2013-".indexOf(ch) >= 0 ? 2.2 : ("aeiouy\u0105\u0119\u00f3AEIOUY\u0104\u0118\u00d3".indexOf(ch) >= 0 ? 1.8 : 1.0));
            if (i >= len - 3) {
                v *= 1.5;
            }
            w[i] = v;
            total += v;
        }
        double target = Math.max(0.0, Math.min(1.0, f)) * total;
        double acc = 0.0;
        for (int i = 0; i < len; ++i) {
            if (acc + w[i] >= target) {
                return (double)i + (target - acc) / w[i];
            }
            acc += w[i];
        }
        return len;
    }

    public static int baseHeight(Config c) {
        return c.showLyrics ? (int)Math.ceil(49.0f + 43.0f * c.textScale) : 38;
    }

    public static int boxW(Config c) {
        return Math.round((float)c.width * c.scale);
    }

    public static int boxH(Config c) {
        return Math.round((float)Hud.baseHeight(c) * c.scale);
    }

    public static void renderHud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.currentScreen instanceof SettingsScreen) {
            return;
        }
        if (!Config.get().enabled) {
            return;
        }
        Hud.render(ctx, false);
    }

    public static void render(DrawContext ctx, boolean preview) {
        int filled;
        int lstate;
        List<LyricLine> lines;
        boolean playing;
        long dur;
        long pos;
        String artist;
        String title;
        String tid;
        Config cfg = Config.get();
        Theme th = Theme.byName(cfg.theme);
        SpotifyService.Track t = SpotifyService.track;
        if (t != null) {
            tid = t.id;
            title = t.title;
            artist = t.artist;
            pos = t.position();
            dur = t.durationMs;
            playing = t.playing();
            lines = t.lyrics;
            lstate = t.lyricsState;
        } else if (preview) {
            tid = "demo";
            title = "Przyk\u0142adowa piosenka";
            artist = "Wykonawca";
            dur = 16000L;
            pos = System.currentTimeMillis() % 16000L;
            playing = true;
            lines = DEMO;
            lstate = 1;
        } else {
            return;
        }
        int W = cfg.width;
        float ts = cfg.textScale;
        long p = pos + (long)cfg.lyricsOffsetMs + (long)cfg.trackOffset(tid);
        int idx = -1;
        int i = 0;
        while (i < lines.size() && lines.get(i).timeMs() <= p) {
            idx = i++;
        }
        lastP = p;
        lastTid = tid;
        long nowN = System.nanoTime();
        if (!tid.equals(animTid)) {
            animTid = tid;
            animIdx = idx;
            animActive = false;
        } else if (idx != animIdx) {
            animIdx = idx;
            animStart = nowN;
            animActive = true;
        }
        float a = !cfg.animations || !animActive ? 1.0f : Math.min(1.0f, (float)(nowN - animStart) / 2.8E8f);
        float e = 1.0f - (1.0f - a) * (1.0f - a) * (1.0f - a);
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        Style st = Hud.style(cfg);
        int h = Hud.baseHeight(cfg);
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate((float)cfg.x, (float)cfg.y, 0.0f);
        m.scale(cfg.scale, cfg.scale, 1.0f);
        Rounded.box(ctx, 0, 0, W, h, 14, th.bg(), th.border());
        int tx = 26;
        if (cfg.cover) {
            boolean have;
            tx = 40;
            boolean bl = have = t != null && Cover.draw(ctx, 11, 7, 22, tid);
            if (!have) {
                Rounded.fill(ctx, 11, 7, 22, 22, 5, th.border() & 0xFFFFFF | 0x55000000);
                ctx.drawText(tr, "\u266b", 19, 14, th.accent(), false);
            }
        } else {
            ctx.drawText(tr, "\u266b", 11, 12, th.accent(), false);
        }
        ctx.drawText(tr, Hud.T(Hud.fit(tr, title, W - tx - 14, st), st), tx, 7, th.text(), true);
        ctx.drawText(tr, Hud.T(Hud.fit(tr, artist + (playing ? "" : "  (pauza)"), W - tx - 14, st), st), tx, 18, th.dim(), false);
        int bx = 12;
        int by = 31;
        int bw = W - 24;
        Rounded.fill(ctx, bx, by, bw, 3, 1, th.border() & 0xFFFFFF | 0x66000000);
        int n = filled = dur > 0L ? (int)((double)bw * Math.min(1.0, (double)pos / (double)dur)) : 0;
        if (filled >= 2) {
            Rounded.fill(ctx, bx, by, filled, 3, 1, th.accent());
        }
        if (cfg.showLyrics) {
            ctx.fill(14, 37, W - 14, 38, th.border() & 0xFFFFFF | 0x55000000);
            float ly = 42.0f;
            int maxW = Math.max(40, Math.round((float)(W - 28) / ts));
            if (lstate == 0) {
                Hud.centeredS(ctx, tr, "\u0141adowanie tekstu...", W, ly + 20.0f * ts, th.dim(), ts, st);
            } else if (lstate == 2 || lines.isEmpty()) {
                Hud.centeredS(ctx, tr, "Brak zsynchronizowanego tekstu", W, ly + 20.0f * ts, th.dim(), ts, st);
            } else {
                String next;
                String prev = idx - 1 >= 0 ? lines.get(idx - 1).text() : "";
                String cur = idx >= 0 ? lines.get(idx).text() : "\u266a";
                String string = next = idx + 1 < lines.size() ? lines.get(idx + 1).text() : "";
                if (cur == null || cur.isBlank()) {
                    cur = "\u266a";
                }
                if (prev == null || prev.isBlank()) {
                    String string2 = prev = idx - 1 >= 0 ? "\u266a" : "";
                }
                if (next == null || next.isBlank()) {
                    next = idx + 1 < lines.size() ? "\u266a" : "";
                }
                float shift = (1.0f - e) * 6.0f;
                Hud.centeredS(ctx, tr, Hud.fit(tr, prev, maxW, st), W, ly + shift, Hud.lerp(th.accent(), th.dim(), e), ts, st);
                List<String> wr = Hud.wrap(tr, cur, maxW, st, 2);
                int n2 = wr.size();
                float cy = ly + 12.0f * ts + (n2 == 1 ? 5.0f * ts : 0.0f) + shift;
                int total = 0;
                for (String s : wr) {
                    total += s.length();
                }
                boolean karaoke = cfg.karaoke && idx >= 0;
                double sungChars = 0.0;
                if (karaoke) {
                    String combined = String.join((CharSequence)" ", wr);
                    long start = lines.get(idx).timeMs();
                    long sp = Hud.singDuration(lines, idx, combined.length());
                    sungChars = Hud.weighted(combined, (double)(p - start) / (double)sp);
                }
                int base = karaoke ? Hud.lerp(th.dim(), th.text(), e) : Hud.lerp(th.dim(), th.accent(), e);
                int off = 0;
                for (int i2 = 0; i2 < n2; ++i2) {
                    String ln = wr.get(i2);
                    float x = ((float)W - (float)Hud.tw(tr, ln, st) * ts) / 2.0f;
                    float y = cy + (float)(i2 * 10) * ts;
                    if (karaoke) {
                        Hud.drawKaraoke(ctx, tr, ln, x, y, base, th.accent(), sungChars - (double)off, ts, st);
                    } else {
                        Hud.drawS(ctx, tr, ln, x, y, base, true, ts, st);
                    }
                    off += ln.length() + 1;
                }
                Hud.centeredS(ctx, tr, Hud.fit(tr, next, maxW, st), W, ly + 34.0f * ts + shift, Hud.alpha(th.dim(), e), ts, st);
            }
        }
        m.pop();
        if (cfg.floating) {
            if (lstate == 1 && !lines.isEmpty()) {
                if (idx >= 0) {
                    String ct = lines.get(idx).text();
                    Floating.tick(tid, idx, ct, lines.get(idx).timeMs(), Hud.singDuration(lines, idx, ct.length()), cfg);
                } else {
                    Floating.tick(tid, idx, "", 0L, 1L, cfg);
                }
            }
            Floating.render(ctx, cfg, tr, st, th);
        }
    }
}

