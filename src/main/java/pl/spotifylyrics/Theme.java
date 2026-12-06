package pl.spotifylyrics;

import java.util.ArrayList;
import java.util.List;
import pl.spotifylyrics.Config;

public record Theme(String name, int bg, int border, int accent, int text, int dim) {
    private static final List<Theme> BUILT_IN = List.of(new Theme("Niebieski", -435479757, -14776091, -11549705, -1, -8411447), new Theme("Pomara\u0144czowy", -433384438, -34280, -23988, -3098, -3564940), new Theme("Spotify", -435023342, -14829228, -14756000, -1, -6642787), new Theme("Fiolet", -434500818, -4961025, -2080517, -1, -5665839), new Theme("R\u00f3\u017cowy", -433188832, -36955, -24892, -3850, -3110232), new Theme("Czerwony", -433715192, -50384, -38050, -1, -3568762), new Theme("Midnight", -267382768, -12961222, -1, -1118482, -7829368), new Theme("Szk\u0142o", 0x70000000, -2130706433, -1, -1, -3355444));

    public static List<Theme> all() {
        ArrayList<Theme> l = new ArrayList<Theme>(BUILT_IN);
        Config c = Config.get();
        l.add(new Theme("W\u0142asny", Theme.parse(c.customBg, -435152864), Theme.parse(c.customBorder, -16718432), Theme.parse(c.customAccent, -16718432), Theme.parse(c.customText, -1), Theme.parse(c.customDim, -7824982)));
        return l;
    }

    public static Theme byName(String name) {
        for (Theme t : Theme.all()) {
            if (!t.name().equals(name)) continue;
            return t;
        }
        return BUILT_IN.get(0);
    }

    private static int parse(String s, int fallback) {
        try {
            String h = s.trim().replace("#", "");
            long v = Long.parseLong(h, 16);
            if (h.length() <= 6) {
                v |= 0xFF000000L;
            }
            return (int)v;
        }
        catch (Exception e) {
            return fallback;
        }
    }
}

