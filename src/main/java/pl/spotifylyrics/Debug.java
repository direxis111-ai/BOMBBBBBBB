package pl.spotifylyrics;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import net.fabricmc.loader.api.FabricLoader;

/** Prosty log diagnostyczny - wlaczany w config/spotifylyrics.json ("debug": true). */
public final class Debug {
    private static long lastSize = 0L;

    private Debug() {
    }

    public static synchronized void log(String msg) {
        if (!Config.get().debug) {
            return;
        }
        try {
            Path p = FabricLoader.getInstance().getConfigDir().resolve("spotifylyrics-debug.log");
            if (Files.exists(p) && Files.size(p) > 512_000L) {
                Files.delete(p);
            }
            Files.writeString(p, LocalTime.now() + "  " + msg + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }
}
