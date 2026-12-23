package blackbox.core;

import blackbox.report.Vinovnik;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Log of slowdowns: vylety/prosadki/prosadki-DATE.txt. Client freezes, low FPS, slow server. */
public final class Prosadki {
    private Prosadki() {}

    /** Package to mod name, filled when the mods are loaded. */
    public static volatile Map<String, String> packages = Collections.emptyMap();
    /** Where the player is and what is open; updated once a second by the client. */
    public static volatile String where = "";
    static volatile boolean sampling;

    private static final Queue<String> out = new ConcurrentLinkedQueue<>();
    private static final List<StackTraceElement[]> lowSamples = Collections.synchronizedList(new ArrayList<>());
    private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss");

    private static void write(long at, String text) {
        if (!BB.cfg.lagLog) return;
        String t;
        synchronized (TIME) { t = TIME.format(new Date(at)); }
        out.add("[" + t + "] " + text + "\n");
        int nl = text.indexOf('\n');
        BB.line("[просадка] " + (nl < 0 ? text : text.substring(0, nl)));
    }

    static synchronized void flush() {
        if (out.isEmpty()) return;
        try {
            File d = new File(BB.home, "prosadki");
            Files.createDirectories(d.toPath());
            File f = new File(d, "prosadki-" + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + ".txt");
            StringBuilder s = new StringBuilder();
            if (!f.exists()) {
                s.append("\uFEFFПросадки за день. TPS сервера клиент считает сам, нормальный темп 20.\n\n");
                File[] old = d.listFiles((x, n) -> n.matches("prosadki-\\d{4}-\\d\\d-\\d\\d\\.txt"));
                if (old != null) { Arrays.sort(old); for (int i = 0; i < old.length - 13; i++) old[i].delete(); }
            }
            for (String l; (l = out.poll()) != null; ) s.append(l);
            if (f.length() < 20L << 20) Files.write(f.toPath(), s.toString().replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------------ client

    private static volatile long clientStallAt;

    static void freeze(long ms, List<StackTraceElement[]> samples, long gc, long stall) {
        clientStallAt = System.currentTimeMillis();
        StringBuilder s = new StringBuilder("ИГРА ПОДВИСЛА на " + ms + " мс | " + where + " | память " + Storozh.memory() + "\n");
        if (gc > ms / 2) s.append("    Причина: Java собирала мусор ").append(gc).append(" мс. Игре тесно в памяти или кто-то создаёт много объектов.\n");
        else if (stall > ms / 2) s.append("    Причина: стояла вся Java, но не из-за сборки мусора. Похоже на занятый процессор, диск или нехватку памяти компьютера.\n");
        else if (gc > 100) s.append("    Сборка мусора заняла ").append(gc).append(" мс из этого времени.\n");
        s.append(busy(samples));
        write(System.currentTimeMillis() - ms, s.toString().trim());
    }

    static void sample(StackTraceElement[] st) { if (lowSamples.size() < 3000) lowSamples.add(st); }

    private static int lowSeconds, goodSeconds, lowMin, lowSum;
    private static double usual;

    /** Once a second from the client thread. fps < 0 means there is nothing to measure. */
    public static void second(int fps, int ping) {
        server(ping);
        if (fps < 0) { endLow(); return; }
        boolean low = fps < BB.cfg.lowFps && (usual == 0 || fps < usual * 0.6 || fps < 15);
        if (low) {
            if (lowSeconds++ == 0) { lowMin = fps; lowSum = 0; lowSamples.clear(); sampling = true; }
            lowMin = Math.min(lowMin, fps);
            lowSum += fps;
            goodSeconds = 0;
            if (lowSeconds >= 30) endLow();
        } else {
            usual = usual == 0 ? fps : usual * 0.95 + fps * 0.05;
            if (lowSeconds > 0 && ++goodSeconds >= 2) endLow();
        }
    }

    /** The game is closing: write what is still open. */
    static void finish() {
        endLow();
        disconnected();
        flush();
    }

    private static synchronized void endLow() {
        if (lowSeconds >= 3) {
            List<StackTraceElement[]> l;
            synchronized (lowSamples) { l = new ArrayList<>(lowSamples); }
            write(System.currentTimeMillis() - lowSeconds * 1000L, ("НИЗКИЙ FPS " + lowSeconds + " с: в среднем " + lowSum / lowSeconds + ", минимум " + lowMin + (usual > 0 ? ", обычно " + Math.round(usual) : "")
                    + " | " + where + " | память " + Storozh.memory() + "\n" + busy(l)).trim());
        }
        lowSeconds = goodSeconds = 0;
        sampling = false;
        lowSamples.clear();
    }

    /** Share of samples per mod or part of the game. */
    static String busy(List<StackTraceElement[]> samples) {
        if (samples.isEmpty()) return "";
        Map<String, Integer> count = new HashMap<>();
        Map<String, String> example = new HashMap<>();
        for (StackTraceElement[] st : samples) {
            String[] r = classify(st);
            count.merge(r[0], 1, Integer::sum);
            example.putIfAbsent(r[0], r[1]);
        }
        List<Map.Entry<String, Integer>> l = new ArrayList<>(count.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder s = new StringBuilder("    Чем был занят главный поток (замеров " + samples.size() + "):\n");
        for (int i = 0; i < Math.min(5, l.size()); i++) s.append("      ").append(l.get(i).getValue() * 100 / samples.size()).append("% ").append(l.get(i).getKey()).append(", ").append(example.get(l.get(i).getKey())).append('\n');
        return s.toString();
    }

    private static String[] classify(StackTraceElement[] st) {
        if (st.length == 0) return new String[]{"нет данных", ""};
        for (StackTraceElement e : st) {
            String c = e.getClassName();
            if (Vinovnik.vanilla(c)) continue;
            return new String[]{modOf(c), name(e)};
        }
        String area = null;
        StackTraceElement at = null;
        for (StackTraceElement e : st) {
            String c = e.getClassName(), m = e.getMethodName();
            if (at == null && c.startsWith("net.minecraft.") && !c.startsWith("net.minecraft.launchwrapper")) at = e;
            if (c.startsWith("org.lwjgl.opengl") && (m.startsWith("swapBuffers") || m.equals("update") && c.endsWith("Display") || m.equals("sync"))) area = "ждёт видеокарту или ограничение FPS";
            else if (area == null && (c.contains("ChunkRenderDispatcher") || c.contains("RenderChunk") || c.contains("ViewFrustum"))) area = "игра: перестраивает чанки";
            else if (area == null && c.contains("TileEntityRendererDispatcher")) area = "игра: рисует механизмы и сундуки";
            else if (area == null && c.contains("RenderManager")) area = "игра: рисует мобов и предметы";
            else if (area == null && c.contains("GuiIngame")) area = "игра: рисует интерфейс";
            else if (area == null && c.contains("NetHandlerPlayClient")) area = "игра: разбирает данные сервера";
            else if (area == null && c.contains("WorldClient")) area = "игра: такт мира";
            if (area != null) break;
        }
        if (area == null) area = st[0].isNativeMethod() && st[0].getClassName().startsWith("org.lwjgl.opengl") ? "игра: рисование, работает видеодрайвер" : "игра";
        return new String[]{area, name(at == null ? st[0] : at)};
    }

    private static String name(StackTraceElement e) { return e.getClassName() + "." + e.getMethodName() + (e.getLineNumber() > 0 ? ":" + e.getLineNumber() : ""); }

    public static String modOf(String c) {
        Map<String, String> p = packages;
        for (int i = c.lastIndexOf('.'); i > 0; i = c.lastIndexOf('.', i - 1)) { String m = p.get(c.substring(0, i)); if (m != null) return "мод " + m; }
        String[] w = c.split("\\.");
        return "код " + (w.length > 2 ? w[0] + "." + w[1] + "." + w[2] : c);
    }

    // ------------------------------------------------------------------ server

    private static final ArrayDeque<long[]> times = new ArrayDeque<>(); // arrival ms, world time
    private static volatile long lastPacket, quietUntil;
    private static long lagStart, longest, okSince;
    private static double lagMin;
    private static int lagPing;
    private static long worldBefore, worldBeforeAt;

    public static void connected() { synchronized (times) { times.clear(); lagStart = 0; } quietUntil = System.currentTimeMillis() + 15000; }
    public static void disconnected() {
        synchronized (times) { if (lagStart != 0) endLag(System.currentTimeMillis(), true); times.clear(); lagStart = 0; }
        quietUntil = Long.MAX_VALUE;
    }
    /** Dimension change: the clock of the world jumps. */
    public static void worldChanged() { synchronized (times) { times.clear(); } if (quietUntil != Long.MAX_VALUE) quietUntil = Math.max(quietUntil, System.currentTimeMillis() + 5000); }

    /** Network thread: every packet, and the clock the server sends every 20 ticks. */
    public static void packet() { lastPacket = System.currentTimeMillis(); }
    public static void clock(long world) {
        long now = System.currentTimeMillis();
        synchronized (times) {
            if (!times.isEmpty() && (world < times.peekLast()[1] || world - times.peekLast()[1] > 2000)) times.clear();
            times.addLast(new long[]{now, world});
            while (times.size() > 2 && now - times.peekFirst()[0] > 6000) times.removeFirst();
        }
    }

    /** Server speed seen from here, 20 is normal, -1 is unknown. */
    public static double tps() {
        synchronized (times) {
            if (times.size() < 3) return -1;
            long[] a = times.peekFirst(), b = times.peekLast();
            long t = Math.max(b[0], System.currentTimeMillis() - 1500) - a[0]; // silence counts as slowness
            return t < 1500 ? -1 : Math.min(20, (b[1] - a[1]) * 1000.0 / t);
        }
    }

    private static void server(int ping) {
        long now = System.currentTimeMillis();
        if (now < quietUntil) return;
        synchronized (times) {
            if (times.isEmpty()) return;
            double tps = tps();
            long silent = now - times.peekLast()[0];
            boolean bad = tps >= 0 && tps < BB.cfg.lowTps || silent > 2500;
            if (bad) {
                if (lagStart == 0) {
                    lagStart = silent > 2500 ? now - silent : now;
                    longest = 0; lagMin = 20; lagPing = ping;
                    worldBefore = times.peekLast()[1]; worldBeforeAt = times.peekLast()[0];
                    BB.line("[просадка] сервер отстаёт, TPS " + one(tps) + ", часов сервера нет " + silent + " мс");
                }
                okSince = 0;
                longest = Math.max(longest, silent);
                if (tps >= 0) lagMin = Math.min(lagMin, tps);
                lagPing = Math.max(lagPing, ping);
            } else if (lagStart != 0) {
                if (okSince == 0) okSince = now;
                if (now - okSince >= 3000) endLag(okSince, false);
            }
        }
    }

    private static void endLag(long end, boolean lost) {
        long ms = end - lagStart;
        StringBuilder s = new StringBuilder("СЕРВЕР ОТСТАВАЛ " + one(ms / 1000.0) + " с: TPS до " + one(lagMin) + (longest > 2500 ? ", самое долгое молчание " + one(longest / 1000.0) + " с" : "") + ", пинг " + lagPing + " | " + where);
        if (lost) s.append("\n    Закончилось отключением от сервера.");
        else if (!times.isEmpty()) {
            double real = (times.peekLast()[0] - worldBeforeAt) / 50.0, went = times.peekLast()[1] - worldBefore;
            if (Math.abs(clientStallAt - end) < ms + 5000) s.append("\n    В это же время подвисала сама игра у тебя, поэтому цифры могут быть завышены.");
            else if (real > 60 && went < real * 0.8) s.append("\n    Сервер потерял около ").append(Math.round((real - went) / 20)).append(" с игрового времени: тормозил он, а не связь.");
            else s.append("\n    Сервер почти наверстал время: была короткая заминка сервера или задержка связи, отсюда их не различить.");
        }
        write(lagStart, s.toString());
        lagStart = okSince = 0;
    }

    /** Explanation sent by the server mod. */
    public static void fromServer(long at, String head, List<String> more) {
        StringBuilder s = new StringBuilder("ПРИЧИНА ОТ СЕРВЕРА: " + head);
        for (String m : more) s.append("\n    ").append(m);
        write(at, s.toString());
    }

    private static String one(double d) { return d < 0 ? "?" : String.format(java.util.Locale.ROOT, "%.1f", d); }
}
