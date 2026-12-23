package pl.dom.amtv;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.function.Consumer;

/** Lives only between a player-initiated dream and exit from its SkyFolio gallery. */
final class SlidePlayback {
    interface Host {
        void evaluate(String script, Consumer<String> result);
        void leftGallery();
    }

    private final Host host;
    private final Activity owner;
    private final LyricOverlay overlay;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable monitor = this::check;
    private final Runnable poll = this::sample;
    private final UsageStatsManager stats;
    private final AppOpsManager ops;
    private boolean running, inGallery, enabled, music, captions, seen;
    private long since, absentSince, lastFrame;
    private long videoStart, watching;
    private boolean movieSound;
    private int generation;
    private static final String SKY = "com.snapwood.skyfolio";

    SlidePlayback(Activity owner, Host host) {
        this.host = host;
        this.owner = owner;
        stats = owner.getSystemService(UsageStatsManager.class);
        ops = owner.getSystemService(AppOpsManager.class);
        overlay = new LyricOverlay(owner);
    }

    void start(boolean showText) {
        if (running || !music) return;
        captions = showText;
        running = true;
        since = System.currentTimeMillis() - 150;
        absentSince = SystemClock.uptimeMillis();
        check();
    }

    void stop() {
        running = inGallery = seen = false;
        videoStart = 0;
        watchMovie(0, false);
        ui.removeCallbacks(monitor);
        activate(false);
    }

    void playback(boolean playing) {
        if (music == playing) return;
        music = playing;
        if (enabled) restartSampling();
    }

    private void activate(boolean on) {
        if (enabled == on) return;
        enabled = on;
        restartSampling();
        Log.i("amtv", on ? "slide presentation on" : "slide presentation off");
    }

    // Check only the foreground transition events since the start of this show.
    // Keep a boolean and a cursor, never store or log other applications' names.
    private void check() {
        if (!running) return;
        long now = System.currentTimeMillis();
        try {
            if (stats == null || ops == null || ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), owner.getPackageName()) != AppOpsManager.MODE_ALLOWED)
                throw new SecurityException();
            if (now < since || now - since > 15000) throw new IllegalStateException();
            UsageEvents events = stats.queryEvents(since, now + 1);
            if (events == null) throw new IllegalStateException();
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                boolean video = SKY.equals(e.getPackageName()) && (SKY + ".VideoActivity").equals(e.getClassName());
                boolean gallery = video || (SKY.equals(e.getPackageName()) && (SKY + ".GalleryActivity").equals(e.getClassName()));
                if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                    inGallery = gallery;
                    videoStart = video ? e.getTimeStamp() : 0;
                } else if (gallery && e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED) {
                    inGallery = false;
                    videoStart = 0;
                }
            }
            // Android can report lifecycle events just after the sampling boundary.
            since = Math.max(since, now - 900);
        } catch (RuntimeException e) {
            Log.w("amtv", "slide foreground check unavailable");
            stop();
            return;
        }
        boolean visible = inGallery && !owner.hasWindowFocus() && !owner.isFinishing();
        if (enabled && !visible) absentSince = SystemClock.uptimeMillis();
        activate(visible);
        if (visible) watchMovie(videoStart, true);
        if (visible) absentSince = 0;
        if (!visible && SystemClock.uptimeMillis() - absentSince > (seen ? 1600 : 10000)) {
            boolean left = seen;
            stop();
            if (left) host.leftGallery();
            return;
        }
        seen |= visible;
        if (overlay.visible() && SystemClock.uptimeMillis() - lastFrame > 1600) overlay.hide();
        ui.postDelayed(monitor, 350);
    }

    private void watchMovie(long start, boolean stillInShow) {
        if (watching == start) return;
        watching = start;
        if (movieSound) {
            movieSound = false;
            movie(stillInShow ? "resume" : "cancel");
        }
        Log.i("amtv", start != 0 ? "movie slide" : "movie ended");
        MovieSoundService.watch(start == 0 ? null : audible -> {
            if (!running || !enabled || start != videoStart || start != watching || audible == movieSound) return;
            movieSound = audible;
            if (audible) overlay.hide();
            movie(audible ? "pause" : "resume");
        });
    }

    private void movie(String action) {
        host.evaluate("window.__tv&&__tv.movieAudio&&__tv.movieAudio('" + action + "')", result -> {
            if ("true".equals(result)) Log.i("amtv", "movie music " + action);
        });
    }

    private void restartSampling() {
        generation++;
        ui.removeCallbacks(poll);
        overlay.hide();
        if (enabled && captions && music) ui.post(poll);
    }

    // Native polling is independent of the hidden WebView's throttled animation timers.
    private void sample() {
        if (!enabled || !captions || !music) return;
        int token = generation;
        host.evaluate("window.__tv&&__tv.captionFrame&&__tv.captionFrame()", result -> {
            if (token != generation || !enabled) return;
            boolean drawn = false;
            try {
                if (result != null && result.length() < 8192 && result.startsWith("{")) {
                    JSONObject frame = new JSONObject(result);
                    boolean was = overlay.visible();
                    drawn = overlay.show(frame.getString("line"), frame.optString("next"),
                            frame.optString("prefix"), frame.optString("current"), (float) frame.optDouble("fraction", 0));
                    if (drawn && !was) Log.i("amtv", "slide caption visible");
                    if (drawn) lastFrame = SystemClock.uptimeMillis();
                }
            } catch (JSONException ignored) {}
            if (!drawn) overlay.hide();
            ui.postDelayed(poll, drawn ? 125 : 240);
        });
    }
}
