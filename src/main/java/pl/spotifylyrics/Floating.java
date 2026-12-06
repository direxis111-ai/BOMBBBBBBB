package pl.spotifylyrics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.StringVisitable;
import org.joml.Matrix4f;
import pl.spotifylyrics.Config;
import pl.spotifylyrics.Hud;
import pl.spotifylyrics.Theme;

public final class Floating {
    private static final List<Item> items = new ArrayList<Item>();
    private static String lastTid = "";
    private static int lastIdx = -2;

    private Floating() {
    }

    public static void tick(String tid, int idx, String text, long start, long span, Config cfg) {
        if (!tid.equals(lastTid)) {
            lastTid = tid;
            lastIdx = idx;
            return;
        }
        if (idx == lastIdx) {
            return;
        }
        lastIdx = idx;
        if (text == null || text.isBlank()) {
            return;
        }
        Floating.spawn(text, tid, start, span, cfg);
    }

    private static void spawn(String text, String tid, long start, long span, Config cfg) {
        double nz;
        double nx;
        double len;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d cp = cam.getPos();
        float yaw = cam.getYaw();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double minD = Math.max(0.5, (double)cfg.holoMinDist);
        double maxD = Math.max(minD + 0.5, (double)cfg.holoMaxDist);
        boolean front = cfg.holoMode == 1;
        double gap = Math.max(0, Math.min(150, cfg.holoCenterGap));
        double lim = Math.max(gap + 15.0, 120.0);
        double spread = Math.max(5, Math.min(90, cfg.holoFrontSpread));
        double bx = cp.x;
        double by = cp.y;
        double bz = cp.z;
        for (int attempt = 0; attempt < 14; ++attempt) {
            double dy;
            double off;
            if (front) {
                off = (r.nextDouble() * 2.0 - 1.0) * spread;
                dy = -0.35 + r.nextDouble() * 1.2;
            } else {
                off = gap + r.nextDouble() * (lim - gap);
                if (r.nextBoolean()) {
                    off = -off;
                }
                dy = -0.6 + r.nextDouble() * 1.8;
            }
            double ang = Math.toRadians((double)yaw + off);
            double d = minD + r.nextDouble() * (maxD - minD);
            double x = cp.x - Math.sin(ang) * d;
            double z = cp.z + Math.cos(ang) * d;
            double y = cp.y + dy;
            bx = x;
            by = y;
            bz = z;
            boolean ok = true;
            for (Item it : items) {
                double dx = it.x - x;
                double dyy = it.y - y;
                double dz = it.z - z;
                if (!(dx * dx + dyy * dyy + dz * dz < 0.9)) continue;
                ok = false;
                break;
            }
            if (ok) break;
        }
        if ((len = Math.hypot(nx = cp.x - bx, nz = cp.z - bz)) < 1.0E-4) {
            nx = Math.sin(Math.toRadians(yaw));
            nz = -Math.cos(Math.toRadians(yaw));
            len = 1.0;
        }
        items.add(new Item(text, bx, by, bz, nx / len, nz / len, System.nanoTime(), tid, start, span));
        while (items.size() > 8) {
            items.remove(0);
        }
    }

    private static Text karaokeText(String s, double n, int base, int sung, Style st) {
        MutableText out = Text.empty();
        int len = s.length();
        int whole = (int)Math.floor(Math.max(0.0, Math.min((double)len, n)));
        if (whole > 0) {
            out.append((Text)Text.literal((String)s.substring(0, whole)).setStyle(st.withColor(sung & 0xFFFFFF)));
        }
        int next = whole;
        if (whole < len && n > (double)whole) {
            int c = Hud.lerp(base, sung, (float)(n - (double)whole));
            out.append((Text)Text.literal((String)s.substring(whole, whole + 1)).setStyle(st.withColor(c & 0xFFFFFF)));
            next = whole + 1;
        }
        if (next < len) {
            out.append((Text)Text.literal((String)s.substring(next)).setStyle(st.withColor(base & 0xFFFFFF)));
        }
        return out;
    }

    private static double[] proj(Vec3d w, Vec3d cp, Vec3d fwd, Vec3d right, Vec3d up, double tanH, double aspect, int sw, int sh) {
        Vec3d rel = w.subtract(cp);
        double zc = rel.dotProduct(fwd);
        if (zc < 0.1) {
            return null;
        }
        double xc = rel.dotProduct(right);
        double yc = rel.dotProduct(up);
        return new double[]{(xc / (zc * tanH * aspect) * 0.5 + 0.5) * (double)sw, (0.5 - yc / (zc * tanH) * 0.5) * (double)sh, zc};
    }

