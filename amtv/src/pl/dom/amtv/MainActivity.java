package pl.dom.amtv;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeProvider;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * music.apple.com full screen in a WebView, driven by the remote through {@link Cursor}.
 * Android TV has no Chrome, so there is no PWA to install: this is the wrapper instead.
 */
public class MainActivity extends Activity {
    static final String TAG = "amtv";
    private static final String AUTO_SLIDES = "autoSlides";
    private static final String CAPTIONS = "slideCaptions", ONLINE = "onlineLyrics";
    private SlidePlayback presentation;
    private final java.util.concurrent.ExecutorService lyricWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> lookup;
    private long lookupSeq;
    // Search, not home: the hidden site's home plays animated artwork non-stop (see page.js).
    private static final String HOME = "https://music.apple.com/pl/search";
    private static final java.util.regex.Pattern STOREFRONT = java.util.regex.Pattern.compile("[a-z]{2}");
    private static final ViewGroup.LayoutParams FILL = new ViewGroup.LayoutParams(-1, -1);

    private FrameLayout pages;                                // the main page, popups on top
    private volatile WebView web;
    private final ArrayList<WebView> popups = new ArrayList<>();
    private Cursor cursor;
    private String pageJs;
    private String signinJs;                                  // remote-friendly look for Apple's sign-in popup
    private boolean siOkDown, recentAuthorization;
    private boolean tv;                                       // our TV interface is up (else: the site + cursor)
    private boolean okDown, okHeld;
    private boolean pageReady;
    private View splash;                                      // until the TV interface says it has a screen
    private TextView splashStatus;
    private FrameLayout root;
    private final Runnable splashTimeout = this::hideSplash;
    private int splashGen;                                    // which showing of the splash a "ready" lifts
    private boolean started, resumed;
    private long okUntil;
    private volatile boolean screenReader;                    // TalkBack & co are on: they read the page itself
    private final AccessibilityManager.AccessibilityStateChangeListener a11yChanged = on -> checkScreenReader();
    private final AccessibilityManager.TouchExplorationStateChangeListener touchChanged = on -> checkScreenReader();

    // Keep the existing pause on leaving the player, except for an intentional slideshow.
    private final Slides slides = new Slides(new Slides.Host() {
        public long now() { return SystemClock.uptimeMillis(); }
        public void later(Runnable action, long delay) { pages.postDelayed(action, delay); }
        public void cancel(Runnable action) { pages.removeCallbacks(action); }
        public boolean open(boolean manual) { return openSlides(manual); }
        public void checkLeft() { schedulePause(); }
        public void session(boolean running) {
            if (running) presentation.start(preference(CAPTIONS));
            else presentation.stop();
        }
    });

    private boolean preference(String key) {
        return getSharedPreferences("amtv", MODE_PRIVATE).getBoolean(key, true);
    }

    private boolean musicPage() {
        return !isDestroyed() && !isFinishing() && pageReady && web != null && popups.isEmpty()
                && web.getUrl() != null && player(Uri.parse(web.getUrl()));
    }

    private void cancelLookup() {
        if (lookup != null) lookup.cancel(true);
        lookup = null;
        lookupSeq = 0;
    }

    // The bridge takes no URL, headers, or user-supplied arguments from child frames.
    // Read the pending recording only from the top-level Apple Music document.
    private void lookupLyrics() {
        if (!musicPage() || !preference(ONLINE)) return;
        WebView source = web;
        source.evaluateJavascript("window.__tv&&__tv.pendingLookup&&__tv.pendingLookup()", raw -> {
            if (!musicPage() || source != web || !preference(ONLINE) || raw == null || raw.length() > 4096) return;
            try {
                org.json.JSONObject request = new org.json.JSONObject(raw);
                long seq = request.getLong("seq");
                if (seq <= 0 || seq == lookupSeq) return;
                String title = request.getString("title"), artist = request.getString("artist");
                String album = request.getString("album");
                int duration = request.getInt("duration");
                cancelLookup();
                lookupSeq = seq;
                lookup = lyricWorker.submit(() -> {
                    if (!preference(ONLINE)) return;
                    String json = LyricsLookup.fetch(title, artist, album, duration);
                    if (Thread.currentThread().isInterrupted()) return;
                    runOnUiThread(() -> {
                        if (!musicPage() || web != source || !preference(ONLINE) || seq != lookupSeq) return;
                        String data = org.json.JSONObject.quote(json).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
                        source.evaluateJavascript("window.__tv&&__tv.gotLookup&&__tv.gotLookup("
                                + seq + ",JSON.parse(" + data + "))", null);
                    });
                });
            } catch (org.json.JSONException ignored) {}
        });
    }

    private boolean slideWindow() {
        return resumed && hasWindowFocus() && tv && splash == null && popups.isEmpty()
                && pageReady && !isFinishing() && !isDestroyed();
    }

    private void updateSlideWindow() { slides.foreground(slideWindow()); }

    // Both slide actions require a recent, unconsumed remote OK on our player page.
    private boolean takeSlideAction() {
        if (!slideWindow() || SystemClock.uptimeMillis() >= okUntil) return false;
        String url = web.getUrl();
        if (url == null || !player(Uri.parse(url))) return false;
        okUntil = 0;
        return true;
    }

