package pl.spotifylyrics;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class Http {
    private Http() {
    }

    public static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static Response get(String url, Map<String, String> headers) throws IOException {
        return Http.request("GET", url, headers, null);
    }

    public static Response postForm(String url, Map<String, String> form) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : form.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(Http.enc(e.getKey())).append('=').append(Http.enc(e.getValue()));
        }
        return Http.request("POST", url, Map.of("Content-Type", "application/x-www-form-urlencoded"), sb.toString());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Response request(String method, String url, Map<String, String> headers, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection)URI.create(url).toURL().openConnection();
        try {
            int code;
            c.setRequestMethod(method);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "SpotifyLyricsHUD/1.0 (Minecraft Fabric mod)");
            if (headers != null) {
                headers.forEach(c::setRequestProperty);
            }
            if (body != null) {
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream();){
                    o.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            InputStream in = (code = c.getResponseCode()) >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Response response = new Response(code, text, c.getHeaderFieldInt("Retry-After", 0));
            return response;
        }
        finally {
            c.disconnect();
        }
    }

    public record Response(int code, String body, int retryAfter) {
    }
}

