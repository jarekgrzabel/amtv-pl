package pl.dom.amtv;

/** Runs only on the activity's main thread. All times are monotonic milliseconds. */
final class Slides {
    interface Host {
        long now();
        void later(Runnable action, long delay);
        void cancel(Runnable action);
        boolean open(boolean manual);
        void checkLeft();
        default void session(boolean running) {}
    }

    private static final long IDLE = 60_000;
    private final Host host;
    private boolean automatic = true;
    private boolean foreground, music, dreaming, requested, confirmed;
    private long idleSince = -1;
    private final Runnable timeout = () -> start(false);
    private final Runnable failed = () -> {
        if (requested && !confirmed) leave();
    };
    private final Runnable returned = () -> {
        if (foreground && !dreaming && confirmed) resetSession();
    };

    Slides(Host host) { this.host = host; }

    void setAutomatic(boolean enabled) {
        if (automatic == enabled) return;
        automatic = enabled;
        // Disabled time is never counted towards a new interval. Manual shows stay available.
        idleSince = -1;
        update();
    }

    void foreground(boolean visible) {
        if (foreground == visible) return;
        foreground = visible;
        idleSince = visible && music ? host.now() : -1;
        update();
    }

    void playback(boolean active, boolean playing) {
        music = playing;
        // Loading or seeking can span the deadline. Defer until audio resumes.
        if (!active) idleSince = -1;
        update();
    }

    void interaction() {
        if (!foreground) return;
        idleSince = -1;
        if (requested && !dreaming) resetSession();
        else update();
    }

    void dream(boolean on) {
        dreaming = on;
        if (on && requested && !confirmed) {
            host.cancel(failed);
            confirmed = true;
            host.session(true);
        }
        // SkyFolio ends its DreamService and continues in GalleryActivity.
        // DREAMING_STOPPED alone does not mean the user returned to the player.
        update();
    }

    boolean keepAudio() { return requested || dreaming; }

    private void update() {
        host.cancel(timeout);
        host.cancel(returned);
        if (!foreground || dreaming) return;
        if (requested && confirmed) {
            // Ignore momentary focus during the DreamService -> GalleryActivity handoff.
            host.later(returned, 1200);
        } else if (!requested && automatic && music) {
            long now = host.now();
            if (idleSince < 0) idleSince = now;
            host.later(timeout, Math.max(0, idleSince + IDLE - now));
        }
    }

    void start(boolean manual) {
        if (!foreground || keepAudio() || (!manual && (!automatic || !music))) return;
        host.cancel(timeout);
        idleSince = -1;
        requested = true;
        if (host.open(manual)) host.later(failed, 8000);
        else requested = false;  // no repeated launch attempts until the next interaction or state change
    }

    private void resetSession() {
        host.cancel(failed);
        if (confirmed) host.session(false);
        requested = confirmed = false;
        update();
    }

    void leave() {
        if (!requested) return;
        resetSession();
        host.checkLeft();
    }

    void destroy() {
        if (confirmed) host.session(false);
        host.cancel(timeout);
        host.cancel(failed);
        host.cancel(returned);
        foreground = requested = confirmed = dreaming = false;
    }
}