    public static void render(DrawContext ctx, Config cfg, TextRenderer tr, Style st, Theme th) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || items.isEmpty()) {
            return;
        }
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d cp = cam.getPos();
        Vec3d fwd = Vec3d.fromPolar((float)cam.getPitch(), (float)cam.getYaw());
        Vec3d right = fwd.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
        Vec3d up = right.crossProduct(fwd);
        double tanH = Math.tan(Math.toRadians(((Integer)mc.options.getFov().getValue()).intValue()) / 2.0);
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        double aspect = (double)mc.getWindow().getFramebufferWidth() / (double)Math.max(1, mc.getWindow().getFramebufferHeight());
        double pix = 0.3 * (double)cfg.holoSize / 9.0;
        Vec3d upV = new Vec3d(0.0, 1.0, 0.0);
        long now = System.nanoTime();
        float life = Math.max(1.0f, cfg.floatingSeconds);
        Iterator<Item> it = items.iterator();
        while (it.hasNext()) {
            float edge;
            float alpha;
            float mc2;
            float mb;
            float md;
            float ma;
            double sc;
            double facing;
            double l;
            Item i = it.next();
            float age = (float)(now - i.born) / 1.0E9f;
            if (age >= life) {
                it.remove();
                continue;
            }
            float a = Math.min(1.0f, age / 0.3f) * Math.min(1.0f, (life - age) / 1.0f);
            if (a < 0.05f) continue;
            double dxc = cp.x - i.x;
            double dyc = cp.y - i.y;
            double dzc = cp.z - i.z;
            double dist = Math.max(1.0E-6, Math.sqrt(dxc * dxc + dyc * dyc + dzc * dzc));
            double nx = i.nx;
            double nz = i.nz;
            if (cfg.holoBillboard && (l = Math.hypot(dxc, dzc)) > 1.0E-4) {
                nx = dxc / l;
                nz = dzc / l;
            }
            double sign = (facing = (nx * dxc + nz * dzc) / dist) >= 0.0 ? 1.0 : -1.0;
            Vec3d r = new Vec3d(nz * sign, 0.0, -nx * sign);
            Vec3d P = new Vec3d(i.x, i.y, i.z);
            double[] sO = Floating.proj(P, cp, fwd, right, up, tanH, aspect, sw, sh);
            double[] sX = Floating.proj(P.add(r.multiply(10.0 * pix)), cp, fwd, right, up, tanH, aspect, sw, sh);
            double[] sY = Floating.proj(P.add(upV.multiply(-10.0 * pix)), cp, fwd, right, up, tanH, aspect, sw, sh);
            if (sO == null || sX == null || sY == null || sO[2] < 0.3 || (sc = Math.sqrt(Math.abs((double)(ma = (float)((sX[0] - sO[0]) / 10.0)) * (double)(md = (float)((sY[1] - sO[1]) / 10.0)) - (double)(mb = (float)((sX[1] - sO[1]) / 10.0)) * (double)(mc2 = (float)((sY[0] - sO[0]) / 10.0))))) < 0.12 || sc > 14.0 || sO[0] < -400.0 || sO[0] > (double)(sw + 400) || sO[1] < -200.0 || sO[1] > (double)(sh + 200) || (alpha = a * (edge = (float)Math.min(1.0, Math.abs(facing) * 3.5))) < 0.05f) continue;
            double n = i.tid.equals(Hud.lastTid) ? Hud.weighted(i.text, (double)(Hud.lastP - i.start) / (double)Math.max(1L, i.span)) : (double)i.text.length();
            Text t = Floating.karaokeText(i.text, n, th.text(), th.accent(), st);
            int w = tr.getWidth((StringVisitable)t);
            MatrixStack m = ctx.getMatrices();
            m.push();
            m.multiplyPositionMatrix(new Matrix4f(ma, mb, 0.0f, 0.0f, mc2, md, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, (float)sO[0], (float)sO[1], 0.0f, 1.0f));
            ctx.drawText(tr, t, -w / 2, -4, (int)(alpha * 255.0f) << 24 | 0xFFFFFF, true);
            m.pop();
        }
    }

    private record Item(String text, double x, double y, double z, double nx, double nz, long born, String tid, long start, long span) {
    }
}

