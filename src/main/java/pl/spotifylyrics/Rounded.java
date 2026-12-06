package pl.spotifylyrics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

public final class Rounded {
    private Rounded() {
    }

    private static int k(DrawContext c) {
        double gs = MinecraftClient.getInstance().getWindow().getScaleFactor();
        float sx = c.getMatrices().peek().getPositionMatrix().m00();
        int k = (int)Math.round(gs * (double)sx);
        return Math.max(1, Math.min(8, k));
    }

    private static int ins(int y, int R) {
        double dy = (double)(R - y) - 0.5;
        return (int)Math.round((double)R - Math.sqrt(Math.max(0.0, (double)R * (double)R - dy * dy)));
    }

    public static void fill(DrawContext c, int x, int y, int w, int h, int r, int color) {
        int K = Rounded.k(c);
        MatrixStack m = c.getMatrices();
        m.push();
        m.translate((float)x, (float)y, 0.0f);
        m.scale(1.0f / (float)K, 1.0f / (float)K, 1.0f);
        int W = w * K;
        int H = h * K;
        int R = Math.min(r * K, Math.min(W, H) / 2);
        for (int i = 0; i < R; ++i) {
            int o = Rounded.ins(i, R);
            c.fill(o, i, W - o, i + 1, color);
            c.fill(o, H - 1 - i, W - o, H - i, color);
        }
        c.fill(0, R, W, H - R, color);
        m.pop();
    }

    public static void box(DrawContext c, int x, int y, int w, int h, int r, int bg, int border) {
        int K = Rounded.k(c);
        MatrixStack m = c.getMatrices();
        m.push();
        m.translate((float)x, (float)y, 0.0f);
        m.scale(1.0f / (float)K, 1.0f / (float)K, 1.0f);
        int W = w * K;
        int H = h * K;
        int R = Math.min(r * K, Math.min(W, H) / 2);
        int T = K;
        int Ri = Math.max(0, R - T);
        for (int i = 0; i < R; ++i) {
            int o = Rounded.ins(i, R);
            int[] rows = new int[]{i, H - 1 - i};
            if (i < T) {
                for (int ry : rows) {
                    c.fill(o, ry, W - o, ry + 1, border);
                }
                continue;
            }
            int yi = i - T;
            int oi = T + (yi < Ri ? Rounded.ins(yi, Ri) : 0);
            if (oi < o + 1) {
                oi = o + 1;
            }
            for (int ry : rows) {
                c.fill(o, ry, oi, ry + 1, border);
                c.fill(W - oi, ry, W - o, ry + 1, border);
                c.fill(oi, ry, W - oi, ry + 1, bg);
            }
        }
        c.fill(0, R, T, H - R, border);
        c.fill(W - T, R, W, H - R, border);
        c.fill(T, R, W - T, H - R, bg);
        m.pop();
    }
}

