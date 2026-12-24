package laglog;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.server.MinecraftServer;

/**
 * Wakes up every few milliseconds. If it wakes up much too late, all of Java stood still. If the current tick is already
 * long, it looks what the server thread is doing. Everything slow (texts, the file) happens here, not in the tick.
 */
final class Watcher extends Thread {

    private static final long MS = 1_000_000L, REPORT = 600_000 * MS;
    /** Ordinary ticks end before this and are never looked at. */
    private static final int LOOK_AFTER_MS = 30;

    private final Thread server;
    private final LogFile log;
    private volatile boolean running = true;

    // written by the server thread
    private volatile long tickBegan;
    private volatile int tickNumber;
    private long tickEpoch, lastSent;
    private final long[] starts = new long[101];
    private final Queue<Tick> finished = new ConcurrentLinkedQueue<>();
    private final Queue<Pending> toSend = new ConcurrentLinkedQueue<>();

    // watcher thread only
    private final List<StackTraceElement[]> looks = new ArrayList<>();
    private int looksTick, skipped;
    private final Deque<long[]> freezes = new ArrayDeque<>();
    private final SimpleDateFormat clock = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT);
    private long lastLook = System.nanoTime() - REPORT, lastWritten, lastReport = System.nanoTime(), lastSnapshot, processCpu;
    private Map<Long, Long> threadCpu = new HashMap<>();
    private int reported;

    private final List<GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final OperatingSystemMXBean system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

    // totals, guarded by "this"
    private final Map<String, double[]> causes = new HashMap<>();
    private final long began = System.nanoTime();
    private int slowTicks, freezeCount, gcCount;
    private double slowMs, freezeMs, gcMs;

    Watcher(Thread server, LogFile log) {
        super("Lag Log");
        this.server = server;
        this.log = log;
        setDaemon(true);
        setPriority(Thread.MAX_PRIORITY);
    }

    // ---- server thread

    void tickStarted() {
        long now = System.nanoTime();
        tickEpoch = System.currentTimeMillis();
        int n = tickNumber + 1;
        starts[n % starts.length] = now;
        tickNumber = n;
        tickBegan = now;
    }

    void tickEnded(MinecraftServer mc) {
        long began = tickBegan, now = System.nanoTime();
        if (began == 0) return;
        if (now - began >= LagLog.slowTickMs * MS) {
            Tick t = new Tick();
            t.number = tickNumber;
            t.epoch = tickEpoch;
            t.from = began;
            t.to = now;
            t.tps = tps(now);
            t.players = Activity.describe(mc);
            t.chunksLoaded = Activity.chunksLoaded;
            t.chunksMade = Activity.chunksMade;
            finished.add(t);
        }
        tickBegan = 0;
        Activity.next(mc);
        if (!toSend.isEmpty() && now - lastSent > 1000 * MS) {
            lastSent = now;
            Pending longest = null, p;
            while ((p = toSend.poll()) != null) if (longest == null || p.drop.ms > longest.drop.ms) longest = p;
            Summary.send(mc, Collections.singletonList(Summary.json(longest.drop, tps(now))));
        }
    }

    /** Over the last 5 seconds of ticks. */
    private double tps(long now) {
        int n = tickNumber;
        int count = Math.min(100, n - 1);
        if (count <= 0) return 20;
        // the current tick counts with its real length
        double sec = (Math.max(now, starts[n % starts.length] + 50 * MS) - starts[(n - count) % starts.length]) / 1e9;
        return Math.min(20, (count + 1) / sec);
    }

    // ---- watcher thread

    @Override
    public void run() {
        long last = System.nanoTime(), gcBefore = gcTime();
        while (running) {
            LockSupport.parkNanos(LagLog.sampleMs * MS);
            long now = System.nanoTime(), gc = gcTime();
            try {
                boolean wrote = false;
                if (now - last > (LagLog.freezeMs + LagLog.sampleMs) * MS) {
                    freeze(last, now, gc - gcBefore);
                    wrote = true;
                }
                Tick t;
                while ((t = finished.poll()) != null) wrote |= tick(t);
                if (now - lastSnapshot > 2000 * MS) snapshot(now);
                if (now - lastReport > REPORT) {
                    lastReport = now;
                    report();
                    wrote = true;
                }
                // time spent on the file is not a freeze
                last = wrote ? System.nanoTime() : now;
                gcBefore = wrote ? gcTime() : gc;
                look(now);
            } catch (Throwable e) {
                LagLog.LOG.error("Lag log error", e);
                last = System.nanoTime();
            }
        }
        report();
    }

    void finish() {
        running = false;
        LockSupport.unpark(this);
        try {
            join(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void look(long now) {
        long began = tickBegan;
        if (began == 0 || now - began < LOOK_AFTER_MS * MS) return;
        // Every look stops all of Java for a moment, and on some computers such a stop is what freezes it for seconds.
        if (now - lastLook < LagLog.lookEverySec * 1000L * MS) return;
        lastLook = now;
        int n = tickNumber;
        StackTraceElement[] stack = server.getStackTrace();
        if (stack.length == 0 || n != tickNumber || tickBegan == 0) return;
        if (looksTick != n) looks.clear();
        looksTick = n;
        // a tick that hangs for minutes must not fill the memory
        if (looks.size() < 3000) looks.add(stack);
    }

    private long gcTime() {
        long sum = 0;
        for (GarbageCollectorMXBean c : collectors) sum += Math.max(0, c.getCollectionTime());
        return sum;
    }

    private void snapshot(long now) {
        lastSnapshot = now;
        processCpu = system.getProcessCpuTime();
        threadCpu = cpuByThread();
    }

    private Map<Long, Long> cpuByThread() {
        Map<Long, Long> cpu = new HashMap<>();
        if (threads.isThreadCpuTimeSupported()) for (long id : threads.getAllThreadIds()) cpu.put(id, threads.getThreadCpuTime(id));
        return cpu;
    }

    private void freeze(long from, long to, long gc) {
        long ms = (to - from) / MS;
        freezes.addLast(new long[]{from, to});
        while (freezes.size() > 50) freezes.removeFirst();
        boolean collector = gc * 10 >= ms * 6;
        StringBuilder text = new StringBuilder();
        String cause = collector ? "сборка мусора Java" : "замерла вся Java: стояли все потоки, моды в это время не работали";
        Drop drop = new Drop(System.currentTimeMillis() - ms, ms, collector ? Drop.GC : Drop.FREEZE, cause);
        text.append('[').append(clock.format(new Date(drop.time))).append("] ").append(collector ? "СБОРКА МУСОРА " : "ЗАМИРАНИЕ ")
                .append(ms).append(" мс\n  причина: ").append(cause).append('\n');
        if (lastSnapshot != 0) {
            double wall = to - lastSnapshot;
            Map<Long, Long> after = cpuByThread();
            long all = system.getProcessCpuTime() - processCpu, java = 0;
            Map<String, Long> burned = new HashMap<>();
            for (Map.Entry<Long, Long> e : after.entrySet()) {
                Long before = threadCpu.get(e.getKey());
                long used = e.getValue() - (before == null ? 0 : before);
                if (used <= 0) continue;
                java += used;
                ThreadInfo info = threads.getThreadInfo(e.getKey());
                if (info != null) burned.merge(info.getThreadName(), used, Long::sum);
            }
            text.append(String.format(Locale.ROOT, "  процессор: Java занимала %.1f ядра, из них внутренние потоки Java %.1f; весь компьютер %.0f%%; "
                    + "свободно памяти %d МБ; сборка мусора %d мс%n", all / wall, Math.max(0, all - java) / wall,
                    Math.max(0, system.getSystemCpuLoad()) * 100, system.getFreePhysicalMemorySize() >> 20, gc));
            List<Map.Entry<String, Long>> list = new ArrayList<>(burned.entrySet());
            list.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            StringBuilder names = new StringBuilder();
            for (Map.Entry<String, Long> e : list) {
                if (e.getValue() / wall < 0.05 || names.length() > 400) break;
                names.append(names.length() == 0 ? "" : ", ").append(e.getKey()).append(String.format(Locale.ROOT, " %.2f", e.getValue() / wall));
            }
            if (names.length() > 0) text.append("  потоки (ядра): ").append(names).append('\n');
        }
        log.write(text.toString());
        toSend(drop);
        synchronized (this) {
            if (collector) {
                gcCount++;
                gcMs += ms;
            } else {
                freezeCount++;
                freezeMs += ms;
            }
        }
        snapshot(System.nanoTime());
    }

    /** Returns true if something was written. */
    private boolean tick(Tick t) {
        long stood = 0;
        for (long[] f : freezes) stood += Math.max(0, Math.min(f[1], t.to) - Math.max(f[0], t.from));
        long ms = (t.to - t.from - stood) / MS;
        List<StackTraceElement[]> seen = looksTick == t.number ? new ArrayList<>(looks) : Collections.<StackTraceElement[]>emptyList();
        looks.clear();
        if (ms < LagLog.slowTickMs) return false;

        Map<String, Integer> count = new TreeMap<>();
        Map<String, StackTraceElement[]> example = new HashMap<>();
        for (StackTraceElement[] stack : seen) {
            String cause = Causes.of(stack);
            count.merge(cause, 1, Integer::sum);
            example.put(cause, stack);
        }
        List<Map.Entry<String, Integer>> top = new ArrayList<>(count.entrySet());
        top.sort((a, b) -> b.getValue() - a.getValue());
        for (Map.Entry<String, Integer> e : top) e.setValue(Math.round(e.getValue() * 100f / seen.size()));
        String main = top.isEmpty() ? "не смотрел" : main(top);
        String shown = top.isEmpty() ? null : Causes.group(main);
        StackTraceElement[] code = null;
        for (Map.Entry<String, Integer> e : top) {
            if (code == null && (e.getKey().equals(main) || Causes.group(e.getKey()).equals(shown))) code = example.get(e.getKey());
        }

        synchronized (this) {
            slowTicks++;
            slowMs += ms;
            if (top.isEmpty()) add(main, ms);
            for (Map.Entry<String, Integer> e : top) add(e.getKey(), ms * e.getValue() / 100.0);
        }
        Drop drop = new Drop(t.epoch, ms, Drop.TICK, main);
        drop.top = top;
        drop.players = t.players;
        toSend(drop);

        // constant lag must not flood the file; the totals still count every tick
        long now = System.nanoTime();
        if (now - lastWritten < 1000 * MS && ms < 500) {
            skipped++;
            return false;
        }
        lastWritten = now;
        StringBuilder text = new StringBuilder();
        text.append('[').append(clock.format(new Date(t.epoch))).append("] ДОЛГИЙ ТАКТ ").append(ms).append(" мс, TPS ")
                .append(String.format(Locale.ROOT, "%.1f", t.tps));
        if (stood > 0) text.append(" (и ещё ").append(stood / MS).append(" мс стояла вся Java)");
        if (skipped > 0) text.append(", до него ещё ").append(skipped).append(" долгих тактов");
        skipped = 0;
        text.append("\n  причина: ").append(main).append('\n');
        if (top.size() > 1) {
            text.append("  доли:");
            for (int i = 0; i < Math.min(6, top.size()); i++) {
                text.append(i == 0 ? " " : "; ").append(top.get(i).getValue()).append("% ").append(top.get(i).getKey());
            }
            text.append('\n');
        }
        for (Activity.Player p : t.players) {
            text.append("  игрок ").append(p.name).append(" (измерение ").append(p.dim).append(", чанк ").append(p.chunkX).append(' ')
                    .append(p.chunkZ).append("): ").append(p.act).append('\n');
        }
        if (t.chunksLoaded + t.chunksMade > 0) {
            text.append("  чанки за последние 2 с: загружено ").append(t.chunksLoaded).append(", создано ").append(t.chunksMade).append('\n');
        }
        if (code != null) text.append("  код: ").append(Causes.path(code)).append('\n');
        log.write(text.toString());
        return true;
    }

    /** One cause if it takes a quarter of the tick, otherwise the largest group with its largest part. */
    private static String main(List<Map.Entry<String, Integer>> top) {
        Map.Entry<String, Integer> first = top.get(0);
        if (first.getValue() >= 25) return first.getKey();
        Map<String, Integer> groups = new HashMap<>();
        for (Map.Entry<String, Integer> e : top) groups.merge(Causes.group(e.getKey()), e.getValue(), Integer::sum);
        String best = Collections.max(groups.entrySet(), Map.Entry.comparingByValue()).getKey();
        for (Map.Entry<String, Integer> e : top) {
            if (!Causes.group(e.getKey()).equals(best)) continue;
            String part = e.getKey().equals(best) ? "" : ", больше всего " + e.getKey() + " " + e.getValue() + "%";
            return best + ": вместе " + groups.get(best) + "%" + part;
        }
        return first.getKey();
    }

    private void add(String cause, double ms) {
        double[] sum = causes.get(cause);
        if (sum == null) {
            // names come from class names, so there can not be endless many; the limit is only a guard
            if (causes.size() >= 2000) cause = "остальное";
            sum = causes.computeIfAbsent(cause, c -> new double[2]);
        }
        sum[0]++;
        sum[1] += ms;
    }

    private void toSend(Drop drop) {
        if (LagLog.toClients && toSend.size() < 100) toSend.add(new Pending(drop));
    }

    private void report() {
        int now;
        synchronized (this) {
            now = slowTicks + freezeCount + gcCount;
        }
        if (now == reported) return;
        reported = now;
        log.write("[" + clock.format(new Date()) + "] ИТОГ\n  " + total().replace("\n", "\n  ") + "\n");
    }

    synchronized String total() {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "За %d мин с запуска: долгих тактов %d (%.1f с), замираний всей Java %d (%.1f с), долгих сборок мусора %d (%.1f с)",
                (System.nanoTime() - began) / MS / 60_000, slowTicks, slowMs / 1000, freezeCount, freezeMs / 1000, gcCount, gcMs / 1000));
        List<Map.Entry<String, double[]>> list = new ArrayList<>(causes.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue()[1], a.getValue()[1]));
        for (int i = 0; i < Math.min(12, list.size()); i++) {
            double[] v = list.get(i).getValue();
            text.append(String.format(Locale.ROOT, "%n%.1f с в %d тактах: %s", v[1] / 1000, (int) v[0], list.get(i).getKey()).replace("\r", ""));
        }
        return text.toString();
    }

    /** What the server thread knows about a long tick. */
    private static final class Tick {
        int number, chunksLoaded, chunksMade;
        long epoch, from, to;
        double tps;
        List<Activity.Player> players;
    }

    private static final class Pending {
        final Drop drop;

        Pending(Drop drop) {
            this.drop = drop;
        }
    }
}
