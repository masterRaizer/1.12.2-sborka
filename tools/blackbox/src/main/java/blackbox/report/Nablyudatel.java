package blackbox.report;

import blackbox.core.Nastroyki;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Separate small process. Waits for the game to die, then packs the report. */
public final class Nablyudatel {
    private static final Chistka clean = new Chistka();

    public static void main(String[] a) throws Exception {
        File game = new File(a[0]), session = new File(a[1]);
        Nastroyki cfg = Nastroyki.load(game);
        RandomAccessFile raf = new RandomAccessFile(new File(session, "nablyudatel.lock"), "rw");
        FileLock mine = raf.getChannel().tryLock();
        if (mine == null) return;
        Thread old = new Thread(() -> {
            try { Thread.sleep(Long.getLong("blackbox.oldDelay", 60000L)); } catch (InterruptedException e) { return; }
            oldSessions(game, session, cfg);
        }, "old");
        old.setDaemon(true);
        old.start();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII))) {
            for (String l; (l = in.readLine()) != null; ) { // ends when the game process is gone
                if (l.length() < 3) continue;
                String v = new String(Base64.getDecoder().decode(l.substring(2)), StandardCharsets.UTF_8);
                if (l.charAt(0) == 'T') clean.token(v); else clean.address(v);
            }
        } catch (IOException ignored) {}
        for (int i = 0; i < 40 && !free(new File(session, "igra.lock")); i++) Thread.sleep(500);
        System.out.println("игра закрыта");
        clean.addressesFrom(game);
        Sborshik s = new Sborshik(game, session, clean, cfg);
        File zip = s.collect(true);
        System.out.println(zip == null ? "вылета не было" : "готово: " + zip.getName());
        if (zip != null && cfg.openFolder && s.alarming) open(zip);
        oldSessions(game, session, cfg); // the game may have closed before the timer, or while an old report was being packed
        raf.close();
        wipe(session);
    }

    private static boolean free(File lock) {
        if (!lock.isFile()) return true;
        try (RandomAccessFile r = new RandomAccessFile(lock, "rw"); FileLock l = r.getChannel().tryLock()) { return l != null; } catch (Exception e) { return false; }
    }

    /** Sessions whose watcher was killed together with the game, for example by a power cut. */
    private static synchronized void oldSessions(File game, File current, Nastroyki cfg) {
        File[] all = current.getParentFile().listFiles();
        if (all == null) return;
        for (File d : all) {
            if (!d.isDirectory() || d.getName().equals(current.getName()) || !d.getName().matches("\\d{8}-\\d{6}-\\d+")) continue;
            try {
                if (!free(new File(d, "igra.lock")) || !free(new File(d, "nablyudatel.lock"))) continue;
                if (new File(d, "sostoyanie.bin").isFile()) {
                    Chistka c = new Chistka();
                    c.addressesFrom(game);
                    File z = new Sborshik(game, d, c, cfg).collect(false);
                    System.out.println("прошлый сеанс " + d.getName() + ": " + (z == null ? "вылета не было" : z.getName()));
                }
                wipe(d);
            } catch (Throwable t) { System.out.println("прошлый сеанс " + d.getName() + ": " + t); }
        }
    }

    /** Only files this mod creates; our own running jar stays locked on Windows and goes away next time. */
    private static void wipe(File d) {
        File[] l = d.listFiles();
        if (l != null) for (File f : l) if (f.isFile()) f.delete();
        d.delete();
    }

    private static void open(File zip) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) new ProcessBuilder("explorer.exe", "/select," + zip.getPath()).start();
            else if (os.contains("mac")) new ProcessBuilder("open", "-R", zip.getPath()).start();
            else new ProcessBuilder("xdg-open", zip.getParent()).start();
        } catch (IOException e) { System.out.println("папка не открылась: " + e); }
    }
}
