package packfixes;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

/** The autosave of the server tick, without its freeze. Everything that is not the autosave writes at once. */
public final class Autosave {
    /** Milliseconds of a tick that may go into saving chunks. */
    public static final long CHUNK_NANOS = 4_000_000L;

    /** True only inside the autosave of the server tick (server thread only). */
    public static boolean running;

    private static final ThreadPoolExecutor WRITER = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
            task -> new Thread(task, "packfixes autosave")); // not a daemon: Java waits for the last file
    private static volatile Future<?> last;

    static {
        WRITER.allowCoreThreadTimeOut(true);
    }

    /** Replaces a file once the new one is written completely. */
    public interface Replace {
        void run(File written) throws Exception;
    }

    public static void write(NBTTagCompound tag, File file, Replace replace) {
        last = WRITER.submit(() -> {
            try {
                CompressedStreamTools.writeCompressed(tag, new FileOutputStream(file));
                replace.run(file);
            } catch (Exception e) {
                PackFixes.LOG.error("Autosave of {} failed", file, e);
            }
        });
    }

    /** Waits until everything handed over is on the disk. */
    public static void flush() {
        Future<?> task = last;
        if (task == null) return;
        try {
            task.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            PackFixes.LOG.error("Autosave failed", e);
        }
        last = null;
    }

    /**
     * A copy that later changes in the game do not touch. The big part under the given key is made anew for every save
     * and has no owner in the game, so it is not copied.
     */
    public static NBTTagCompound detach(NBTTagCompound tag, String fresh) {
        if (!tag.hasKey(fresh)) return tag.copy();
        net.minecraft.nbt.NBTBase big = tag.getTag(fresh);
        tag.removeTag(fresh);
        NBTTagCompound copy = tag.copy();
        tag.setTag(fresh, big);
        copy.setTag(fresh, big);
        return copy;
    }

    /** World with chunks waiting for the autosave. */
    public interface Chunks {
        void packfixes$saveSome(long until);
    }

    private Autosave() {}
}
