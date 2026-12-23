package blackbox.report;

import blackbox.core.Nastroyki;
import blackbox.core.Zapis;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Decides what happened to a finished session and packs one zip for it. */
public final class Sborshik {
    private static final long MB = 1024 * 1024, GOOD_ZIP = 9 * MB + MB / 2; // a free Discord account sends up to 10 MB
    private final File game, dir;
    private final Chistka clean;
    private final Nastroyki cfg;
    private Zapis.Reader st;
    private long start, end;
    private String pid = "", id = "", cwd = "";
    private final Map<String, String> packages = new HashMap<>();
    private final Map<String, String> classCache = new HashMap<>();
    /** False for exits that are probably not a crash: the folder is not opened then. */
    public boolean alarming = true;

    public Sborshik(File game, File dir, Chistka clean, Nastroyki cfg) {
        this.game = game; this.dir = dir; this.clean = clean; this.cfg = cfg;
    }

    public File collect(boolean live) throws Exception {
        Properties p = new Properties();
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(new File(dir, "seans.txt")), StandardCharsets.UTF_8)) {
            StringBuilder s = new StringBuilder();
            for (int c; (c = r.read()) >= 0; ) s.append((char) c);
            for (String l : s.toString().split("\n")) { int e = l.indexOf('='); if (e > 0) p.setProperty(l.substring(0, e), l.substring(e + 1)); } // not Properties.load: backslashes in paths
        }
        id = p.getProperty("id", dir.getName()); pid = p.getProperty("pid", ""); cwd = p.getProperty("cwd", game.getPath());
        start = Long.parseLong(p.getProperty("start", "0"));
        st = new Zapis.Reader(dir);
        end = Math.max(st.alive, start);

        List<File> crashes = crashReports(live), hs = hsErr();
        if (live && crashes.isEmpty() && hs.isEmpty() && st.exit != Zapis.EXIT_CLEAN) { Thread.sleep(3000); crashes = crashReports(true); hs = hsErr(); }
        if (crashes.isEmpty() && hs.isEmpty() && st.exit == Zapis.EXIT_CLEAN && !st.oom) return null;

        for (String l : read("pakety.tsv").split("\n")) { int t = l.indexOf('\t'); if (t > 0) packages.put(l.substring(0, t), l.substring(t + 1)); }
        File latest = findLog("latest.log", live), debug = findLog("debug.log", live);
        String windows = windowsEvents(live);
        String summary = summary(crashes, hs, latest, windows);

        File home = dir.getParentFile().getParentFile();
        File out = new File(home, "vylet-" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date(end)) + ".zip"), part = new File(home, out.getName() + ".part");
        String mods = modList();
        for (int round = 0; round < 3; round++) {
            try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(part.toPath()))) {
                z.setLevel(9);
                text(z, "00-SVODKA.txt", summary);
                text(z, "01-pered-vyletom.txt", "Что происходило в игре до вылета, самое новое внизу. Время по часам компьютера.\n\n" + st.journal);
                text(z, "02-mody.txt", mods);
                text(z, "03-sistema.txt", read("sistema.txt") + read("video.txt") + "\n" + read("okruzhenie.txt"));
                for (File f : crashes) log(z, "crash-reports/" + f.getName(), f, 4 * MB, 4 * MB);
                for (File f : hs) log(z, "java/" + f.getName(), f, 4 * MB, 4 * MB);
                String exit = read("vyhod.txt");
                if (!exit.isEmpty()) text(z, "04-kto-zakryl-igru.txt", exit);
                File[] files = dir.listFiles();
                if (files != null) { Arrays.sort(files); for (File f : files) if (f.getName().startsWith("zavisanie-")) log(z, "zavisaniya/" + f.getName(), f, 2 * MB, MB); }
                if (!windows.isEmpty()) text(z, "windows-sobytiya.txt", windows);
                long k = round == 0 ? 12 * MB : round == 1 ? 3 * MB : MB;
                if (latest != null) log(z, "logs/latest.log", latest, k / 4, k);
                if (debug != null) log(z, "logs/debug.log", debug, k / 4, k);
                File ct = new File(game, "crafttweaker.log");
                if (ct.lastModified() >= start && ct.lastModified() <= end + 60000) log(z, "logs/crafttweaker.log", ct, MB / 2, MB);
                for (File f : lagLogs()) log(z, "prosadki/" + f.getName(), f, MB / 4, 2 * MB);
                for (String o : new String[]{"options.txt", "optionsof.txt", "optionsshaders.txt"}) if (new File(game, o).isFile()) log(z, "nastroyki/" + o, new File(game, o), MB, MB);
            }
            if (part.length() <= GOOD_ZIP) break;
        }
        Files.move(part.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING);
        prune(home);
        return out;
    }

    // ------------------------------------------------------------------ verdict

    private String summary(List<File> crashes, List<File> hs, File latest, String windows) {
        StringBuilder s = new StringBuilder();
        String title, detail = "";
        List<String> stack = new ArrayList<>();
        String logText = latest == null ? "" : tail(latest, 600000);
        boolean oom = st.oom || logText.contains("java.lang.OutOfMemoryError");
        long hung = st.loaded && st.frame > 0 ? st.alive - Math.max(st.frame, st.tick) : 0;

        if (!hs.isEmpty()) {
            String t = head(hs.get(hs.size() - 1), 400000);
            List<String> l = Arrays.asList(t.split("\r?\n"));
            String frame = after(l, "# Problematic frame:");
            boolean mem = t.contains("There is insufficient memory for the Java Runtime Environment") || t.contains("Out of Memory Error");
            if (mem) title = "Компьютеру не хватило памяти: Java не смогла получить её у системы и упала";
            else title = "Упала сама Java (" + library(frame) + ")";
            for (String x : l) if (x.startsWith("# ") && (x.contains("EXCEPTION_") || x.contains("SIG") || x.contains("Internal Error") || x.contains("failed to allocate") || x.contains("malloc") || x.contains("mmap"))) detail += "  " + x.substring(2).trim() + "\n";
            if (!frame.isEmpty()) detail += "  Место падения: " + frame.replaceFirst("^#\\s*", "") + "\n";
            boolean java = false;
            for (String x : l) {
                if (x.startsWith("Current thread")) detail += "  " + x.trim() + "\n";
                if (x.startsWith("Java frames") || x.startsWith("Native frames")) java = true;
                else if (java && x.isEmpty()) { if (!stack.isEmpty()) break; }
                else if (java) stack.add(x);
            }
        } else if (!crashes.isEmpty()) {
            String t = head(crashes.get(crashes.size() - 1), MB);
            List<String> l = Arrays.asList(t.split("\r?\n"));
            int d = 0;
            while (d < l.size() && !l.get(d).startsWith("Description:")) d++;
            boolean seen = false;
            for (int i = d + 1; i < l.size() && !l.get(i).startsWith("A detailed walkthrough"); i++) if (seen || !l.get(i).trim().isEmpty()) { seen = true; stack.add(l.get(i)); }
            while (!stack.isEmpty() && stack.get(stack.size() - 1).trim().isEmpty()) stack.remove(stack.size() - 1);
            title = "Игра закрылась с ошибкой: " + (d < l.size() ? l.get(d).substring(12).trim() : "без описания");
            if (st.exit == Zapis.EXIT_CLEAN) { title = "Была ошибка, но игра её пережила и закрылась сама: " + title.substring(title.indexOf(':') + 2); alarming = false; }
            for (String x : stack) if (!x.trim().startsWith("at ") && !x.trim().startsWith("...") && !x.trim().isEmpty() && !x.startsWith("No Mixin Metadata") && detail.length() < 3000) detail += "  " + cut(x.trim(), 400) + "\n";
            if (t.contains("ExitTrappedException")) detail += "  Это значит, что код мода пытался сам закрыть игру, а Forge это остановил и сделал отчёт.\n";
            Pattern key = Pattern.compile("^\\s*(Entity Type|Entity Name|Entity's Exact location|Block type|Block|Block location|Name|Item Type|Item Name|Registry Name|Screen name|Affected level|Tag|Texture location|Resource location)\\s*:.*");
            List<String> extra = new ArrayList<>();
            for (String x : l) if (key.matcher(x).matches() && extra.size() < 12) extra.add("  " + cut(x.trim(), 300));
            if (!extra.isEmpty()) detail += "Подробности из отчёта Minecraft:\n" + String.join("\n", extra) + "\n";
        } else if (st.exit == Zapis.EXIT_CLEAN) {
            title = "Игре не хватило памяти, после этого её закрыли";
            stack.addAll(Arrays.asList(read("pamyat.txt").split("\n")));
        } else if (st.exit == Zapis.EXIT_BY_CODE || logText.contains("Java has been asked to exit")) {
            title = "Игру закрыл код мода или самой игры, без отчёта об ошибке";
            stack.addAll(Arrays.asList(read("vyhod.txt").split("\n")));
            int i = logText.lastIndexOf("Java has been asked to exit");
            if (i >= 0) for (String x : logText.substring(i).split("\n")) { if (stack.size() > 80) break; int c = x.indexOf("]: \t"); if (c >= 0) stack.add("\tat " + x.substring(c + 4).trim()); }
        } else if (st.exit == Zapis.EXIT_OUTSIDE) {
            title = "Игру закрыли снаружи: выход из Windows, выключение или команда завершения";
            alarming = false;
        } else if (hung > cfg.hangSeconds * 1000L) {
            title = "Игра зависла на " + hung / 1000 + " с, и её закрыли";
            File z = null;
            File[] f = dir.listFiles();
            if (f != null) for (File x : f) if (x.getName().startsWith("zavisanie-") && (z == null || x.lastModified() > z.lastModified())) z = x;
            if (z != null) for (String x : head(z, MB).split("\n")) { if (x.isEmpty() && stack.size() > 1) break; stack.add(x); }
        } else {
            title = "Игра исчезла без отчёта об ошибке" + (st.loaded ? "" : " во время загрузки");
            detail = "  Так бывает, когда процесс закрыли через диспетчер задач или кнопкой в лаунчере, когда выключился компьютер,\n  когда Windows закрыла игру из-за нехватки памяти или когда упал драйвер. Смотри последние действия ниже.\n";
        }
        if (oom) detail += "  В логе есть нехватка памяти Java (OutOfMemoryError): игре мало выделенной памяти или мод её съел.\n";
        for (String x : windows.split("\n")) if (x.startsWith("!")) detail += "  Windows: " + x.substring(1).trim() + "\n";

        s.append("ЧЁРНЫЙ ЯЩИК: СВОДКА О ВЫЛЕТЕ\n\n").append(title).append('\n').append(detail).append('\n');
        SimpleDateFormat f = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss");
        s.append("Когда: ").append(f.format(new Date(end))).append(", игра работала ").append(span(end - start)).append('\n');
        s.append("Чем была занята: ").append(st.phase >= 0 && st.phase < Zapis.PHASES.length ? Zapis.PHASES[st.phase] : "?").append(st.loaded ? "" : " (игра ещё загружалась)").append("\n\n");

        s.append("ПОД ПОДОЗРЕНИЕМ\n");
        Map<String, String> who = Vinovnik.mods(stack, this::modOf);
        int n = 0;
        for (Map.Entry<String, String> e : who.entrySet()) { if (++n > 4) break; s.append("  ").append(n).append(". ").append(e.getKey()).append(", строка ").append(e.getValue()).append('\n'); }
        if (n > 0) s.append("  Это моды, чей код был в цепочке вызовов, ближайший к ошибке первый. Точную причину назовёт разбор стека.\n");
        else {
            String hover = st.slots[Zapis.S_HOVER];
            s.append("  По цепочке вызовов мод определить нельзя.\n");
            if (hover != null && hover.contains(":")) s.append("  Последний предмет под курсором: ").append(cut(hover, 200)).append('\n');
        }
        s.append("\nПОСЛЕДНЕЕ, ЧТО ИЗВЕСТНО\n");
        for (int i = 0; i < Zapis.SLOTS.length; i++) if (st.slots[i] != null && !st.slots[i].isEmpty() && !(st.loaded && i == Zapis.S_LOAD))
            s.append("  ").append(Zapis.SLOTS[i]).append(" (").append(st.slotTime[i] == 0 ? "?" : new SimpleDateFormat("HH:mm:ss").format(new Date(st.slotTime[i]))).append("): ").append(st.slots[i]).append('\n');
        if (!stack.isEmpty()) {
            s.append("\nЦЕПОЧКА ВЫЗОВОВ\n");
            for (int i = 0; i < Math.min(60, stack.size()); i++) s.append(cut(stack.get(i), 400)).append('\n');
            if (stack.size() > 60) s.append("... ещё ").append(stack.size() - 60).append(" строк, целиком в файле отчёта\n");
        }
        String[] j = st.journal.split("\n");
        s.append("\nПОСЛЕДНИЕ ЗАПИСИ ЖУРНАЛА\n");
        for (int i = Math.max(0, j.length - 40); i < j.length; i++) s.append(cut(j[i], 500)).append('\n');
        s.append("\nСеанс ").append(id).append('\n');
        return s.toString();
    }

    private static String library(String frame) {
        Matcher m = Pattern.compile("\\[([^+\\]]+)").matcher(frame);
        String lib = m.find() ? m.group(1) : "", l = lib.toLowerCase();
        if (lib.isEmpty()) return "место смотри ниже";
        if (l.startsWith("ig") && l.contains("icd") || l.startsWith("igc") || l.startsWith("igd")) return "видеодрайвер Intel, " + lib;
        if (l.startsWith("nvoglv") || l.startsWith("nvwgf") || l.startsWith("libnvidia")) return "видеодрайвер NVIDIA, " + lib;
        if (l.startsWith("atio") || l.startsWith("atig") || l.startsWith("amd")) return "видеодрайвер AMD, " + lib;
        if (l.contains("openal")) return "звук, " + lib;
        if (l.contains("lwjgl")) return "библиотека окна и графики, " + lib;
        if (l.startsWith("jvm") || l.startsWith("libjvm")) return "сбой внутри Java, " + lib;
        if (l.contains("steam")) return "библиотека Steam, " + lib;
        if (l.contains("discord")) return "библиотека Discord, " + lib;
        return "библиотека " + lib;
    }

    private String modOf(String cls) {
        return classCache.computeIfAbsent(cls, c -> {
            for (int i = c.lastIndexOf('.'); i > 0; i = c.lastIndexOf('.', i - 1)) { String m = packages.get(c.substring(0, i)); if (m != null) return m; if (c.indexOf('.') == i) break; }
            String e = c.replace('.', '/') + ".class";
            for (String d : new String[]{"mods", "mods/1.12.2"}) {
                File[] l = new File(game, d).listFiles();
                if (l != null) for (File f : l) if (f.getName().endsWith(".jar")) try (ZipFile z = new ZipFile(f)) { if (z.getEntry(e) != null) return "файл " + f.getName(); } catch (IOException ignored) {}
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ files

    private List<File> crashReports(boolean live) {
        List<File> r = new ArrayList<>();
        File[] l = new File(game, "crash-reports").listFiles();
        long until = live ? Long.MAX_VALUE : end + 30000;
        if (l != null) for (File f : l) if (f.getName().endsWith(".txt") && f.lastModified() >= start - 2000 && f.lastModified() <= until) r.add(f);
        r.sort(Comparator.comparingLong(File::lastModified));
        return r.size() > 5 ? r.subList(r.size() - 5, r.size()) : r;
    }

    private List<File> hsErr() {
        Map<String, File> r = new LinkedHashMap<>();
        for (String d : new String[]{cwd, game.getPath(), game.getParent(), System.getProperty("java.io.tmpdir")}) {
            if (d == null) continue;
            File f = new File(d, "hs_err_pid" + pid + ".log");
            if (f.isFile() && f.lastModified() >= start) r.put(f.getAbsolutePath(), f);
        }
        return new ArrayList<>(r.values());
    }

    /** The log that holds our session line: the live file, or one already packed by a later start. */
    private File findLog(String name, boolean live) {
        File logs = new File(game, "logs"), direct = new File(logs, name);
        if (hasId(direct)) return direct;
        File[] l = logs.listFiles();
        if (l == null) return null;
        Arrays.sort(l, Comparator.comparingLong(File::lastModified).reversed());
        int tried = 0;
        for (File f : l) {
            String n = f.getName();
            if (!n.endsWith(".log.gz") && !n.matches("debug-\\d+\\.log") || n.startsWith("debug") != name.startsWith("debug") || f.lastModified() < start) continue;
            if (hasId(f)) return f;
            if (++tried > 20) break;
        }
        return live && direct.lastModified() >= start ? direct : null;
    }

    private boolean hasId(File f) {
        if (!f.isFile()) return false;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(open(f), StandardCharsets.ISO_8859_1))) {
            String l;
            for (int i = 0; i < 5000 && (l = r.readLine()) != null; i++) if (l.contains(id)) return true;
        } catch (IOException ignored) {}
        return false;
    }

    private static InputStream open(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        return f.getName().endsWith(".gz") ? new GZIPInputStream(in, 65536) : in;
    }

    private List<File> lagLogs() {
        List<File> r = new ArrayList<>();
        File[] l = new File(dir.getParentFile().getParentFile(), "prosadki").listFiles();
        if (l != null) for (File f : l) if (f.getName().endsWith(".txt") && f.lastModified() >= start && f.lastModified() <= end + 60000) r.add(f);
        return r;
    }

    private void text(ZipOutputStream z, String name, String body) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(("\uFEFF" + clean.text(body).replace("\r", "").replace("\n", "\r\n")).getBytes(StandardCharsets.UTF_8)); // Notepad friendly
        z.closeEntry();
    }

    /** Long files keep their beginning and their end. */
    private void log(ZipOutputStream z, String name, File f, long headMax, long tailMax) throws IOException {
        byte[] first = null, last;
        long size = f.length(), skipped = 0;
        if (f.getName().endsWith(".gz")) {
            File tmp = new File(dir, "raspakovka.tmp");
            try (InputStream in = open(f)) { Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            f = tmp;
            size = f.length();
        }
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            if (size > headMax + tailMax) {
                first = new byte[(int) headMax];
                r.readFully(first);
                skipped = size - headMax - tailMax;
                r.seek(size - tailMax);
                last = new byte[(int) tailMax];
            } else last = new byte[(int) size];
            r.readFully(last);
        }
        z.putNextEntry(new ZipEntry(name));
        if (first != null) {
            lines(z, first);
            z.write(("\n\n=== здесь вырезано " + skipped / 1024 + " КБ из середины, файл слишком большой ===\n\n").getBytes(StandardCharsets.UTF_8));
        }
        lines(z, last);
        z.closeEntry();
    }

    private void lines(OutputStream z, byte[] b) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(b), charset(b)));
        StringBuilder o = new StringBuilder();
        for (String l; (l = r.readLine()) != null; ) {
            o.append(clean.line(l)).append('\n');
            if (o.length() > 65536) { z.write(o.toString().getBytes(StandardCharsets.UTF_8)); o.setLength(0); }
        }
        z.write(o.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Java 8 on a Russian Windows writes logs in cp1251. */
    static java.nio.charset.Charset charset(byte[] b) {
        int good = 0, bad = 0;
        for (int i = 0; i < b.length; i++) {
            if (b[i] >= 0) continue;
            int n = (b[i] & 0xE0) == 0xC0 ? 1 : (b[i] & 0xF0) == 0xE0 ? 2 : (b[i] & 0xF8) == 0xF0 ? 3 : 0;
            boolean ok = n > 0;
            for (int k = 1; k <= n && ok; k++) ok = i + k >= b.length || (b[i + k] & 0xC0) == 0x80;
            if (ok) { good++; i += n; } else bad++;
        }
        return bad > good ? java.nio.charset.Charset.forName("windows-1251") : StandardCharsets.UTF_8;
    }

    private String modList() {
        Map<String, List<String>> byFile = new HashMap<>();
        StringBuilder s = new StringBuilder(), noFile = new StringBuilder();
        String mods = read("mody.tsv");
        for (String l : mods.split("\n")) {
            String[] c = l.split("\t", -1);
            if (c.length < 4) continue;
            String t = c[0] + " v" + c[2] + " (" + c[1] + ")"; // "v" keeps 1.2.3.4 from being taken for an address
            if (c[3].isEmpty()) noFile.append("  ").append(t).append('\n'); else byFile.computeIfAbsent(c[3], k -> new ArrayList<>()).add(t);
        }
        TreeMap<String, String> rows = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        int n = 0;
        for (String l : read("faily.tsv").split("\n")) {
            String[] c = l.split("\t");
            if (c.length < 3) continue;
            File f = new File(game, c[0]);
            String sha = f.length() == Long.parseLong(c[1]) && f.lastModified() == Long.parseLong(c[2]) ? sha1(f) : "файл изменился после вылета";
            rows.put(f.getName(), c[0] + "\t" + c[1] + "\t" + sha + "\t" + String.join("; ", byFile.getOrDefault(f.getName(), Collections.emptyList())));
            if (f.getName().endsWith(".jar")) n++;
        }
        s.append("Файлов .jar: ").append(n).append(mods.isEmpty() ? ". Список загруженных модов ещё не был готов: игра не догрузилась.\n" : "\n").append("файл\tразмер\tSHA-1\tмоды внутри\n\n");
        for (String r : rows.values()) s.append(r).append('\n');
        if (noFile.length() > 0) s.append("\nБез отдельного файла:\n").append(noFile);
        return s.toString();
    }

    private static String sha1(File f) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-1");
            byte[] b = new byte[1 << 16];
            for (int k; (k = in.read(b)) > 0; ) d.update(b, 0, k);
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(String.format("%02x", x));
            return s.toString();
        } catch (Exception e) { return "не прочитан"; }
    }

    private void prune(File home) {
        File[] l = home.listFiles((d, n) -> n.matches("vylet-\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d\\.zip"));
        if (l == null) return;
        Arrays.sort(l, Comparator.comparing(File::getName).reversed());
        for (int i = cfg.keep; i < l.length; i++) l[i].delete();
    }

    // ------------------------------------------------------------------ Windows event log

    /** Windows remembers why a process or the whole machine went down, even when Java could not write anything. */
    private String windowsEvents(boolean live) {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return "";
        StringBuilder out = new StringBuilder(), marks = new StringBuilder();
        try {
            if (live) Thread.sleep(4000); // the error reporter writes a little later
            long back = System.currentTimeMillis() - start;
            String when = " and TimeCreated[timediff(@SystemTime) <= " + back + "]]]";
            for (String block : query("Application", "*[System[(EventID=1000 or EventID=1001 or EventID=1002)" + when)) {
                if (!block.toLowerCase().contains("java")) continue;
                out.append(block).append("\n\n");
                if (marks.length() == 0) marks.append("!в журнале Windows есть запись о сбое java, смотри windows-sobytiya.txt\n");
            }
            for (String block : query("System", "*[System[(EventID=41 or EventID=1001 or EventID=6008 or EventID=4101 or EventID=2004)" + when)) {
                out.append(block).append("\n\n");
                if (block.contains("4101")) marks.append("!видеодрайвер перестал отвечать и был перезапущен (событие 4101)\n");
                if (block.contains("2004")) marks.append("!Windows сообщала о нехватке памяти (событие 2004)\n");
                if (block.contains("6008") || block.contains("Kernel-Power")) marks.append("!компьютер выключился или перезагрузился аварийно\n");
            }
        } catch (Exception e) { return "Журнал Windows прочитать не удалось: " + e; }
        return marks.append(out).toString();
    }

    private static List<String> query(String log, String xpath) throws Exception {
        Process p = new ProcessBuilder("wevtutil", "qe", log, "/q:" + xpath, "/f:text", "/rd:true", "/c:30", "/uni:true").redirectErrorStream(true).start();
        p.getOutputStream().close();
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        Thread t = new Thread(() -> { byte[] x = new byte[8192]; try (InputStream in = p.getInputStream()) { for (int k; (k = in.read(x)) > 0; ) synchronized (b) { b.write(x, 0, k); } } catch (IOException ignored) {} });
        t.setDaemon(true);
        t.start();
        if (!p.waitFor(15, TimeUnit.SECONDS)) p.destroyForcibly();
        t.join(2000);
        byte[] r;
        synchronized (b) { r = b.toByteArray(); }
        int zeros = 0;
        for (int i = 1; i < Math.min(r.length, 400); i += 2) if (r[i] == 0) zeros++;
        String s = new String(r, zeros > 20 ? StandardCharsets.UTF_16LE : java.nio.charset.Charset.forName("IBM866")).replace("\uFEFF", "").replace("\r", "");
        List<String> l = new ArrayList<>();
        for (String x : s.split("(?m)^(?=Event\\[\\d+\\])")) if (x.startsWith("Event[")) l.add(x.trim());
        return l;
    }

    // ------------------------------------------------------------------ small helpers

    private String read(String name) {
        try { return new String(Files.readAllBytes(new File(dir, name).toPath()), StandardCharsets.UTF_8); } catch (IOException e) { return ""; }
    }

    private static String head(File f, long max) {
        try (InputStream in = open(f)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int k; o.size() < max && (k = in.read(b)) > 0; ) o.write(b, 0, k);
            byte[] r = o.toByteArray();
            return new String(r, charset(r));
        } catch (IOException e) { return ""; }
    }

    private static String tail(File f, int max) {
        try {
            if (f.getName().endsWith(".gz")) { String s = head(f, 64 * MB); return s.substring(Math.max(0, s.length() - max)); }
            try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
                byte[] b = new byte[(int) Math.min(max, r.length())];
                r.seek(r.length() - b.length);
                r.readFully(b);
                return new String(b, charset(b));
            }
        } catch (IOException e) { return ""; }
    }

    private static String after(List<String> l, String key) {
        for (int i = 0; i + 1 < l.size(); i++) if (l.get(i).startsWith(key)) return l.get(i + 1);
        return "";
    }

    private static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }

    private static String span(long ms) {
        long s = ms / 1000;
        return (s >= 3600 ? s / 3600 + " ч " : "") + (s >= 60 ? s / 60 % 60 + " мин " : "") + s % 60 + " с";
    }
}
