package pl.dom.amtv;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import java.util.Locale;
import java.util.function.Consumer;

/** Only control labels sent by SkyFolio during the player's own video slides.
 * No window content, gestures, keys, or network access from this service. */
public final class MovieSoundService extends AccessibilityService {
    private static MovieSoundService service;
    private static Consumer<Boolean> listener;
    private static boolean sound;
    private static int focus;
    private static long last;
    private static final String SKY = "com.snapwood.skyfolio";

    static void watch(Consumer<Boolean> callback) {
        listener = callback;
        focus = 0;
        last = 0;
        sound = false;
        if (service != null) service.configure();
    }

    private void configure() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        info.packageNames = new String[]{ SKY };
        info.eventTypes = listener == null ? 0 :
                AccessibilityEvent.TYPE_VIEW_CLICKED | AccessibilityEvent.TYPE_VIEW_FOCUSED;
        setServiceInfo(info);
    }

    @Override protected void onServiceConnected() {
        service = this;
        configure();
        Log.i("amtv", "movie listener ready");
    }

    @Override public void onDestroy() {
        if (service == this) service = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() { focus = 0; }

    // Distinguish an action label before the click from the new action after a click.
    // A generic speaker label toggles the initial muted state.
    static int action(CharSequence label) {
        if (label == null || label.length() > 70) return 0;
        String s = label.toString().trim().toLowerCase(Locale.ROOT);
        if (s.matches("(unmute|włącz dźwięk|wyłącz wyciszenie|cofnij wyciszenie|przywróć dźwięk|turn (on sound|sound on)|enable sound)( .*)?")) return 1;
        if (s.matches("(mute|wycisz|wyłącz dźwięk|włącz wyciszenie|turn (off sound|sound off)|disable sound)( .*)?")) return -1;
        if (s.matches("(sound|audio|volume|speaker|głośnik|głośność|dźwięk|wyciszenie|wyciszanie|wycisz/.*|mute/.*)( .*)?")) return 2;
        return 0;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (listener == null || event == null || !SKY.contentEquals(event.getPackageName() == null ? "" : event.getPackageName())) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_VIEW_CLICKED && type != AccessibilityEvent.TYPE_VIEW_FOCUSED) return;
        int label = action(event.getContentDescription());
        if (label == 0 && event.getText().size() == 1) label = action(event.getText().get(0));
        if (type == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            focus = label;
            if (label != 0) Log.i("amtv", "movie speaker focus " + label);
            return;
        }
        if (label == 0 && focus == 0) {
            Log.i("amtv", "movie control unmatched");
            return;
        }
        long at = event.getEventTime();
        if (last > 0 && at - last < 180) return;
        last = at;
        Log.i("amtv", "movie speaker click " + label + " focus " + focus);
        if (focus == 1 || focus == -1) sound = focus == 1;
        else sound = !sound;
        focus = 0;
        listener.accept(sound);
    }
}
