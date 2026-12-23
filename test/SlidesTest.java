package pl.dom.amtv;

import java.util.LinkedHashMap;
import java.util.Map;

public class SlidesTest implements Slides.Host {
    final Map<Runnable,Long> pending = new LinkedHashMap<>();
    long time;
    int manual, automatic, checks;
    boolean available = true;
    public long now() { return time; }
    public void later(Runnable action,long delay) { pending.put(action,time + delay); }
    public void cancel(Runnable action) { pending.remove(action); }
    public boolean open(boolean click) {
        if (click) manual++; else automatic++;
        return available;
    }
    public void checkLeft() { checks++; }
    void advance(long ms) {
        long end = time + ms;
        while (true) {
            long first = end + 1;
            Runnable job = null;
            for (Map.Entry<Runnable,Long> e : pending.entrySet()) {
                if (e.getValue() < first) { first = e.getValue(); job = e.getKey(); }
            }
            if (job == null) break;
            pending.remove(job);
            time = first;
            job.run();
        }
        time = end;
    }
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void automaticSwitch() {
        SlidesTest h = new SlidesTest();
        Slides s = new Slides(h);
        s.foreground(true);
        s.playback(true,true);
        h.advance(59999);
        s.setAutomatic(false);
        check(h.pending.isEmpty());
        s.start(false);
        s.interaction();
        s.playback(true,false);
        s.playback(true,true);
        h.advance(180000);
        check(h.automatic == 0 && !s.keepAudio());

        s.start(true);
        check(h.manual == 1 && s.keepAudio());
        s.dream(true);
        s.foreground(false);
        s.dream(false);
        s.foreground(true);
        h.advance(120000);
        check(!s.keepAudio() && h.automatic == 0 && h.pending.isEmpty());

        s.setAutomatic(true);
        h.advance(59999);
        check(h.automatic == 0);
        h.advance(1);
        check(h.automatic == 1);
        s.destroy();
        check(h.pending.isEmpty());

        // Restore the saved preference before the activity becomes visible.
        Slides restored = new Slides(h);
        restored.setAutomatic(false);
        restored.playback(true,true);
        restored.foreground(true);
        h.advance(120000);
        check(h.automatic == 1 && h.pending.isEmpty());
    }

    public static void main(String[] args) {
        automaticSwitch();
        SlidesTest h = new SlidesTest();
        Slides s = new Slides(h);
        s.foreground(true);
        s.playback(true,false);
        h.advance(90000);
        check(h.automatic == 0);
        s.playback(true,true);
        h.advance(59000);
        s.interaction();
        h.advance(59999);
        check(h.automatic == 0);
        h.advance(1);
        check(h.automatic == 1 && s.keepAudio());
        s.foreground(false);
        s.foreground(true);
        h.advance(100);
        s.dream(true);
        s.foreground(false);
        h.advance(1500);
        s.dream(false);
        s.foreground(true);
        h.advance(250);
        s.foreground(false);
        h.advance(180000);
        check(h.automatic == 1 && s.keepAudio());
        s.foreground(true);
        h.advance(1500);
        check(!s.keepAudio());
        h.advance(58499);
        check(h.automatic == 1);
        h.advance(1);
        check(h.automatic == 2);
        s.leave();
        s.playback(false,false);
        h.advance(120000);
        check(!s.keepAudio() && h.automatic == 2 && h.checks == 1);
        s.playback(true,true);
        h.advance(59900);
        s.playback(true,false);
        h.advance(500);
        check(h.automatic == 2);
        s.playback(true,true);
        h.advance(1);
        check(h.automatic == 3);
        h.advance(8000);
        check(!s.keepAudio() && h.checks == 2);
        s.foreground(false);
        s.start(true);
        h.advance(90000);
        check(h.manual == 0 && h.automatic == 3);
        s.foreground(true);
        h.available = false;
        s.start(true);
        check(h.manual == 1 && !s.keepAudio());
        h.available = true;
        s.start(true);
        s.start(true);
        check(h.manual == 2 && s.keepAudio());
        s.dream(true);
        s.foreground(false);
        s.dream(false);
        s.leave();
        check(!s.keepAudio() && h.checks == 3);
        s.foreground(true);
        s.destroy();
        check(h.pending.isEmpty());
        System.out.println("SkyFolio idle, reset, pause, transition, return, exit and error tests OK");
    }
}
