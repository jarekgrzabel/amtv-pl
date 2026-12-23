package pl.dom.amtv;

import android.util.Log;
import android.webkit.CookieManager;
import androidx.webkit.CookieManagerCompat;
import androidx.webkit.WebViewFeature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** First-party WebView state for one Apple Music authorization on this TV.
 * No disk copies, network client, JS interface, or access to other apps' data.
 */
final class MusicSession {
    private static final String SIGNIN = "https://authorize.music.apple.com/";
    private static final String PLAYER = "https://music.apple.com/";
    private MusicSession() {}

    // Keep WebView's original cookie attributes, including Secure, HttpOnly,
    // SameSite and absolute expiry. Only the Music site and its subdomains.
    static String forPlayer(String header) {
        String[] parts = header.split(";");
        int sep = parts[0].indexOf('=');
        if (sep <= 0 || sep == parts[0].length() - 1 || header.indexOf('\r') >= 0 || header.indexOf('\n') >= 0) return null;
        switch (parts[0].substring(0, sep)) {
            case "media-user-token": case "itre": case "itspod": case "itua": case "pldfltcid": case "pltvcid": break;
            default: return null;
        }
        StringBuilder out = new StringBuilder(parts[0]);
        boolean secure = false, domain = false, root = false;
        for (int i=1; i<parts.length; i++) {
            String opt = parts[i].trim();
            if (opt.isEmpty()) continue;
            if (opt.regionMatches(true, 0, "domain=", 0, 7)) {
                if (domain || !opt.matches("(?i)domain=[.]?authorize[.]music[.]apple[.]com")) return null;
                domain = true;
                out.append("; Domain=music.apple.com");
                continue;
            }
            if (opt.equalsIgnoreCase("Secure")) secure = true;
            if (opt.equalsIgnoreCase("Path=/")) root = true;
            if (opt.regionMatches(true,0,"Max-Age=",0,8) || opt.equalsIgnoreCase("Partitioned")) return null;
            out.append("; ").append(opt);
        }
        return secure && domain && root ? out.toString() : null;
    }

    private static String name(String h) {
        int p = h.indexOf('=');
        return p > 0 ? h.substring(0,p) : "";
    }

    // Only during an app update from the affected build or after Apple has accepted
    // this login. The player independently verifies the session with Apple.
    static boolean finishSignIn() {
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)) return false;
            CookieManager cm = CookieManager.getInstance();
            Set<String> existing = new HashSet<>();
            for (String cookie : CookieManagerCompat.getCookieInfo(cm, PLAYER)) existing.add(name(cookie));
            if (existing.contains("media-user-token")) return false;
            List<String> pending = new ArrayList<>();
            boolean complete = false;
            for (String h : CookieManagerCompat.getCookieInfo(cm, SIGNIN)) {
                String candidate = forPlayer(h);
                if (candidate == null || !existing.add(name(candidate))) continue;
                if ("media-user-token".equals(name(candidate))) complete = true;
                pending.add(candidate);
            }
            if (!complete) return false;
            for (String h : pending) cm.setCookie(SIGNIN, h);
            cm.flush();
            return true;
        } catch (RuntimeException | LinkageError unavailable) {
            Log.w(MainActivity.TAG, "WebView session service unavailable");
            return false;
        }
    }
}
