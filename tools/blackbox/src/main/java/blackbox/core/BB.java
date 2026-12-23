package blackbox.core;

import blackbox.report.Chistka;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** The recorder inside the game. Every method is safe to call at any time and never throws. */
public final class BB {
    private BB() {}

    public static final String VERSION = "1.0.0";
    public static File gameDir, home, session;
    public static String id = "";
    public static Nastroyki cfg = new Nastroyki();
    /** True while Minecraft wants to keep running; null until the game exists. */
    public static volatile BooleanSupplier gameRunning;
    public static volatile Thread mainThread;

    private static volatile Zapis.Writer w;
    private static OutputStream toWatcher;
    private static RandomAccessFile lockFile;
    @SuppressWarnings("unused") private static FileLock lock;
    private static String lastLine = "";
    private static long lastLineAt;
    private static final List<String> early = new ArrayList<>();

    public static boolean on() { return w != null; }

    static void start(File game) {
        try {
            gameDir = game.getAbsoluteFile();
            home = new File(gameDir, "vylety");
            String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
            id = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + "-" + pid;
            session = new File(home, "sluzhebnoe/" + id);
            Files.createDirectories(session.toPath());
            cfg = Nastroyki.load(gameDir);
            writeReadme();
            lockFile = new RandomAccessFile(new File(session, "igra.lock"), "rw");
            lock = lockFile.getChannel().tryLock();
            Zapis.Writer x = new Zapis.Writer(session);
            x.alive(System.currentTimeMillis());
            x.phase(Zapis.P_START);
            file("seans.txt", "id=" + id + "\npid=" + pid + "\nstart=" + System.currentTimeMillis() + "\ncwd=" + new File("").getAbsolutePath() + "\n");
            mainThread = Thread.currentThread();
            w = x;
            file("sistema.txt", systemInfo());
            file("faily.tsv", modFiles());
            line("Игра запускается, Чёрный ящик " + VERSION);
            Runtime.getRuntime().addShutdownHook(new Thread(BB::onExit, "BlackBox-Vyhod"));
        } catch (Throwable t) {
            w = null;
            System.err.println("[BlackBox] запись не началась: " + t);
        }
    }

    // ------------------------------------------------------------------ recording

    public static void line(String s) {
        Zapis.Writer x = w;
        if (x == null) return;
        try { x.line(s); } catch (Throwable ignored) {}
    }

    /** Same text twice in a row within two seconds is written once. */
    public static void lineOnce(String s) {
        long now = System.currentTimeMillis();
        if (s.equals(lastLine) && now - lastLineAt < 2000) return;
        lastLine = s;
        lastLineAt = now;
        line(s);
    }

    public static void slot(int i, String s) {
        Zapis.Writer x = w;
        if (x == null) return;
        try { x.slot(i, s); } catch (Throwable ignored) {}
    }

    public static void phase(int p) { Zapis.Writer x = w; if (x != null) x.phase(p); }
    public static int phase() { Zapis.Writer x = w; return x == null ? 0 : x.phase(); }
    public static void tick() { Zapis.Writer x = w; if (x != null) x.tick(System.currentTimeMillis()); }
    public static void frame() { Zapis.Writer x = w; if (x != null) x.frame(System.currentTimeMillis()); }
    static void alive() { Zapis.Writer x = w; if (x != null) x.alive(System.currentTimeMillis()); }
    public static void loaded() { Zapis.Writer x = w; if (x != null) x.loaded(); }
    public static void oom() { Zapis.Writer x = w; if (x != null) x.oom(); }

    public static void file(String name, String text) {
        try { Files.write(new File(session, name).toPath(), text.getBytes(StandardCharsets.UTF_8)); } catch (Throwable ignored) {}
    }

    public static void append(String name, String text) {
        try { Files.write(new File(session, name).toPath(), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (Throwable ignored) {}
    }

    // ------------------------------------------------------------------ watcher process

    /** Strings the watcher must cut out of the logs. They go through a pipe and are never written to disk. */
    public static synchronized void secret(char kind, String value) {
        if (value == null || value.length() < 4) return;
        String l = kind + " " + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)) + "\n";
        if (toWatcher == null) { early.add(l); return; }
        try { toWatcher.write(l.getBytes(StandardCharsets.US_ASCII)); toWatcher.flush(); } catch (IOException ignored) {}
    }

