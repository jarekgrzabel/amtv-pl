package pl.dom.amtv;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieHandler;
import java.net.URL;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/** Anonymous, read-only fallback. Call on the lyrics worker, never on the UI thread. */
final class LyricsLookup {
    private LyricsLookup() {}
    private static final String AGENT = "AMTV PL/1.0.9-pl.9 (local adaptation of https://github.com/megarohas/apple-music-android-tv)";
    private static final int MAX_BYTES = 192 * 1024;
    private static final Pattern EDITION = Pattern.compile(
            "\\b(live|concert|acoustic|remix|unplugged|karaoke|instrumental|demo|remaster(?:ed)?|sped up|slowed)\\b");
    private static final Pattern TIMED = Pattern.compile("\\[\\d{1,3}:[0-5]\\d(?:[.:]\\d{1,3})?\\]");
    private static long nextRequest;

    private static boolean valid(String value) {
        if (value == null || value.length() > 256 || value.trim().isEmpty() || value.contains("://")) return false;
        for (int i = 0; i < value.length(); i++) if (Character.isISOControl(value.charAt(i))) return false;
        return true;
    }

    static String request(String title, String artist, String album, int duration) throws IOException {
        if (!valid(title) || !valid(artist) || duration < 1 || duration > 3600) return null;
        boolean hasAlbum = album != null && !album.trim().isEmpty();
        if (hasAlbum && !valid(album)) return null;
        return "https://lrclib.net/api/get?track_name=" + URLEncoder.encode(title.trim(), "UTF-8")
                + "&artist_name=" + URLEncoder.encode(artist.trim(), "UTF-8")
                + (hasAlbum ? "&album_name=" + URLEncoder.encode(album.trim(), "UTF-8") : "")
                + "&duration=" + duration;
    }

    private static String key(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('’', '\'').replace('–', '-').replace('—', '-').replaceAll("[\\s\\p{Z}]+", " ").trim();
    }

    // Keep qualifiers such as Live, Remix, Deluxe and remaster year. Never match just by title.
    static boolean matches(String title, String artist, String album, int duration,
                           String track, String performer, String release, double length) {
        if (!valid(track) || !valid(performer) || !key(title).equals(key(track))
                || !key(artist).equals(key(performer)) || !(length > 0) || release.length() > 256) return false;
        String from = key(album == null ? "" : album), to = key(release);
        if (from.isEmpty()) {
            return Math.abs(length - duration) <= 1 && !EDITION.matcher(to).find();
        }
        return Math.abs(length - duration) <= 2
                && from.replaceFirst(" - (single|ep)$", "").equals(to.replaceFirst(" - (single|ep)$", ""));
    }

    private static String field(JSONObject obj, String name) {
        Object value = obj.opt(name);
        return value instanceof String ? (String) value : "";
    }

    static String select(String body, String title, String artist, String album, int duration) throws JSONException {
        JSONObject obj = new JSONObject(body);
        if (!Boolean.FALSE.equals(obj.opt("instrumental")) || !matches(title, artist, album, duration,
                field(obj, "trackName"), field(obj, "artistName"), field(obj, "albumName"),
                obj.optDouble("duration", -1))) return "{}";
        String timed = field(obj, "syncedLyrics").trim();
        String plain = "";
        if (!TIMED.matcher(timed).find()) {
            timed = "";
            plain = field(obj, "plainLyrics").trim();
        }
        if (timed.isEmpty() && plain.isEmpty()) return "{}";
        return new JSONObject().put("synced", timed).put("plain", plain).toString();
    }

    static synchronized String fetch(String title, String artist, String album, int duration) {
        HttpsURLConnection http = null;
        try {
            long start = System.nanoTime();
            if (start - nextRequest < 0 || Thread.currentThread().isInterrupted()) return "{}";
            String url = request(title, artist, album, duration);
            // WebView owns Apple's cookie jar. Never involve a process-wide Java cookie handler.
            if (url == null || CookieHandler.getDefault() != null) return "{}";
            http = (HttpsURLConnection) new URL(url).openConnection();
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(2500);
            http.setReadTimeout(4000);
            http.setRequestProperty("User-Agent", AGENT);
            http.setRequestProperty("Accept", "application/json");
            http.setRequestProperty("Accept-Encoding", "identity");
            int status = http.getResponseCode();
            if (status == 429 || status == 503) {
                int seconds = Math.max(1, http.getHeaderFieldInt("Retry-After", status == 429 ? 60 : 5));
                nextRequest = System.nanoTime() + seconds * 1_000_000_000L + (long) (Math.random() * 500_000_000L);
            }
            String type = http.getContentType();
            if (status != 200 || type == null || !"application/json".equalsIgnoreCase(type.split(";", 2)[0].trim())
                    || http.getContentLengthLong() > MAX_BYTES) return "{}";
            try (InputStream in = http.getInputStream()) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) != -1;) {
                    if (Thread.currentThread().isInterrupted() || System.nanoTime() - start > 7_000_000_000L
                            || data.size() + n > MAX_BYTES) return "{}";
                    data.write(buffer, 0, n);
                }
                return select(data.toString("UTF-8"), title, artist, album, duration);
            }
        } catch (IOException | JSONException | RuntimeException ignored) {
            return "{}";
        } finally {
            if (http != null) {
                http.disconnect();
                long now = System.nanoTime();
                if (nextRequest - now < 300_000_000L) nextRequest = now + 300_000_000L;
            }
        }
    }
}
