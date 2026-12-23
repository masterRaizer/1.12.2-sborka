package blackbox.core;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Looks at the game from the side: notices hangs, takes thread dumps, samples what the main thread is busy with. */
public final class Storozh extends Thread {
    private static final int STEP = 50;
    /** Text of the loading bars, set once Forge is far enough. */
    public static volatile Supplier<String> progress;
    private static volatile long frameNano;
    private static volatile boolean gameLoaded;

    private Storozh() { super("BlackBox-Storozh"); setDaemon(true); setPriority(Thread.MAX_PRIORITY - 1); }

    static void launch() { new Storozh().start(); }

    /** Called by the main thread on every frame and tick. */
    public static void beat() { frameNano = System.nanoTime(); }
    public static void loaded() { frameNano = System.nanoTime(); gameLoaded = true; BB.loaded(); }

    private static long gcTime() {
        long t = 0;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) t += Math.max(0, b.getCollectionTime());
        return t;
    }

    @Override public void run() {
        List<StackTraceElement[]> samples = new ArrayList<>();
        long prev = System.nanoTime(), gcPrev = gcTime(), seenFrame = 0, gcAtFrame = gcPrev, stallSum = 0;
        long lastFrameGap = 0;
        int dumps = 0, loop = 0;
        String lastLoad = "";
        while (true) {
            try {
                Thread.sleep(STEP);
                long now = System.nanoTime(), late = (now - prev) / 1000000 - STEP;
                prev = now;
                loop++;
                BB.alive();
                if (late > 150) {
                    stallSum += late;
                    long gc = gcTime() - gcPrev;
                    if (late > 1000) BB.line("Вся Java стояла " + late + " мс" + (gc > late / 2 ? ", сборка мусора" : ", не сборка мусора"));
                }
                gcPrev = gcTime();
                Prosadki.flush();
                if (!gameLoaded) {
                    if (loop % 20 == 0) {
                        Supplier<String> p = progress;
                        String s = p == null ? "" : p.get();
                        if (s != null && !s.isEmpty() && !s.equals(lastLoad)) { lastLoad = s; BB.slot(Zapis.S_LOAD, s); BB.line("Загрузка: " + s + ", память " + memory()); }
                    }
                    continue;
                }
                long f = frameNano;
                if (f != seenFrame) {
                    lastFrameGap = seenFrame == 0 ? 0 : (f - seenFrame) / 1000000;
                    // beats come far more often than this loop runs, so a long gap here is a real pause
                    if (!samples.isEmpty() || lastFrameGap > BB.cfg.freezeMs) {
                        long len = Math.max(lastFrameGap - STEP, 0);
                        if (len >= BB.cfg.freezeMs) Prosadki.freeze(len, samples, gcTime() - gcAtFrame, stallSum);
                        if (dumps > 0) BB.line("Игра отвисла, стояла " + len / 1000 + " с");
                    }
                    samples = new ArrayList<>();
                    seenFrame = f;
                    gcAtFrame = gcTime();
                    stallSum = 0;
                    dumps = 0;
                }
                long age = (System.nanoTime() - f) / 1000000;
                Thread main = BB.mainThread;
                boolean low = Prosadki.sampling && loop % 2 == 0;
                if (main != null && (age > 150 && samples.size() < 600 || low)) {
                    StackTraceElement[] s = main.getStackTrace();
                    if (age > 150 && samples.size() < 600) samples.add(s);
                    if (low) Prosadki.sample(s);
                }
                long hang = BB.cfg.hangSeconds * 1000L;
                if (age > hang && dumps == 0 || age > hang * 3 && dumps == 1 || age > hang * 12 && dumps == 2) {
                    dumps++;
                    BB.line("ИГРА ЗАВИСЛА: главный поток не отвечает " + age / 1000 + " с, память " + memory() + ", снимок потоков записан");
                    BB.file("zavisanie-" + System.currentTimeMillis() + ".txt", dump(main));
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                if (t instanceof OutOfMemoryError) BB.oom();
            }
        }
    }

    public static String memory() {
        Runtime r = Runtime.getRuntime();
        return ((r.totalMemory() - r.freeMemory()) >> 20) + " из " + (r.maxMemory() >> 20) + " МБ";
    }

    private static String dump(Thread main) {
        StringBuilder s = new StringBuilder();
        if (main != null) {
            s.append("Главный поток, состояние ").append(main.getState()).append('\n');
            for (StackTraceElement e : main.getStackTrace()) s.append("\tat ").append(e).append('\n');
            s.append('\n');
        }
        long[] dead = ManagementFactory.getThreadMXBean().findDeadlockedThreads();
        if (dead != null) s.append("ВЗАИМНАЯ БЛОКИРОВКА потоков: ").append(java.util.Arrays.toString(dead)).append("\n\n");
        for (ThreadInfo i : ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)) {
            s.append('"').append(i.getThreadName()).append("\" #").append(i.getThreadId()).append(' ').append(i.getThreadState());
            LockInfo l = i.getLockInfo();
            if (l != null) s.append(" ждёт ").append(l).append(i.getLockOwnerName() == null ? "" : ", держит \"" + i.getLockOwnerName() + "\"");
            s.append('\n');
            StackTraceElement[] st = i.getStackTrace();
            for (int k = 0; k < st.length; k++) {
                s.append("\tat ").append(st[k]).append('\n');
                for (MonitorInfo m : i.getLockedMonitors()) if (m.getLockedStackDepth() == k) s.append("\t- держит ").append(m).append('\n');
            }
            s.append('\n');
        }
        return s.toString();
    }
}