    static synchronized void startWatcher(File modJar) {
        if (!on() || modJar == null || !modJar.isFile() || toWatcher != null) return;
        try {
            File jar = new File(session, "nablyudatel.jar"); // own copy, so the mod file itself stays free to replace
            Files.copy(modJar.toPath(), jar.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File bin = new File(System.getProperty("java.home"), "bin"), exe = new File(bin, "javaw.exe");
            if (!exe.isFile()) exe = new File(bin, "java");
            ProcessBuilder pb = new ProcessBuilder(exe.getPath(), "-Xms8m", "-Xmx96m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Dfile.encoding=UTF-8",
                    "-cp", jar.getPath(), "blackbox.report.Nablyudatel", gameDir.getPath(), session.getPath());
            Map<String, String> env = pb.environment();
            env.remove("JAVA_TOOL_OPTIONS"); env.remove("_JAVA_OPTIONS"); env.remove("JDK_JAVA_OPTIONS");
            pb.directory(gameDir);
            pb.redirectErrorStream(true);
            pb.redirectOutput(new File(session, "nablyudatel.log"));
            Process p = pb.start();
            toWatcher = p.getOutputStream();
            for (String l : early) toWatcher.write(l.getBytes(StandardCharsets.US_ASCII));
            early.clear();
            toWatcher.flush();
        } catch (Throwable t) {
            line("Наблюдатель не запустился: " + t + ". Архив соберётся при следующем запуске игры.");
        }
    }

    // ------------------------------------------------------------------ exit

    private static void onExit() {
        Zapis.Writer x = w;
        if (x == null) return;
        try { Prosadki.finish(); } catch (Throwable ignored) {}
        try {
            BooleanSupplier r = gameRunning;
            if (r != null && !r.getAsBoolean()) {
                x.line("Игра закрывается обычным выходом");
                x.exit(Zapis.EXIT_CLEAN);
                return;
            }
            StringBuilder who = new StringBuilder();
            for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                boolean exits = false;
                for (StackTraceElement f : e.getValue()) if (f.getClassName().equals("java.lang.Shutdown") || f.getClassName().equals("java.lang.Runtime") && f.getMethodName().equals("exit")) exits = true;
                if (!exits || e.getKey().getName().contains("SIG")) continue;
                who.append("Поток: ").append(e.getKey().getName()).append('\n');
                for (StackTraceElement f : e.getValue()) who.append("\tat ").append(f).append('\n');
            }
            if (who.length() > 0) {
                file("vyhod.txt", who.toString());
                x.line("Игру закрывает код (System.exit)");
                x.exit(Zapis.EXIT_BY_CODE);
            } else {
                x.line("Игру закрывают снаружи (выход из Windows или команда завершения)");
                x.exit(Zapis.EXIT_OUTSIDE);
            }
        } catch (Throwable ignored) {}
    }

    // ------------------------------------------------------------------ static info

    private static String systemInfo() {
        StringBuilder s = new StringBuilder();
        s.append("Система: ").append(p("os.name")).append(' ').append(p("os.version")).append(' ').append(p("os.arch")).append('\n');
        s.append("Java: ").append(p("java.version")).append(", ").append(p("java.vendor")).append(", ").append(p("java.vm.name")).append(", ").append(p("sun.arch.data.model")).append(" бит\n");
        s.append("Процессоров: ").append(Runtime.getRuntime().availableProcessors()).append('\n');
        s.append("Память Java: до ").append(Runtime.getRuntime().maxMemory() >> 20).append(" МБ\n");
        try {
            com.sun.management.OperatingSystemMXBean os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            s.append("Память компьютера: ").append(os.getTotalPhysicalMemorySize() >> 20).append(" МБ, свободно при запуске ").append(os.getFreePhysicalMemorySize() >> 20)
                    .append(" МБ, файл подкачки ").append(os.getTotalSwapSpaceSize() >> 20).append(" МБ, свободно ").append(os.getFreeSwapSpaceSize() >> 20).append(" МБ\n");
        } catch (Throwable ignored) {}
        s.append("Свободно на диске игры: ").append(gameDir.getUsableSpace() >> 20).append(" МБ\n");
        Chistka c = new Chistka();
        s.append("Параметры Java:\n");
        for (String a : ManagementFactory.getRuntimeMXBean().getInputArguments()) s.append("  ").append(c.line(a)).append('\n');
        return s.toString();
    }

    private static String p(String k) { return System.getProperty(k, "?"); }

    private static String modFiles() {
        StringBuilder s = new StringBuilder();
        for (String d : new String[]{"mods", "mods/1.12.2"}) {
            File[] l = new File(gameDir, d).listFiles();
            if (l != null) for (File f : l) if (f.isFile()) s.append(d).append('/').append(f.getName()).append('\t').append(f.length()).append('\t').append(f.lastModified()).append('\n');
        }
        return s.toString();
    }

    private static void writeReadme() throws IOException {
        File f = new File(home, "PROCHTI.txt");
        String t = "\uFEFFЧёрный ящик: записи о вылетах игры\r\n\r\n"
                + "Если игра вылетела, здесь появится файл vylet-ДАТА_ВРЕМЯ.zip. Отправь тому, кто чинит сборку, самый новый такой файл.\r\n"
                + "Если вылет был только что, подожди полминуты. Если файла нет, запусти игру ещё раз и подожди пару минут: он соберётся сам.\r\n\r\n"
                + "Папка prosadki: записи о подвисаниях и просадках сервера, по файлу на день.\r\n"
                + "Папку sluzhebnoe отправлять не нужно, это рабочие файлы мода.\r\n\r\n"
                + "Из архива вырезаны: токены входа, имя пользователя Windows, IP-адреса и адрес сервера.\r\n"
                + "В нём остаются ник, координаты в игре и логи игры, а в логах бывает переписка из чата.\r\n"
                + "Сам мод ничего никуда не отправляет.\r\n";
        byte[] b = t.getBytes(StandardCharsets.UTF_8);
        if (f.length() != b.length) Files.write(f.toPath(), b);
    }
}
