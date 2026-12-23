package blackbox.core;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * File format shared by the game (writer) and the watcher process (reader).
 * Both files are memory mapped: a write is a plain memory copy, and the pages reach the disk
 * even when the process is killed a nanosecond later.
 */
public final class Zapis {
    private Zapis() {}

    /** What the game was doing in the current frame. */
    public static final String[] PHASES = {"запуск", "между кадрами", "такт клиента", "рисует кадр", "рисует экран (GUI)",
            "собирает подсказку предмета", "рисует подсказку предмета", "рисует мир", "загрузка модов"};
    public static final int P_START = 0, P_IDLE = 1, P_TICK = 2, P_FRAME = 3, P_SCREEN = 4, P_TIP_BUILD = 5, P_TIP_DRAW = 6, P_WORLD = 7, P_LOAD = 8;

    /** Text slots with the latest known value of something. */
    public static final String[] SLOTS = {"Открытый экран", "Под курсором", "Рецепт под курсором", "Мир", "Игрок", "Загрузка",
            "Производительность", "Последнее действие", "Последняя подсказка", "Предмет в руке", "Прицел на"};
    public static final int S_SCREEN = 0, S_HOVER = 1, S_RECIPE = 2, S_WORLD = 3, S_PLAYER = 4, S_LOAD = 5, S_PERF = 6, S_ACTION = 7, S_TIP = 8, S_HAND = 9, S_LOOK = 10;

    public static final int EXIT_NONE = 0, EXIT_CLEAN = 1, EXIT_BY_CODE = 2, EXIT_OUTSIDE = 3;

    private static final int H_TICK = 0, H_FRAME = 8, H_ALIVE = 16, H_EXIT = 24, H_PHASE = 28, H_LOADED = 32, H_OOM = 36, H_JOURNAL = 40;
    private static final int SLOT_BASE = 1024, SLOT_SIZE = 3072;
    public static final int STATE_SIZE = SLOT_BASE + SLOT_SIZE * 11;
    public static final int JOURNAL_SIZE = 3 * 1024 * 1024;

    private static MappedByteBuffer map(File f, int size) throws Exception {
        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
            byte[] zero = new byte[64 * 1024]; // real blocks, so a full disk fails here and not inside the game
            for (int i = 0; i < size; i += zero.length) r.write(zero, 0, Math.min(zero.length, size - i));
            r.seek(0);
            return r.getChannel().map(FileChannel.MapMode.READ_WRITE, 0, size);
        }
    }

    public static final class Writer {
        private final MappedByteBuffer state, journal;
        private final SimpleDateFormat time = new SimpleDateFormat("HH:mm:ss.SSS");
        private long written;

        public Writer(File dir) throws Exception {
            state = map(new File(dir, "sostoyanie.bin"), STATE_SIZE);
            journal = map(new File(dir, "zhurnal.bin"), JOURNAL_SIZE);
        }

        public void tick(long now) { state.putLong(H_TICK, now); }
        public void frame(long now) { state.putLong(H_FRAME, now); }
        public void alive(long now) { state.putLong(H_ALIVE, now); }
        public void exit(int kind) { state.putInt(H_EXIT, kind); }
        public void phase(int p) { state.putInt(H_PHASE, p); }
        public int phase() { return state.getInt(H_PHASE); }
        public void loaded() { state.putInt(H_LOADED, 1); }
        public void oom() { state.putInt(H_OOM, 1); }

        public synchronized void slot(int i, String text) {
            byte[] b = cut(text, SLOT_SIZE - 16);
            ByteBuffer d = state.duplicate();
            int at = SLOT_BASE + i * SLOT_SIZE;
            d.putLong(at, System.currentTimeMillis());
            d.putInt(at + 8, b.length);
            d.position(at + 12);
            d.put(b);
        }

        public synchronized void line(String text) {
            byte[] b = (time.format(new Date()) + "  " + text.replace('\n', ' ').replace('\r', ' ') + "\n").getBytes(StandardCharsets.UTF_8);
            int at = (int) (written % JOURNAL_SIZE), first = Math.min(b.length, JOURNAL_SIZE - at);
            ByteBuffer d = journal.duplicate();
            d.position(at);
            d.put(b, 0, first);
            if (first < b.length) { d.position(0); d.put(b, first, b.length - first); }
            written += b.length;
            state.putLong(H_JOURNAL, written);
        }
    }

    static byte[] cut(String s, int max) {
        if (s == null) s = "";
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        if (b.length <= max) return b;
        int n = max;
        while (n > 0 && (b[n] & 0xC0) == 0x80) n--;
        return java.util.Arrays.copyOf(b, n);
    }

    /** Snapshot read by the watcher after the game is gone. */
    public static final class Reader {
        public long tick, frame, alive;
        public int exit, phase;
        public boolean loaded, oom;
        public final String[] slots = new String[SLOTS.length];
        public final long[] slotTime = new long[SLOTS.length];
        public String journal = "";

        public Reader(File dir) throws Exception {
            byte[] all = java.nio.file.Files.readAllBytes(new File(dir, "sostoyanie.bin").toPath());
            if (all.length < STATE_SIZE) return;
            ByteBuffer s = ByteBuffer.wrap(all);
            tick = s.getLong(H_TICK); frame = s.getLong(H_FRAME); alive = s.getLong(H_ALIVE);
            exit = s.getInt(H_EXIT); phase = s.getInt(H_PHASE); loaded = s.getInt(H_LOADED) == 1; oom = s.getInt(H_OOM) == 1;
            for (int i = 0; i < SLOTS.length; i++) {
                int at = SLOT_BASE + i * SLOT_SIZE, len = s.getInt(at + 8);
                slotTime[i] = s.getLong(at);
                slots[i] = len <= 0 || len > SLOT_SIZE - 12 ? "" : new String(all, at + 12, len, StandardCharsets.UTF_8);
            }
            long w = s.getLong(H_JOURNAL);
            byte[] j = java.nio.file.Files.readAllBytes(new File(dir, "zhurnal.bin").toPath());
            if (w <= j.length) journal = new String(j, 0, (int) w, StandardCharsets.UTF_8);
            else {
                int at = (int) (w % j.length);
                byte[] o = new byte[j.length];
                System.arraycopy(j, at, o, 0, j.length - at);
                System.arraycopy(j, 0, o, j.length - at, at);
                String t = new String(o, StandardCharsets.UTF_8);
                journal = t.substring(t.indexOf('\n') + 1);
            }
        }
    }
}
