package pl.spotifylyrics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
    public boolean enabled = true;
    public boolean showLyrics = true;
    public boolean karaoke = true;
    public boolean animations = true;
    public String font = "minecraft:default";
    public boolean bold = false;
    public String theme = "Niebieski";
    public int x = 8;
    public int y = 8;
    public float scale = 1.0f;
    public int width = 190;
    public float textScale = 1.0f;
    public int lyricsOffsetMs = 0;
    public boolean floating = false;
    public float floatingSeconds = 5.0f;
    public float holoSize = 1.0f;
    public float holoMinDist = 2.5f;
    public float holoMaxDist = 5.0f;
    public int holoCenterGap = 35;
    public int holoMode = 1;
    public int holoFrontSpread = 25;
    public boolean holoBillboard = false;
    public boolean cover = true;
    public boolean debug = false;
    public Map<String, Integer> trackOffsets = new HashMap<String, Integer>();
    public String customBg = "#E6101820";
    public String customBorder = "#FF00E5A0";
    public String customAccent = "#FF00E5A0";
    public String customText = "#FFFFFFFF";
    public String customDim = "#FF8899AA";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotifylyrics.json");
    }

    public static Config get() {
        return instance;
    }

    public static void load() {
        try {
            Config c;
            Path p = Config.path();
            if (Files.exists(p, new LinkOption[0]) && (c = (Config)GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Config.class)) != null) {
                instance = c;
            }
        }
        catch (Exception e) {
            System.err.println("[SpotifyLyrics] Nie mo\u017cna wczyta\u0107 configu: " + String.valueOf(e));
        }
        Config.sanitize();
        Config.save();
    }

    private static void sanitize() {
        Config c = instance;
        if (c.font == null) {
            c.font = "minecraft:default";
        }
        if (c.theme == null) {
            c.theme = "Niebieski";
        }
        c.width = Math.max(120, Math.min(360, c.width == 0 ? 190 : c.width));
        if (c.textScale < 0.5f || c.textScale > 2.5f) {
            c.textScale = 1.0f;
        }
        if (c.scale < 0.4f || c.scale > 3.0f) {
            c.scale = 1.0f;
        }
        if (c.holoSize <= 0.0f) {
            c.holoSize = 1.0f;
        }
        if (c.holoMinDist <= 0.0f) {
            c.holoMinDist = 2.5f;
        }
        if (c.holoMaxDist < c.holoMinDist) {
            c.holoMaxDist = c.holoMinDist + 1.0f;
        }
        if (c.floatingSeconds < 1.0f) {
            c.floatingSeconds = 5.0f;
        }
        if (c.trackOffsets == null) {
            c.trackOffsets = new HashMap<String, Integer>();
        }
        if (c.holoFrontSpread < 5 || c.holoFrontSpread > 90) {
            c.holoFrontSpread = 25;
        }
        if (c.holoMode != 0 && c.holoMode != 1) {
            c.holoMode = 1;
        }
    }

    public int trackOffset(String id) {
        Integer v = id == null ? null : this.trackOffsets.get(id);
        return v == null ? 0 : v;
    }

    public int addTrackOffset(String id, int delta) {
        int v = this.trackOffset(id) + delta;
        this.setTrackOffset(id, v);
        return v;
    }

    public void setTrackOffset(String id, int v) {
        if (id == null) {
            return;
        }
        if ((v = Math.max(-15000, Math.min(15000, v))) == 0) {
            this.trackOffsets.remove(id);
        } else {
            this.trackOffsets.put(id, v);
        }
        if (this.trackOffsets.size() > 800) {
            this.trackOffsets.clear();
        }
        Config.save();
    }

    public static synchronized void save() {
        try {
            Files.writeString(Config.path(), (CharSequence)GSON.toJson((Object)instance), StandardCharsets.UTF_8, new OpenOption[0]);
        }
        catch (IOException e) {
            System.err.println("[SpotifyLyrics] Nie mo\u017cna zapisa\u0107 configu: " + String.valueOf(e));
        }
    }
}

