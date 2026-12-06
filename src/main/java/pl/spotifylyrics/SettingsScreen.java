package pl.spotifylyrics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.MutableText;
import net.minecraft.text.StringVisitable;
import net.minecraft.registry.entry.RegistryEntry;
import pl.spotifylyrics.Config;
import pl.spotifylyrics.Hud;
import pl.spotifylyrics.Rounded;
import pl.spotifylyrics.SpotifyService;
import pl.spotifylyrics.Theme;

public class SettingsScreen
extends Screen {
    private final Screen parent;
    private final List<Hit> hits = new ArrayList<Hit>();
    private final Map<String, Float> anim = new HashMap<String, Float>();
    private DrawContext g;
    private TextRenderer tr;
    private Config cfg;
    private Theme th;
    private int mouseX;
    private int mouseY;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private int viewTop;
    private int viewBot;
    private int contentH;
    private double scroll;
    private boolean dragging;
    private double grabX;
    private double grabY;

    public SettingsScreen(Screen parent) {
        super((Text)Text.literal((String)"Spotify Lyrics HUD"));
        this.parent = parent;
    }

    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    private boolean hover(int x, int y, int w, int h, boolean scrolls) {
        if (scrolls && (this.mouseY < this.viewTop || this.mouseY > this.viewBot)) {
            return false;
        }
        return this.mouseX >= x && this.mouseX < x + w && this.mouseY >= y && this.mouseY < y + h;
    }

    private float anim(String key, float target) {
        float v = this.anim.getOrDefault(key, Float.valueOf(target)).floatValue();
        if (Math.abs(target - (v += (target - v) * 0.3f)) < 0.01f) {
            v = target;
        }
        this.anim.put(key, Float.valueOf(v));
        return v;
    }

    private int section(String title, int x0, int y) {
        this.g.fill(x0, (y += 4) + 1, x0 + 3, y + 10, this.th.accent());
        this.g.drawText(this.tr, title, x0 + 8, y + 1, this.th.accent(), false);
        return y + 17;
    }

    private int toggle(String label, boolean val, Runnable flip, int x0, int iw, int y) {
        boolean hv = this.hover(x0 - 4, y - 1, iw + 8, 22, true);
        if (hv) {
            Rounded.fill(this.g, x0 - 4, y - 1, iw + 8, 22, 6, 0x22FFFFFF);
        }
        this.g.drawText(this.tr, label, x0, y + 6, -1, false);
        float t = this.anim(label, val ? 1.0f : 0.0f);
        int tx = x0 + iw - 32;
        int ty = y + 3;
        Rounded.fill(this.g, tx, ty, 30, 14, 7, Hud.lerp(-12959929, this.th.accent(), t));
        Rounded.fill(this.g, tx + 2 + Math.round(16.0f * t), ty + 2, 10, 10, 5, -1);
        this.hits.add(new Hit(x0 - 4, y - 1, iw + 8, 22, true, flip));
        return y + 24;
    }

    private void smallBtn(int x, int y, int w, String label, Runnable action) {
        boolean hv = this.hover(x, y, w, 18, true);
        Rounded.fill(this.g, x, y, w, 18, 5, hv ? -12762030 : -14012616);
        this.g.drawText(this.tr, label, x + (w - this.tr.getWidth(label)) / 2, y + 5, -1, false);
        this.hits.add(new Hit(x, y, w, 18, true, action));
    }

    private int stepper(String label, String value, Runnable minus, Runnable plus, Runnable reset, int x0, int iw, int y) {
        this.g.drawText(this.tr, label, x0, y + 6, -1, false);
        int bw = 18;
        int vw = 74;
        int minusX = x0 + iw - (bw * 2 + vw + 4);
        int valX = minusX + bw + 2;
        int plusX = valX + vw + 2;
        this.smallBtn(minusX, y + 1, bw, "-", minus);
        boolean hv = this.hover(valX, y + 1, vw, 18, true);
        Rounded.fill(this.g, valX, y + 1, vw, 18, 5, hv ? -13354426 : -14605012);
        this.g.drawText(this.tr, value, valX + (vw - this.tr.getWidth(value)) / 2, y + 6, this.th.accent(), false);
        this.hits.add(new Hit(valX, y + 1, vw, 18, true, reset));
        this.smallBtn(plusX, y + 1, bw, "+", plus);
        return y + 24;
    }

    private int swatches(int x0, int iw, int y) {
        List<Theme> ts = Theme.all();
        int gap = 6;
        int cw = (iw - gap * 2) / 3;
        int ch = 38;
        for (int i = 0; i < ts.size(); ++i) {
            Theme t = ts.get(i);
            int cx = x0 + i % 3 * (cw + gap);
            int cy = y + i / 3 * (ch + gap);
            boolean sel = t.name().equals(this.cfg.theme);
            if (sel) {
                Rounded.box(this.g, cx - 2, cy - 2, cw + 4, ch + 4, 10, 0, this.th.accent());
            }
            Rounded.box(this.g, cx, cy, cw, ch, 8, 0xFF000000 | t.bg() & 0xFFFFFF, 0xFF000000 | t.border() & 0xFFFFFF);
            String name = this.tr.trimToWidth(t.name(), cw - 6);
            this.g.drawText(this.tr, name, cx + (cw - this.tr.getWidth(name)) / 2, cy + 7, 0xFF000000 | t.accent() & 0xFFFFFF, false);
            Rounded.fill(this.g, cx + cw / 2 - 9, cy + 22, 8, 8, 4, 0xFF000000 | t.accent() & 0xFFFFFF);
            Rounded.fill(this.g, cx + cw / 2 + 1, cy + 22, 8, 8, 4, 0xFF000000 | t.dim() & 0xFFFFFF);
            String nm = t.name();
            this.hits.add(new Hit(cx, cy, cw, ch, true, () -> {
                this.cfg.theme = nm;
            }));
        }
        int rows = (ts.size() + 2) / 3;
        return y + rows * (ch + gap) + 4;
    }

    private int fontChips(int x0, int iw, int y) {
        int gap = 6;
        int cw = (iw - gap) / 2;
        int ch = 22;
        int sel = Hud.fontIndex(this.cfg);
        for (int i = 0; i < Hud.FONTS.length; ++i) {
            boolean s;
            int cx = x0 + i % 2 * (cw + gap);
            int cy = y + i / 2 * (ch + 4);
            boolean hv = this.hover(cx, cy, cw, ch, true);
            boolean bl = s = i == sel;
            Rounded.box(this.g, cx, cy, cw, ch, 7, s ? -13748927 : (hv ? -14012616 : -14605012), s ? this.th.accent() : -13354426);
            MutableText label = Text.literal((String)Hud.FONTS[i][1]).setStyle(Style.EMPTY.withFont(Identifier.of((String)Hud.FONTS[i][0])));
            this.g.drawText(this.tr, (Text)label, cx + (cw - this.tr.getWidth((StringVisitable)label)) / 2, cy + 7, -1, false);
            String id = Hud.FONTS[i][0];
            this.hits.add(new Hit(cx, cy, cw, ch, true, () -> {
                this.cfg.font = id;
            }));
        }
        int rows = (Hud.FONTS.length + 1) / 2;
        return y + rows * (ch + 4) + 4;
    }

    private void button(int x, int y, int w, String label, boolean primary, Runnable action) {
        boolean hv = this.hover(x, y, w, 22, false);
        int bg = primary ? (hv ? Hud.lerp(this.th.accent(), -1, 0.25f) : this.th.accent()) : (hv ? -12762030 : -14012616);
        Rounded.fill(this.g, x, y, w, 22, 8, bg);
        this.g.drawText(this.tr, label, x + (w - this.tr.getWidth(label)) / 2, y + 7, primary ? -15724528 : -1, false);
        this.hits.add(new Hit(x, y, w, 22, false, action));
    }

    private static String f1(double v) {
        return String.valueOf((double)Math.round(v * 10.0) / 10.0);
    }

    private static float clampf(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, (float)Math.round(v * 100.0f) / 100.0f));
    }

    private int content(int x0, int iw, int y) {
        y = this.section("OG\u00d3LNE", x0, y);
        y = this.toggle("Mod w\u0142\u0105czony", this.cfg.enabled, () -> {
            this.cfg.enabled = !this.cfg.enabled;
        }, x0, iw, y);
        y = this.toggle("Tekst piosenki", this.cfg.showLyrics, () -> {
            this.cfg.showLyrics = !this.cfg.showLyrics;
        }, x0, iw, y);
        y = this.toggle("Karaoke (pod\u015bwietlanie)", this.cfg.karaoke, () -> {
            this.cfg.karaoke = !this.cfg.karaoke;
        }, x0, iw, y);
        y = this.toggle("Animacje", this.cfg.animations, () -> {
            this.cfg.animations = !this.cfg.animations;
        }, x0, iw, y);
        y = this.toggle("Ok\u0142adka albumu", this.cfg.cover, () -> {
            this.cfg.cover = !this.cfg.cover;
        }, x0, iw, y);
        y = this.section("MOTYW", x0, y + 4);
        y = this.swatches(x0, iw, y);
        y = this.section("CZCIONKA", x0, y + 2);
        y = this.fontChips(x0, iw, y);
        y = this.toggle("Pogrubienie", this.cfg.bold, () -> {
            this.cfg.bold = !this.cfg.bold;
        }, x0, iw, y);
        y = this.section("OKNO I TEKST", x0, y + 4);
        y = this.stepper("Rozmiar okna", Math.round(this.cfg.scale * 100.0f) + "%", () -> {
            this.cfg.scale = SettingsScreen.clampf(this.cfg.scale - 0.1f, 0.5f, 2.0f);
        }, () -> {
            this.cfg.scale = SettingsScreen.clampf(this.cfg.scale + 0.1f, 0.5f, 2.0f);
        }, () -> {
            this.cfg.scale = 1.0f;
        }, x0, iw, y);
        y = this.stepper("Szeroko\u015b\u0107", String.valueOf(this.cfg.width), () -> {
            this.cfg.width = Math.max(120, this.cfg.width - 10);
        }, () -> {
            this.cfg.width = Math.min(360, this.cfg.width + 10);
        }, () -> {
            this.cfg.width = 190;
        }, x0, iw, y);
        y = this.stepper("Rozmiar tekstu", Math.round(this.cfg.textScale * 100.0f) + "%", () -> {
            this.cfg.textScale = SettingsScreen.clampf(this.cfg.textScale - 0.1f, 0.6f, 1.8f);
        }, () -> {
            this.cfg.textScale = SettingsScreen.clampf(this.cfg.textScale + 0.1f, 0.6f, 1.8f);
        }, () -> {
            this.cfg.textScale = 1.0f;
        }, x0, iw, y);
        y = this.stepper("Synchronizacja", this.cfg.lyricsOffsetMs + " ms", () -> {
            this.cfg.lyricsOffsetMs = Math.max(-10000, this.cfg.lyricsOffsetMs - 100);
        }, () -> {
            this.cfg.lyricsOffsetMs = Math.min(10000, this.cfg.lyricsOffsetMs + 100);
        }, () -> {
            this.cfg.lyricsOffsetMs = 0;
        }, x0, iw, y);
        SpotifyService.Track ct = SpotifyService.track;
        String tid = ct == null ? null : ct.id;
        y = this.stepper("Ta piosenka ( [ ] )", (String)(tid == null ? "-" : this.cfg.trackOffset(tid) + " ms"), () -> {
            if (tid != null) {
                this.cfg.addTrackOffset(tid, -50);
            }
        }, () -> {
            if (tid != null) {
                this.cfg.addTrackOffset(tid, 50);
            }
        }, () -> {
            if (tid != null) {
                this.cfg.setTrackOffset(tid, 0);
            }
        }, x0, iw, y);
        y = this.section("NAPISY W \u015aWIECIE", x0, y + 4);
        y = this.toggle("Napisy w \u015bwiecie (klawisz H)", this.cfg.floating, () -> {
            this.cfg.floating = !this.cfg.floating;
        }, x0, iw, y);
        y = this.stepper("Pojawiaj\u0105 si\u0119", this.cfg.holoMode == 1 ? "Przed tob\u0105" : "Dooko\u0142a", () -> {
            this.cfg.holoMode = 1 - this.cfg.holoMode;
        }, () -> {
            this.cfg.holoMode = 1 - this.cfg.holoMode;
        }, () -> {
            this.cfg.holoMode = 1;
        }, x0, iw, y);
        y = this.stepper("Rozrzut przed tob\u0105", "\u00b1" + this.cfg.holoFrontSpread + "\u00b0", () -> {
            this.cfg.holoFrontSpread = Math.max(5, this.cfg.holoFrontSpread - 5);
        }, () -> {
            this.cfg.holoFrontSpread = Math.min(90, this.cfg.holoFrontSpread + 5);
        }, () -> {
            this.cfg.holoFrontSpread = 25;
        }, x0, iw, y);
        y = this.toggle("Obracaj do gracza (billboard)", this.cfg.holoBillboard, () -> {
            this.cfg.holoBillboard = !this.cfg.holoBillboard;
        }, x0, iw, y);
        y = this.stepper("Rozmiar napis\u00f3w", Math.round(this.cfg.holoSize * 100.0f) + "%", () -> {
            this.cfg.holoSize = SettingsScreen.clampf(this.cfg.holoSize - 0.1f, 0.4f, 4.0f);
        }, () -> {
            this.cfg.holoSize = SettingsScreen.clampf(this.cfg.holoSize + 0.1f, 0.4f, 4.0f);
        }, () -> {
            this.cfg.holoSize = 1.0f;
        }, x0, iw, y);
        y = this.stepper("Min. odleg\u0142o\u015b\u0107", SettingsScreen.f1(this.cfg.holoMinDist) + " m", () -> {
            this.cfg.holoMinDist = SettingsScreen.clampf(this.cfg.holoMinDist - 0.5f, 1.0f, 12.0f);
        }, () -> {
            this.cfg.holoMinDist = SettingsScreen.clampf(this.cfg.holoMinDist + 0.5f, 1.0f, 12.0f);
            if (this.cfg.holoMaxDist < this.cfg.holoMinDist + 0.5f) {
                this.cfg.holoMaxDist = this.cfg.holoMinDist + 0.5f;
            }
        }, () -> {
            this.cfg.holoMinDist = 2.5f;
        }, x0, iw, y);
        y = this.stepper("Maks. odleg\u0142o\u015b\u0107", SettingsScreen.f1(this.cfg.holoMaxDist) + " m", () -> {
            this.cfg.holoMaxDist = SettingsScreen.clampf(Math.max(this.cfg.holoMinDist + 0.5f, this.cfg.holoMaxDist - 0.5f), 1.5f, 20.0f);
        }, () -> {
            this.cfg.holoMaxDist = SettingsScreen.clampf(this.cfg.holoMaxDist + 0.5f, 1.5f, 20.0f);
        }, () -> {
            this.cfg.holoMaxDist = Math.max(this.cfg.holoMinDist + 0.5f, 5.0f);
        }, x0, iw, y);
        y = this.stepper("Wolny \u015brodek (dooko\u0142a)", "\u00b1" + this.cfg.holoCenterGap + "\u00b0", () -> {
            this.cfg.holoCenterGap = Math.max(0, this.cfg.holoCenterGap - 5);
        }, () -> {
            this.cfg.holoCenterGap = Math.min(90, this.cfg.holoCenterGap + 5);
        }, () -> {
            this.cfg.holoCenterGap = 35;
        }, x0, iw, y);
        y = this.stepper("Czas widoczno\u015bci", Math.round(this.cfg.floatingSeconds) + " s", () -> {
            this.cfg.floatingSeconds = SettingsScreen.clampf(this.cfg.floatingSeconds - 1.0f, 2.0f, 20.0f);
        }, () -> {
            this.cfg.floatingSeconds = SettingsScreen.clampf(this.cfg.floatingSeconds + 1.0f, 2.0f, 20.0f);
        }, () -> {
            this.cfg.floatingSeconds = 5.0f;
        }, x0, iw, y);
        this.g.drawText(this.tr, "Klik w warto\u015b\u0107 = reset do domy\u015blnej", x0, y + 6, this.th.dim(), false);
        return y + 20;
    }

    public void render(DrawContext ctx, int mx, int my, float delta) {
        this.g = ctx;
        this.tr = this.textRenderer;
        this.cfg = Config.get();
        this.th = Theme.byName(this.cfg.theme);
        this.mouseX = mx;
        this.mouseY = my;
        this.hits.clear();
        Hud.render(ctx, true);
        this.pw = Math.min(310, this.width - 24);
        this.px = this.width - this.pw - 12;
        this.py = 12;
        this.ph = this.height - 24;
        int panelBg = 0xF2000000 | this.th.bg() & 0xFFFFFF;
        Rounded.box(ctx, this.px, this.py, this.pw, this.ph, 12, panelBg, 0xFF000000 | this.th.border() & 0xFFFFFF);
        ctx.drawText(this.tr, "\u266b  Spotify Lyrics HUD", this.px + 16, this.py + 12, this.th.accent(), true);
        String status = this.tr.trimToWidth(SpotifyService.status, this.pw - 32);
        ctx.drawText(this.tr, status, this.px + 16, this.py + 25, this.th.dim(), false);
        ctx.fill(this.px + 14, this.py + 38, this.px + this.pw - 14, this.py + 39, this.th.border() & 0xFFFFFF | 0x66000000);
        this.viewTop = this.py + 44;
        this.viewBot = this.py + this.ph - 36;
        int maxScroll = Math.max(0, this.contentH - (this.viewBot - this.viewTop));
        this.scroll = Math.max(0.0, Math.min(this.scroll, (double)maxScroll));
        int x0 = this.px + 16;
        int iw = this.pw - 32 - 6;
        int top = this.viewTop - (int)this.scroll;
        ctx.enableScissor(this.px + 4, this.viewTop, this.px + this.pw - 4, this.viewBot);
        int end = this.content(x0, iw, top);
        ctx.disableScissor();
        this.contentH = end - top;
        if (maxScroll > 0) {
            int trackH = this.viewBot - this.viewTop;
            int thumbH = Math.max(18, trackH * trackH / Math.max(1, this.contentH));
            int thumbY = this.viewTop + (int)((double)(trackH - thumbH) * (this.scroll / (double)maxScroll));
            Rounded.fill(ctx, this.px + this.pw - 12, this.viewTop, 4, trackH, 2, 0x33FFFFFF);
            Rounded.fill(ctx, this.px + this.pw - 12, thumbY, 4, thumbH, 2, this.th.accent());
        }
        int by = this.py + this.ph - 30;
        int bw = (this.pw - 32 - 6) / 2;
        this.button(this.px + 16, by, bw, "Piosenka od nowa", false, SpotifyService::resync);
        this.button(this.px + 16 + bw + 6, by, bw, "Gotowe", true, this::close);
        ctx.drawText(this.tr, "Przeci\u0105gnij okienko myszk\u0105, \u017ceby je przesun\u0105\u0107", 12, this.height - 14, -5592406, true);
    }

    private boolean inPanel(double mx, double my) {
        return mx >= (double)this.px && mx < (double)(this.px + this.pw) && my >= (double)this.py && my < (double)(this.py + this.ph);
    }

    private boolean overHud(double mx, double my) {
        return mx >= (double)this.cfg.x && mx <= (double)(this.cfg.x + Hud.boxW(this.cfg)) && my >= (double)this.cfg.y && my <= (double)(this.cfg.y + Hud.boxH(this.cfg));
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && this.inPanel(mx, my)) {
            for (int i = this.hits.size() - 1; i >= 0; --i) {
                Hit h = this.hits.get(i);
                if (!h.contains(mx, my) || h.scrolls() && (!(my >= (double)this.viewTop) || !(my <= (double)this.viewBot))) continue;
                this.client.getSoundManager().play((SoundInstance)PositionedSoundInstance.master((RegistryEntry)SoundEvents.UI_BUTTON_CLICK, (float)1.0f));
                h.action().run();
                return true;
            }
            return true;
        }
        if (button == 0 && this.cfg != null && this.overHud(mx, my)) {
            this.dragging = true;
            this.grabX = mx - (double)this.cfg.x;
            this.grabY = my - (double)this.cfg.y;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (this.dragging) {
            this.cfg.x = (int)Math.max(0.0, Math.min((double)(this.width - Hud.boxW(this.cfg)), mx - this.grabX));
            this.cfg.y = (int)Math.max(0.0, Math.min((double)(this.height - Hud.boxH(this.cfg)), my - this.grabY));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (this.dragging) {
            this.dragging = false;
            Config.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (this.inPanel(mx, my)) {
            this.scroll -= vertical * 22.0;
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    public void close() {
        Config.save();
        this.client.setScreen(this.parent);
    }

    private record Hit(int x, int y, int w, int h, boolean scrolls, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= (double)this.x && mx < (double)(this.x + this.w) && my >= (double)this.y && my < (double)(this.y + this.h);
        }
    }
}

