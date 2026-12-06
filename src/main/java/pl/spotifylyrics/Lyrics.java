package pl.spotifylyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pl.spotifylyrics.Http;
import pl.spotifylyrics.LyricLine;

public final class Lyrics {
    private static final Pattern TS = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)\\]");

    private Lyrics() {
    }

    public static Result fetch(String artist, String title, long durMs) {
        try {
            Result res;
            String a = Http.enc(artist.split("[,;]")[0].trim());
            String t = Http.enc(title);
            int dur = (int)Math.round((double)durMs / 1000.0);
            String url = "https://lrclib.net/api/get?artist_name=" + a + "&track_name=" + t + (String)(dur > 0 ? "&duration=" + dur : "");
            Http.Response r = Http.get(url, null);
            if (r.code() == 200 && (res = Lyrics.fromObj(JsonParser.parseString((String)r.body()).getAsJsonObject())) != null) {
                return res;
            }
            r = Http.get("https://lrclib.net/api/search?track_name=" + t + "&artist_name=" + a, null);
            if (r.code() == 200 && (res = Lyrics.bestSynced(JsonParser.parseString((String)r.body()).getAsJsonArray(), durMs)) != null) {
                return res;
            }
            r = Http.get("https://lrclib.net/api/search?q=" + Http.enc(artist + " " + title), null);
            if (r.code() == 200 && (res = Lyrics.bestSynced(JsonParser.parseString((String)r.body()).getAsJsonArray(), durMs)) != null) {
                return res;
            }
        }
        catch (Exception e) {
            System.err.println("[SpotifyLyrics] B\u0142\u0105d pobierania tekstu: " + String.valueOf(e));
        }
        return new Result(List.of(), 0L);
    }

    private static Result bestSynced(JsonArray arr, long durMs) {
        Result first = null;
        Result best = null;
        long bestDiff = Long.MAX_VALUE;
        for (JsonElement e : arr) {
            long d;
            Result r = Lyrics.fromObj(e.getAsJsonObject());
            if (r == null) continue;
            if (first == null) {
                first = r;
            }
            if (durMs <= 0L || r.durationMs() <= 0L || (d = Math.abs(r.durationMs() - durMs)) >= bestDiff) continue;
            bestDiff = d;
            best = r;
        }
        if (best != null && bestDiff <= 6000L) {
            return best;
        }
        return first;
    }

    private static Result fromObj(JsonObject o) {
        if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) {
            return null;
        }
        List<LyricLine> l = Lyrics.parse(o.get("syncedLyrics").getAsString());
        if (l.isEmpty()) {
            return null;
        }
        long dur = o.has("duration") && !o.get("duration").isJsonNull() ? (long)(o.get("duration").getAsDouble() * 1000.0) : 0L;
        return new Result(l, dur);
    }

    public static List<LyricLine> parse(String lrc) {
        ArrayList<LyricLine> out = new ArrayList<LyricLine>();
        for (String line : lrc.split("\\R")) {
            Matcher m = TS.matcher(line);
            ArrayList<Long> times = new ArrayList<Long>();
            int end = 0;
            while (m.find() && m.start() == end) {
                long min = Long.parseLong(m.group(1));
                double sec = Double.parseDouble(m.group(2).replace(':', '.'));
                times.add(min * 60000L + (long)(sec * 1000.0));
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = line.substring(end).replaceAll("<\\d+:\\d+(\\.\\d+)?>", "").trim();
            Iterator iterator = times.iterator();
            while (iterator.hasNext()) {
                long t = (Long)iterator.next();
                out.add(new LyricLine(t, text));
            }
        }
        out.sort(Comparator.comparingLong(LyricLine::timeMs));
        return out;
    }

    public record Result(List<LyricLine> lines, long durationMs) {
    }
}

