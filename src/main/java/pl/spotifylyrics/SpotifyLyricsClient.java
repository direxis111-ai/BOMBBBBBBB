package pl.spotifylyrics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.text.Text;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.Screen;
import pl.spotifylyrics.Config;
import pl.spotifylyrics.Hud;
import pl.spotifylyrics.SettingsScreen;
import pl.spotifylyrics.SpotifyService;

public class SpotifyLyricsClient
implements ClientModInitializer {
    public static KeyBinding openKey;
    public static KeyBinding resyncKey;
    public static KeyBinding holoKey;
    public static KeyBinding earlierKey;
    public static KeyBinding laterKey;

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding((KeyBinding)new KeyBinding(name, InputUtil.Type.KEYSYM, code, "category.spotifylyrics"));
    }

    private static void msg(MinecraftClient c, String s) {
        if (c.player != null) {
            c.player.sendMessage((Text)Text.literal((String)s), true);
        }
    }

    private static void nudge(MinecraftClient c, int delta) {
        SpotifyService.Track t = SpotifyService.track;
        if (t == null) {
            SpotifyLyricsClient.msg(c, "Nic teraz nie gra");
            return;
        }
        int v = Config.get().addTrackOffset(t.id, delta);
        SpotifyLyricsClient.msg(c, "Synchro tej piosenki: " + (v > 0 ? "+" : "") + v + " ms");
    }

    public void onInitializeClient() {
        try {
            Config.load();
            openKey = SpotifyLyricsClient.key("key.spotifylyrics.open", 75);
            resyncKey = SpotifyLyricsClient.key("key.spotifylyrics.resync", 74);
            holoKey = SpotifyLyricsClient.key("key.spotifylyrics.holo", 72);
            earlierKey = SpotifyLyricsClient.key("key.spotifylyrics.sync_earlier", 93);
            laterKey = SpotifyLyricsClient.key("key.spotifylyrics.sync_later", 91);
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                while (openKey.wasPressed()) {
                    client.setScreen((Screen)new SettingsScreen(client.currentScreen));
                }
                while (resyncKey.wasPressed()) {
                    SpotifyService.resync();
                }
                while (holoKey.wasPressed()) {
                    Config c = Config.get();
                    c.floating = !c.floating;
                    Config.save();
                    SpotifyLyricsClient.msg(client, "Napisy w \u015bwiecie: " + (c.floating ? "W\u0141" : "WY\u0141"));
                }
                while (earlierKey.wasPressed()) {
                    SpotifyLyricsClient.nudge(client, 100);
                }
                while (laterKey.wasPressed()) {
                    SpotifyLyricsClient.nudge(client, -100);
                }
            });
            HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
                try {
                    Hud.renderHud(ctx);
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
            });
            SpotifyService.start();
        }
        catch (Throwable t) {
            System.err.println("[SpotifyLyrics] Nie uda\u0142o si\u0119 uruchomi\u0107 moda: " + String.valueOf(t));
            t.printStackTrace();
        }
    }
}

