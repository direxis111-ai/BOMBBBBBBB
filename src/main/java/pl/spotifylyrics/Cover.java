package pl.spotifylyrics;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Cover {
    private static final Identifier ID = Identifier.of((String)"spotifylyrics", (String)"cover");
    private static final int S = 96;
    private static volatile String loadedKey = "";
    private static volatile boolean ready = false;

    private Cover() {
    }

    public static void load(String key, String path) {
        Thread t = new Thread(() -> {
            try {
                byte[] bytes = Files.readAllBytes(Path.of(path, new String[0]));
                NativeImage src = NativeImage.read((InputStream)new ByteArrayInputStream(bytes));
                NativeImage out = new NativeImage(NativeImage.Format.RGBA, 96, 96, false);
                int sw = src.getWidth();
                int sh = src.getHeight();
                int side = Math.min(sw, sh);
                int ox = (sw - side) / 2;
                int oy = (sh - side) / 2;
                double step = (double)side / 96.0;
                double rad = 19.200000000000003;
                for (int y = 0; y < 96; ++y) {
                    for (int x = 0; x < 96; ++x) {
                        int x0 = ox + (int)((double)x * step);
                        int x1 = Math.max(x0 + 1, ox + (int)((double)(x + 1) * step));
                        int y0 = oy + (int)((double)y * step);
                        int y1 = Math.max(y0 + 1, oy + (int)((double)(y + 1) * step));
                        int sx = Math.max(1, (x1 - x0) / 3);
                        int sy = Math.max(1, (y1 - y0) / 3);
                        long r = 0L;
                        long g = 0L;
                        long b = 0L;
                        long a = 0L;
                        int n = 0;
                        for (int yy = y0; yy < y1 && yy < sh; yy += sy) {
                            for (int xx = x0; xx < x1 && xx < sw; xx += sx) {
                                int c = src.getColorArgb(xx, yy);
                                a += (long)(c >>> 24);
                                r += (long)(c >> 16 & 0xFF);
                                g += (long)(c >> 8 & 0xFF);
                                b += (long)(c & 0xFF);
                                ++n;
                            }
                        }
                        if (n == 0) {
                            n = 1;
                        }
                        double cx = (double)x + 0.5;
                        double cy = (double)y + 0.5;
                        double dx = Math.max(0.0, Math.max(rad - cx, cx - (96.0 - rad)));
                        double dy = Math.max(0.0, Math.max(rad - cy, cy - (96.0 - rad)));
                        double cov = Math.max(0.0, Math.min(1.0, rad - Math.hypot(dx, dy) + 0.5));
                        int alpha = (int)((double)Math.min(255L, a / (long)n) * cov);
                        out.setColorArgb(x, y, alpha << 24 | (int)(r / (long)n) << 16 | (int)(g / (long)n) << 8 | (int)(b / (long)n));
                    }
                }
                src.close();
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.execute(() -> {
                    NativeImageBackedTexture tex = new NativeImageBackedTexture(out);
                    tex.setFilter(true, false);
                    mc.getTextureManager().registerTexture(ID, (AbstractTexture)tex);
                    loadedKey = key;
                    ready = true;
                });
            }
            catch (Throwable e) {
                System.err.println("[SpotifyLyrics] Nie mo\u017cna wczyta\u0107 ok\u0142adki: " + String.valueOf(e));
            }
        }, "SpotifyLyrics-Cover");
        t.setDaemon(true);
        t.start();
    }

    public static boolean draw(DrawContext ctx, int x, int y, int size, String key) {
        if (!ready || !key.equals(loadedKey)) {
            return false;
        }
        ctx.drawTexture(RenderLayer::getGuiTextured, ID, x, y, 0.0f, 0.0f, size, size, 96, 96, 96, 96);
        return true;
    }
}