    private boolean openSlides(boolean manual) {
        if (!slideWindow()) return false;
        try {
            String selected = Settings.Secure.getString(getContentResolver(), "screensaver_components");
            ComponentName name = selected == null ? null : ComponentName.unflattenFromString(selected);
            if (name != null && "com.snapwood.skyfolio".equals(name.getPackageName())
                    && "com.snapwood.skyfolio.DreamService".equals(name.getClassName())
                    && Settings.Secure.getInt(getContentResolver(), "screensaver_enabled", 0) == 1) {
                Intent intent = new Intent().setClassName("com.android.systemui", "com.android.systemui.Somnambulator");
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Log.i(TAG, manual ? "slides manual" : "slides idle 60s");
                return true;
            }
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(TAG, "screensaver unavailable: " + e.getClass().getSimpleName());
        }
        Log.w(TAG, "slides unavailable");
        if (manual) Toast.makeText(this, str("slides_unavailable"), Toast.LENGTH_LONG).show();
        return false;
    }

    private final BroadcastReceiver dreams = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String action = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                slides.leave();
            } else if (Intent.ACTION_CLOSE_SYSTEM_DIALOGS.equals(action)) {
                String reason = i.getStringExtra("reason");
                if ("homekey".equals(reason) || "recentapps".equals(reason)) slides.leave();
            } else {
                boolean on = Intent.ACTION_DREAMING_STARTED.equals(action);
                slides.dream(on);
                Log.i(TAG, on ? "screensaver started" : "screensaver ended");
            }
        }
    };
    private final Runnable pauseIfLeft = () -> {
        if (started || slides.keepAudio() || isDestroyed()) return;
        Log.i(TAG, "left the app: pause");
        web.evaluateJavascript("try{MusicKit.getInstance().pause()}catch(e){}", null);
    };

    private void schedulePause() {
        pages.removeCallbacks(pauseIfLeft);
        pages.postDelayed(pauseIfLeft, 1200);
    }
    private String storefrontReload;                          // the storefront the site was reopened in
    private String pendingPlay;                               // `--es play ra.…`, kept until the page takes it

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WebView.setWebContentsDebuggingEnabled(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        CookieManager.getInstance().setAcceptCookie(true);
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        am.addAccessibilityStateChangeListener(a11yChanged);
        am.addTouchExplorationStateChangeListener(touchChanged);
        checkScreenReader();

        pages = new FrameLayout(this);
        pages.setBackgroundColor(Color.BLACK);
        web = newPage();
        pages.addView(web, FILL);
        presentation = new SlidePlayback(this, new SlidePlayback.Host() {
            public void evaluate(String script, java.util.function.Consumer<String> result) {
                if (musicPage()) web.evaluateJavascript(script, result::accept);
                else result.accept(null);
            }
            public void leftGallery() { slides.leave(); }
        });
        web.addJavascriptInterface(new Bridge(), "AmtvNative");
        // Under the splash the site loads, the sign-in is restored from cookies and our interface
        // builds its first screen; it lifts when the page says ready (25 s at most, never stuck).
        root = new FrameLayout(this);
        root.addView(pages, FILL);
        setContentView(root);
        showSplash(str("status_starting"));
        cursor = new Cursor(this, this::top, () -> web.evaluateJavascript("window.__amtv&&__amtv.wake(2500)", null));
        cursor.setVisibility(View.INVISIBLE);                 // until we know it's needed (site mode)
        pages.post(this::attachCursor);
        // Once per document: the site's own router (pushState) also fires onPageFinished, and
        // re-running the scripts would tear the interface down and build it again.
        signinJs = raw("signin");
        pageJs = "window.__amtvVersion=" + js(versionName()) + ";\nif(!window.__amtvLoaded){window.__amtvLoaded=true;\n" + raw("page") + "\n" + raw("brand") + "\n" + raw("tv_i18n") + "\n" + raw("tv_core")
                + "\n" + raw("tv_screens") + "\n" + raw("tv_player") + "\nwindow.__tv&&__tv.boot();\n}";
        android.content.SharedPreferences prefs = getSharedPreferences("amtv", MODE_PRIVATE);
        slides.setAutomatic(prefs.getBoolean(AUTO_SLIDES, true));
        // Only once, to finish the interrupted attempt made in PL.4 on this TV.
        if (!prefs.getBoolean("musicSessionV5", false)) {
            prefs.edit().putBoolean("musicSessionV5", true).apply();
            if (prefs.contains("lang") && MusicSession.finishSignIn()) Log.i(TAG, "WebView session updated");
        }
        web.loadUrl(home());
        playFrom(getIntent());
        IntentFilter f = new IntentFilter(Intent.ACTION_DREAMING_STARTED);
        f.addAction(Intent.ACTION_DREAMING_STOPPED);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(dreams, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(dreams, f);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        pages.removeCallbacks(pauseIfLeft);
        checkScreenReader();                                  // turned on in Settings meanwhile
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        updateSlideWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        updateSlideWindow();
    }

    // The dream broadcast can land just after onStop: decide a moment later.
    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        schedulePause();
    }

    // Already running (singleTask): a voice command or adb asking for something to play.
    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        slides.interaction();
        setIntent(i);
        playFrom(i);
    }

    /**
     * `--es play <id>`: a station (ra.…), playlist (pl./p.…), album (numeric / l.…) or library song (i.…).
     * `--es cmd next|prev|pause|play|toggle`: the player (the voice remote's commands).
     */
    private void playFrom(Intent i) {
        String cmd = i == null ? null : i.getStringExtra("cmd");
        if (cmd != null && cmd.matches("next|prev|pause|play|toggle")) {
            Log.i(TAG, "cmd " + cmd);
            web.evaluateJavascript("window.__tv&&__tv.command('" + cmd + "')", null);
        }
        String id = i == null ? null : i.getStringExtra("play");
        if (id == null || !id.matches("[A-Za-z0-9._-]{1,100}")) return;

        showSplash(str("status_play"));
        pendingPlay = id;
        flushPlay();
    }

    // Re-sent on every load until the interface says it took it (Bridge.played): a page that
    // reloads before our interface is up must not lose the station.
    private void flushPlay() {
        if (pendingPlay == null || !pageReady) return;
        web.evaluateJavascript("window.__amtvPlay='" + pendingPlay + "';window.__tv&&__tv.flushPlay()", null);
    }

    /** A see-through panel window over the activity: redrawing it leaves the page's window alone. */
    private void attachCursor() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.token = pages.getWindowToken();
        lp.setTitle("amtv cursor");
        getWindowManager().addView(cursor, lp);
    }

    private final ArrayList<android.animation.Animator> splashAnims = new ArrayList<>();

    /** App-coloured tile with a breathing glow and three loading dots: alpha/scale animations only. */
    private View makeSplash() {
        float dp = getResources().getDisplayMetrics().density;
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(Color.BLACK);

        android.graphics.drawable.GradientDrawable glowBg = new android.graphics.drawable.GradientDrawable();
        glowBg.setGradientType(android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT);
        glowBg.setColors(new int[] { 0x66FA233B, 0x22FB5C74, 0x00000000 });
        glowBg.setGradientRadius(260 * dp);
        View glow = new View(this);
        glow.setBackground(glowBg);
        f.addView(glow, new FrameLayout.LayoutParams((int) (520 * dp), (int) (520 * dp), Gravity.CENTER));

        android.widget.LinearLayout col = new android.widget.LinearLayout(this);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        f.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        f.setClipChildren(false);                             // the breathing tile may grow past its box
        col.setClipChildren(false);
        col.setClipToPadding(false);

        ImageView tile = new ImageView(this);
        tile.setImageDrawable(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {
                getDrawable(res("ic_launcher_bg", "drawable")), getDrawable(res("ic_launcher_fg", "drawable")) }));
        tile.setScaleType(ImageView.ScaleType.FIT_XY);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 30 * dp);
            }
        });
        tile.setClipToOutline(true);
        col.addView(tile, new android.widget.LinearLayout.LayoutParams((int) (128 * dp), (int) (128 * dp)));

        // A wordmark if the build has one (res/drawable/wordmark.xml), else the app's name.
        int mark = res("wordmark", "drawable");
        android.widget.LinearLayout.LayoutParams tp;
        if (mark != 0) {
            ImageView title = new ImageView(this);
            title.setImageResource(mark);
            tp = new android.widget.LinearLayout.LayoutParams((int) (150 * dp), (int) (36 * dp));
            tp.topMargin = (int) (24 * dp);
            col.addView(title, tp);
        } else {
            TextView title = new TextView(this);
            title.setText(getApplicationInfo().loadLabel(getPackageManager()));
            title.setTextColor(Color.WHITE);
            title.setTextSize(28);
            title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            tp = new android.widget.LinearLayout.LayoutParams(-2, -2);
            tp.topMargin = (int) (20 * dp);
            col.addView(title, tp);
        }

        android.widget.LinearLayout dots = new android.widget.LinearLayout(this);
        android.widget.LinearLayout.LayoutParams dp0 = new android.widget.LinearLayout.LayoutParams(-2, -2);
        dp0.topMargin = (int) (28 * dp);
        col.addView(dots, dp0);
        for (int i = 0; i < 3; i++) {
            android.graphics.drawable.GradientDrawable c = new android.graphics.drawable.GradientDrawable();
            c.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            c.setColor(i == 1 ? 0xFFFB5C74 : 0xFFFA233B);
            View d = new View(this);
            d.setBackground(c);
            d.setAlpha(0.25f);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams((int) (9 * dp), (int) (9 * dp));
            lp.leftMargin = lp.rightMargin = (int) (6 * dp);
            dots.addView(d, lp);
            loop(android.animation.ObjectAnimator.ofFloat(d, View.ALPHA, 0.25f, 1f), 520, i * 170L);
        }
        splashStatus = new TextView(this);
        splashStatus.setTextColor(0xFF8A8A8E);
        splashStatus.setTextSize(14);
        splashStatus.setGravity(Gravity.CENTER);
        splashStatus.setAlpha(0f);
        android.widget.LinearLayout.LayoutParams sp = new android.widget.LinearLayout.LayoutParams((int) (420 * dp), -2);
        sp.topMargin = (int) (18 * dp);
        col.addView(splashStatus, sp);

        // Entrance, then a slow breath of the glow and the tile.
        col.setAlpha(0f);
        col.setScaleX(0.9f);
        col.setScaleY(0.9f);
        col.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(550)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        loop(android.animation.ObjectAnimator.ofPropertyValuesHolder(glow,
                android.animation.PropertyValuesHolder.ofFloat(View.ALPHA, 0.55f, 1f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 0.92f, 1.08f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.92f, 1.08f)), 1600, 0);
        loop(android.animation.ObjectAnimator.ofPropertyValuesHolder(tile,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f)), 1600, 0);
        return f;
    }

    private void loop(android.animation.ObjectAnimator a, long ms, long delay) {
        a.setDuration(ms);
        a.setStartDelay(delay);
        a.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        a.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        a.start();
        splashAnims.add(a);
    }

    private int R_string(String name) {
        return res(name, "string");
    }

    // The splash speaks the interface's language: the one chosen in Settings if any, else the system's.
    private String str(String name, Object... args) {
        return localized().getString(R_string(name), args);
    }

    private android.content.res.Resources localized() {
        String l = getSharedPreferences("amtv", MODE_PRIVATE).getString("lang", "");
        if (l.isEmpty()) return getResources();
        android.content.res.Configuration c = new android.content.res.Configuration(getResources().getConfiguration());
        c.setLocale(java.util.Locale.forLanguageTag("zh".equals(l) ? "zh-Hans" : l));   // values-b+zh+Hans
        return createConfigurationContext(c).getResources();
    }

    // Resources keep the source package's name even in a renamed build (make dev → ….amtv.dev).
    private int res(String name, String type) {
        int id = getResources().getIdentifier(name, type, getPackageName());
        return id != 0 ? id : getResources().getIdentifier(name, type, MainActivity.class.getPackage().getName());
    }

    /** The splash with what is going on underneath; also comes back for "play this" until it plays. */
    private void showSplash(String status) {
        splashGen++;
        pages.removeCallbacks(splashTimeout);
        pages.postDelayed(splashTimeout, 30000);              // never stuck behind it
        if (splash != null) { setStatus(status); return; }
        splash = makeSplash();
        updateSlideWindow();
        root.addView(splash, FILL);
        setStatus(status);
    }

    // Splash lines queue up: each stays at least a second and cross-fades into the next. At most
    // three wait their turn, so the text never lags far behind what is actually happening.
    private final java.util.ArrayDeque<String> statusQueue = new java.util.ArrayDeque<>();
    private long statusSince;
    private boolean statusFading;
    private final Runnable statusPump = this::pumpStatus;

    private void setStatus(String text) {
        if (splashStatus == null || text == null) return;
        String last = statusQueue.isEmpty() ? splashStatus.getText().toString() : statusQueue.peekLast();
        if (text.equals(last)) return;
        while (statusQueue.size() >= 3) statusQueue.pollFirst();   // a burst: the oldest waiting line goes
        statusQueue.add(text);
        pumpStatus();
    }

    private void pumpStatus() {
        TextView t = splashStatus;
        if (t == null || statusFading || statusQueue.isEmpty()) return;
        long wait = statusSince + 1000 - android.os.SystemClock.uptimeMillis();
        if (t.getText().length() > 0 && wait > 0) {
            pages.removeCallbacks(statusPump);
            pages.postDelayed(statusPump, wait);
            return;
        }
        String next = statusQueue.poll();
        statusFading = true;
        t.animate().cancel();
        t.animate().alpha(0f).setDuration(t.getText().length() > 0 ? 180 : 0).withEndAction(() -> {
            t.setText(next);
            statusSince = android.os.SystemClock.uptimeMillis();
            t.animate().alpha(1f).setDuration(280).withEndAction(() -> { statusFading = false; pumpStatus(); });
        });
    }

    private void hideSplash() {
        if (splash == null) return;
        // Let the line on screen finish its second (the rest of the queue is skipped), so the last
        // words don't blink away together with the splash.
        long wait = splashStatus != null && splashStatus.getText().length() > 0
                ? statusSince + 1000 - android.os.SystemClock.uptimeMillis() : 0;
        if (statusFading) wait = Math.max(wait, 300);
        if (wait > 0) {
            statusQueue.clear();
            pages.removeCallbacks(splashTimeout);
            pages.postDelayed(this::hideSplash, wait);
            return;
        }
        View v = splash;
        splash = null;
        updateSlideWindow();
        splashStatus = null;
        statusQueue.clear();
        statusFading = false;
        pages.removeCallbacks(statusPump);
        pages.removeCallbacks(splashTimeout);
        if (!tv) { cursor.setVisibility(View.VISIBLE); cursor.show(); }   // no TV interface: the site needs the pointer
        v.animate().alpha(0).setDuration(300).withEndAction(() -> {
            for (android.animation.Animator a : splashAnims) a.cancel();
            splashAnims.clear();
            ((ViewGroup) v.getParent()).removeView(v);
        });
        Log.i(TAG, "splash off");
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    /** A script from res/raw, or "" when a build leaves it out. */
    private String raw(String name) {
        int id = res(name, "raw");
        if (id == 0) return "";
        try (InputStream in = getResources().openRawResource(id)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private WebView top() {
        return popups.isEmpty() ? web : popups.get(popups.size() - 1);
    }

    // Without a storefront in the path Apple's site picks one from the browser's language (en-US here,
    // whatever the account), and MusicKit then refuses to play an account from another country
    // (CONTENT_EQUIVALENT). The page reports the account's storefront once signed in; it is kept here.
    private String home() {
        String sf = getSharedPreferences("amtv", MODE_PRIVATE).getString("storefront", "");
        return STOREFRONT.matcher(sf).matches() ? "https://music.apple.com/" + sf + "/search" : HOME;
    }

    // Any accessibility service that may read windows (a button remapper, here Button Mapper) makes
    // Chromium mirror the whole page as an accessibility tree and update it as the page changes:
    // about a tenth of the page's work while browsing. Only a screen reader uses that tree, so only
    // with one on does the page get asked for it (Chromium builds the tree on that first request).
    private void checkScreenReader() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        screenReader = am.isTouchExplorationEnabled() || !am.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_SPOKEN | AccessibilityServiceInfo.FEEDBACK_BRAILLE).isEmpty();
    }

    private WebView newPage() {
        WebView v = new WebView(this) {
            @Override
            public AccessibilityNodeProvider getAccessibilityNodeProvider() {
                return screenReader ? super.getAccessibilityNodeProvider() : null;
            }
        };
        WebSettings s = v.getSettings();
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setGeolocationEnabled(false);
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        // Apple's sign-in opens a popup and reports back to its opener
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setUserAgentString(desktop(s.getUserAgentString()));
        CookieManager.getInstance().setAcceptThirdPartyCookies(v, true);
        v.setBackgroundColor(Color.BLACK);
        v.setWebViewClient(client);
        v.setWebChromeClient(chrome);
        return v;
    }

    /** The desktop layout (and no "open in the app" detours): Chrome on Linux, same engine version. */
    private static String desktop(String ua) {
        Matcher m = Pattern.compile("Chrome/(\\d+)").matcher(ua);
        String major = m.find() ? m.group(1) : "140";
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                + major + ".0.0.0 Safari/537.36";
    }

    private static boolean https(Uri uri) {
        return uri != null && "https".equals(uri.getScheme()) && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    private static boolean player(Uri uri) {
        return https(uri) && "music.apple.com".equals(uri.getHost());
    }

    private static boolean login(Uri uri) {
        if (!https(uri)) return false;
        String host = uri.getHost();
        return "idmsa.apple.com".equals(host) || "authorize.music.apple.com".equals(host)
                || "activate.apple.com".equals(host) || "account.apple.com".equals(host) || "appleid.apple.com".equals(host);
    }

    // Apple redirects the sign-in popup between its account, activation and regional
    // media services. Only the player gets the native bridge. Callback hosts get no scripts.
    private boolean allowPage(WebView view, Uri uri) {
        if (player(uri)) return true;
        if (view == web) return false;
        if ("about:blank".equals(uri.toString()) || login(uri)) return true;
        if (!https(uri) || uri.getHost() == null) return false;
        String host = uri.getHost();
        return host.equals("itunes.apple.com") || host.endsWith(".itunes.apple.com")
                || host.endsWith(".music.apple.com") || host.equals("auth.apple.com");
    }

    // What the hidden site would fetch for itself and we never show: its animated artwork (video),
    // its own artwork (webp; ours is always jpg) and Apple's analytics. Answered empty, never sent.
    private static boolean useless(Uri u) {
        String host = u.getHost(), path = u.getPath();
        if (host == null || path == null) return false;
        if (host.equals("mvod.itunes.apple.com") && path.startsWith("/itunes-assets/")) return true;
        if (host.endsWith("mzstatic.com") && path.endsWith(".webp")) return true;
        return host.equals("xp.apple.com");
    }

    private WebResourceResponse empty() {
        WebResourceResponse r = new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0]));
        r.setStatusCodeAndReasonPhrase(204, "No Content");
        return r;
    }

    /** Our own files at https://music.apple.com/amtv/… (the SF Pro font), straight from the APK. */
    private WebResourceResponse asset(String path) {
        try {
            String name = path.substring("/amtv/".length());
            if (!name.matches("[A-Za-z0-9._-]+")) return null;
            String type = name.endsWith(".woff2") ? "font/woff2" : "application/octet-stream";
            WebResourceResponse r = new WebResourceResponse(type, null, getAssets().open("fonts/" + name));
            java.util.Map<String, String> h = new java.util.HashMap<>();
            h.put("Cache-Control", "max-age=31536000");
            h.put("Access-Control-Allow-Origin", "*");
            r.setResponseHeaders(h);
            return r;
        } catch (IOException e) {
            return null;
        }
    }

    private static String hostType(Uri u) {
        String h = u.getHost();
        if (h == null) return "other";
        if (h.endsWith(".apple.com") || h.endsWith(".cdn-apple.com") || h.endsWith(".mzstatic.com"))
            return h;
        return "external";
    }

    private final WebViewClient client = new WebViewClient() {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (r.isForMainFrame() && !allowPage(v, u)) return empty();
            if (player(u) && u.getPath() != null && u.getPath().startsWith("/amtv/")) return asset(u.getPath());
            if (useless(u)) return empty();
            return null;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            if (r.isForMainFrame()) {
                if (!allowPage(v, r.getUrl())) {
                    Log.i(TAG, "blocked navigation " + hostType(r.getUrl()));
                    return true;
                }
                if (!pageReady) setStatus(str("status_opening"));
                return false;
            }
            return !https(r.getUrl()) && !"about:blank".equals(r.getUrl().toString());
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            if (v != web) {
                if (url != null && https(Uri.parse(url)) && !signinPage(url)) {
                    Log.i(TAG, "Apple callback " + hostType(Uri.parse(url)));
                }
                // Apple's sign-in popup: arrows and OK instead of the pointer.
                if (signinPage(url) && signinPage(v.getUrl()) && !signinJs.isEmpty()) {
                    // The hint speaks the language picked in Settings ("" = the system's).
                    String lang = getSharedPreferences("amtv", MODE_PRIVATE).getString("lang", "");
                    v.evaluateJavascript("window.__amtvLang=" + js(lang) + ";\n" + signinJs, null);
                    cursor.setVisibility(View.INVISIBLE);
                    Log.i(TAG, "Apple sign-in " + Uri.parse(url).getHost());
                }
                return;
            }
            if (url == null || !player(Uri.parse(url)) || v.getUrl() == null || !player(Uri.parse(v.getUrl()))) return;
            Log.i(TAG, "Apple Music page loaded");
            if (!pageReady) setStatus(str("status_interface"));
            v.evaluateJavascript(pageJs, null);
            pageReady = true;
            flushPlay();
        }

        @Override
        public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse error) {
            if (v != web) Log.w(TAG, "popup HTTP " + error.getStatusCode() + " " + hostType(r.getUrl()));
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
            if (v != web) Log.w(TAG, "popup load " + e.getErrorCode() + " " + hostType(r.getUrl()));
            if (!r.isForMainFrame()) return;
            Log.w(TAG, "load failed, code " + e.getErrorCode());
            if (!allowPage(v, r.getUrl())) return;
            String url = r.getUrl().toString();
            String html = "<html><body style='background:#000;color:#ddd;font:22px sans-serif;"
                    + "display:flex;flex-direction:column;align-items:center;justify-content:center;height:100vh;margin:0'"
                    + " onclick=\"location.replace(" + TextUtils.htmlEncode(js(url)) + ")\">"
                    + "<p>" + TextUtils.htmlEncode(str("error_open", r.getUrl().getHost())) + "</p>"
                    + "<p style='color:#888;font-size:16px'>" + TextUtils.htmlEncode(String.valueOf(e.getDescription())) + "</p>"
                    + "<p>" + TextUtils.htmlEncode(str("error_retry")) + "</p></body></html>";
            v.loadDataWithBaseURL(null, html, "text/html", "utf-8", url);
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            // The 2 GB box may kill the renderer under memory pressure: start over instead of crashing.
            Log.w(TAG, "renderer gone, crashed=" + d.didCrash());
            if (v == web) {
                pageReady = false;
                slides.playback(false, false);
                presentation.stop();
                presentation.playback(false);
                cancelLookup();
                updateSlideWindow();
                for (WebView p : popups) { pages.removeView(p); p.destroy(); }
                popups.clear();
                pages.removeView(web);
                web.destroy();
                web = newPage();
                web.addJavascriptInterface(new Bridge(), "AmtvNative");
                pages.addView(web, 0, FILL);
                web.loadUrl(home());
            } else {
                close(v);
            }
            return true;
        }
    };

    private final WebChromeClient chrome = new WebChromeClient() {
        @Override
        public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
            // Web console messages may contain session data.
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest r) {
            // Widevine for the music itself; nothing else, and only for Apple.
            for (String res : r.getResources()) {
                if (PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(res) && player(r.getOrigin())) {
                    r.grant(new String[] { res });
                    return;
                }
            }

            r.deny();
        }

        @Override
        public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message result) {
            if (v != web || v.getUrl() == null || !player(Uri.parse(v.getUrl())) || !popups.isEmpty()) return false;
            recentAuthorization = false;
            WebView p = newPage();
            p.setBackgroundColor(Color.WHITE);
            p.getSettings().setUseWideViewPort(true);
            p.getSettings().setLoadWithOverviewMode(true);
            popups.add(p);
            updateSlideWindow();
            pages.addView(p, FILL);
            p.requestFocus();
            ((WebView.WebViewTransport) result.obj).setWebView(p);
            result.sendToTarget();
            Log.i(TAG, "popup opened");
            return true;
        }

        @Override
        public void onCloseWindow(WebView w) {
            close(w);
        }
    };

    /** What the injected TV interface may ask of the app. Nothing here touches data or the network. */
    private final class Bridge {
        @JavascriptInterface
        public void mode(String m) {
            runOnUiThread(() -> setTv("tv".equals(m)));
        }

        /** The page focused a text field from a remote key (not a user gesture), so Chromium won't. */
        @JavascriptInterface
        public void keyboard() {
            runOnUiThread(() -> {
                web.requestFocus();
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(web, 0);
            });
        }

        /**
         * Lift the splash once the WebView will draw the page as it is now (our interface, not the site).
         * A page being replaced (a reopen in another storefront, a reload) can still say ready on its
         * way out: that must not lift the splash put up for its successor.
         */
        @JavascriptInterface
        public void ready() {
            runOnUiThread(() -> {
                if (!pageReady) return;
                int gen = splashGen;
                web.postVisualStateCallback(0, new WebView.VisualStateCallback() {
                    @Override
                    public void onComplete(long id) {
                        if (gen == splashGen) hideSplash();
                    }
                });
            });
        }

        /** A line under the splash dots: what the interface is doing right now. */
        @JavascriptInterface
        public void status(String text) {
            if (text == null) return;
            String t = text.length() > 80 ? text.substring(0, 80) + "…" : text;
            runOnUiThread(() -> setStatus(t));
        }

        @JavascriptInterface
        public void capability(String status) {
            if ("player authorized".equals(status)) runOnUiThread(() -> {
                if (!popups.isEmpty()) recentAuthorization = true;
            });
            if ("EME ready".equals(status) || "EME unavailable".equals(status)
                    || "player authorized".equals(status) || "player signed out".equals(status)
                    || "full playback past 90s".equals(status) || "playback started".equals(status)
                    || "lyrics words".equals(status) || "lyrics lines".equals(status) || "lyrics unavailable".equals(status)
                    || "track changed".equals(status) || "LRCLIB synced".equals(status)
                    || "LRCLIB plain".equals(status) || "LRCLIB unavailable".equals(status)
                    || "playback error".equals(status) || "login screen".equals(status)
                    || "PL interface ready".equals(status) || "interface ready".equals(status))
                Log.i(TAG, status);
        }

        @JavascriptInterface
        public void endSession() {
            runOnUiThread(() -> {
                recentAuthorization = false;
                cancelLookup();
                presentation.stop();
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(removed -> {
                    cm.flush();
                    getSharedPreferences("amtv", MODE_PRIVATE).edit().remove("storefront").apply();
                    android.webkit.WebStorage.getInstance().deleteAllData();
                    web.clearCache(true);
                    web.clearHistory();
                    showSplash(str("status_interface"));
                    pageReady = false;
                    web.loadUrl(home());
                });
            });
        }

        @JavascriptInterface
        public void played() {
            runOnUiThread(() -> pendingPlay = null);
        }

        /** The TV's normal idle timeout must not interrupt the shorter, music-only timer. */
        @JavascriptInterface
        public void playing(boolean on, boolean music) {
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                slides.playback(on, on && music);
                presentation.playback(on && music);
                Log.i(TAG, on ? "keep screen on" : "screen may sleep");
            });
        }

        @JavascriptInterface
        public boolean slideCaptions() { return preference(CAPTIONS); }

        @JavascriptInterface
        public boolean onlineLyrics() { return preference(ONLINE); }

        @JavascriptInterface
        public void requestLyrics() { runOnUiThread(MainActivity.this::lookupLyrics); }

        @JavascriptInterface
        public void setSlideCaptions(boolean enabled) { changeLyrics(CAPTIONS, enabled); }

        @JavascriptInterface
        public void setOnlineLyrics(boolean enabled) { changeLyrics(ONLINE, enabled); }

        private void changeLyrics(String key, boolean enabled) {
            runOnUiThread(() -> {
                if (!takeSlideAction()) return;
                getSharedPreferences("amtv", MODE_PRIVATE).edit().putBoolean(key, enabled).apply();
                cancelLookup();
                web.evaluateJavascript("window.__tv&&__tv.refreshLyrics&&__tv.refreshLyrics()", null);
            });
        }

        @JavascriptInterface
        public boolean autoSlides() {
            return getSharedPreferences("amtv", MODE_PRIVATE).getBoolean(AUTO_SLIDES, true);
        }

        @JavascriptInterface
        public void setAutoSlides(boolean enabled) {
            runOnUiThread(() -> {
                if (!takeSlideAction()) return;
                slides.setAutomatic(enabled);
                getSharedPreferences("amtv", MODE_PRIVATE).edit().putBoolean(AUTO_SLIDES, enabled).apply();
            });
        }

        @JavascriptInterface
        public void startSlideshow() {
            runOnUiThread(() -> {
                if (takeSlideAction()) slides.start(true);
            });
        }

        /** The interface language picked in Settings ("" = follow the system), for the splash lines. */
        @JavascriptInterface
        public void lang(String l) {
            if (l != null && l.matches("|[a-z]{2}")) getSharedPreferences("amtv", MODE_PRIVATE).edit().putString("lang", l).apply();
        }

        /**
         * The signed-in account's storefront and the one the site opened with. Remembered for the next
         * start; when they differ, the site reopens in the account's storefront (once per storefront).
         */
        @JavascriptInterface
        public void storefront(String account, String page) {
            if (account == null || !STOREFRONT.matcher(account).matches()) return;
            getSharedPreferences("amtv", MODE_PRIVATE).edit().putString("storefront", account).apply();
            if (account.equals(page)) return;
            runOnUiThread(() -> {
                if (account.equals(storefrontReload)) return;     // reopened there already: don't loop
                storefrontReload = account;

                showSplash(str("status_region"));
                pageReady = false;
                web.loadUrl(home());
            });
        }

        /** Start the page over behind the splash (e.g. after switching the interface language). */
        @JavascriptInterface
        public void reload() {
            runOnUiThread(() -> {
                showSplash(str("status_interface"));
                pageReady = false;
                web.reload();
            });
        }

        @JavascriptInterface
        public void exit() {
            runOnUiThread(() -> moveTaskToBack(true));
        }
    }

    private void setTv(boolean on) {
        tv = on;
        updateSlideWindow();
        cursor.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        if (!on) cursor.show();
        Log.i(TAG, on ? "tv mode" : "site mode");
    }

    private void tvKey(String name) {
        web.evaluateJavascript("window.__tv&&__tv.key('" + name + "')", null);
    }

    /** Remote → the TV interface: arrows on press (and auto-repeat), OK on release, a held OK is "hold". */
    private boolean tvDispatch(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        String dir = k == KeyEvent.KEYCODE_DPAD_UP ? "up" : k == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
                : k == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : k == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : null;
        if (dir != null) {
            if (down) tvKey(dir);
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A) {
            if (down && e.getRepeatCount() == 0) { okDown = true; okHeld = false; }
            else if (down && e.getRepeatCount() == 1 && okDown) { okHeld = true; tvKey("hold"); }
            else if (!down && okDown) {
                okDown = false;
                if (!okHeld && !e.isCanceled()) {
                    okUntil = SystemClock.uptimeMillis() + 2000;
                    tvKey("ok");
                }
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_MENU) {
            if (down && e.getRepeatCount() == 0) tvKey("hold");
            return true;
        }
        return false;
    }

    private boolean signinOnTop() {
        if (popups.isEmpty() || signinJs.isEmpty()) return false;
        return signinPage(top().getUrl());
    }

    // The Apple ID pages (address, password, codes), then "You are signed in. Continue" for Apple Music.
    private static boolean signinPage(String url) {
        return url != null && login(Uri.parse(url));
    }

    /** Arrows move the sign-in page's own focus ring; OK types into a field (keyboard) or presses. */
    private boolean signinDispatch(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        WebView p = top();
        String dir = k == KeyEvent.KEYCODE_DPAD_UP ? "up" : k == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
                : k == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : k == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : null;
        if (dir != null) {
            if (down) p.evaluateJavascript("window.__amtvSignin&&__amtvSignin.key('" + dir + "')", null);
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if (down && e.getRepeatCount() == 0) siOkDown = true;
            else if (!down && siOkDown) {
                siOkDown = false;
                p.evaluateJavascript("window.__amtvSignin?__amtvSignin.key('ok'):''", r -> {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("tap:(\\d+),(\\d+)").matcher(r == null ? "" : r);
                    if (m.find()) tapAt(p, Float.parseFloat(m.group(1)), Float.parseFloat(m.group(2)));
                });
            }
            return true;
        }
        return false;
    }

    /** A finger tap at CSS-pixel coordinates of a page: to the browser, the person's own tap. */
    private void tapAt(WebView v, float cssX, float cssY) {
        float d = getResources().getDisplayMetrics().density;
        float x = cssX * d, y = cssY * d;
        long t = android.os.SystemClock.uptimeMillis();
        v.requestFocus();
        android.view.MotionEvent down = android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0);
        down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        v.dispatchTouchEvent(down);
        down.recycle();
        v.postDelayed(() -> {
            android.view.MotionEvent up = android.view.MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(),
                    android.view.MotionEvent.ACTION_UP, x, y, 0);
            up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
            v.dispatchTouchEvent(up);
            up.recycle();
        }, 40);
    }

    private void close(WebView p) {
        if (!popups.remove(p)) return;
        updateSlideWindow();
        pages.removeView(p);
        p.destroy();
        if (!tv && popups.isEmpty()) cursor.setVisibility(View.VISIBLE);
        Log.i(TAG, "popup closed");
        if (popups.isEmpty()) {
            CookieManager.getInstance().flush();
            if (recentAuthorization && MusicSession.finishSignIn()) {
                Log.i(TAG, "WebView session updated");
                recentAuthorization = false;
                showSplash(str("status_interface"));
                pageReady = false;
                web.loadUrl(home());
            } else {
                web.evaluateJavascript("window.__tv && __tv.returnFromLogin()", null);
            }
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        slides.interaction();
        int k = e.getKeyCode();
        if (splash != null && k != KeyEvent.KEYCODE_BACK) return true;   // nothing to press yet
        if (signinOnTop() && signinDispatch(e)) return true;
        if (popups.isEmpty() && tv && tvDispatch(e)) return true;
        if (!tv && Cursor.handles(k)) return cursor.onKey(e);
        if (k == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) back();
            return true;
        }
        String js = media(k);
        if (js != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                web.evaluateJavascript("(function(){try{var m=MusicKit.getInstance();" + js
                        + "}catch(e){console.log('amtv media: '+e)}})()", null);
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private static String media(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_HEADSETHOOK:
                return "m.isPlaying?m.pause():m.play()";
            case KeyEvent.KEYCODE_MEDIA_PLAY: return "m.play()";
            case KeyEvent.KEYCODE_MEDIA_PAUSE: case KeyEvent.KEYCODE_MEDIA_STOP: return "m.pause()";
            case KeyEvent.KEYCODE_MEDIA_NEXT: return "m.skipToNextItem()";
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: return "m.skipToPreviousItem()";
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: return "m.seekToTime(m.currentPlaybackTime+15)";
            case KeyEvent.KEYCODE_MEDIA_REWIND: return "m.seekToTime(Math.max(0,m.currentPlaybackTime-15))";
        }
        return null;
    }

    private void back() {
        if (!popups.isEmpty()) { close(top()); return; }
        if (tv) {
            // The interface walks its own screens back; at its root it says false and we go home.
            web.evaluateJavascript("window.__tv?__tv.key('back'):false", r -> {
                if (!"true".equals(r)) moveTaskToBack(true);
            });
            return;
        }
        cursor.show();
        web.evaluateJavascript("window.__tv?(__tv.show(),true):false", r -> {
            if ("true".equals(r)) return;
            if (web.canGoBack()) web.goBack();
            else moveTaskToBack(true);
        });
    }

    // No web.onPause()/pauseTimers(): the music has to keep going behind the launcher or screensaver.
    @Override
    protected void onPause() {
        resumed = false;
        okUntil = 0;
        slides.foreground(false);
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        slides.destroy();
        presentation.stop();
        cancelLookup();
        lyricWorker.shutdownNow();
        pages.removeCallbacks(pauseIfLeft);
        unregisterReceiver(dreams);
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        am.removeAccessibilityStateChangeListener(a11yChanged);
        am.removeTouchExplorationStateChangeListener(touchChanged);
        if (cursor.isAttachedToWindow()) getWindowManager().removeViewImmediate(cursor);
        for (WebView p : popups) p.destroy();
        web.destroy();
        super.onDestroy();
    }

    private static String js(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\x3c") + "'";
    }
}
