package chestplus;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Contents of chests that are items right now: one file per chest in world/chestplus. A file is written before the
 * block is gone and leaves the folder only after the world with the placed chest was saved twice, so a crash in
 * between never leaves an item without its contents. Used files stay in world/chestplus/used for two weeks.
 */
public final class Vault {
    private static final long KEEP_USED_MS = 14L * 24 * 3600 * 1000;
    /** Placed ids and how many saves of the main world have to pass before their file is put away. */
    private static final Map<String, Integer> PLACED = new HashMap<>();

    private Vault() {}

    private static File dir;

    /** Remembered, because the main world is already unloaded when the last files are put away. */
    private static File dir() {
        File root = DimensionManager.getCurrentSaveRootDirectory();
        if (root != null) {
            dir = new File(root, "chestplus");
        }
        return dir;
    }

    /** The id comes from an item tag, which a creative client can fake: accept nothing but a UUID. */
    private static File file(File dir, String id) {
        return new File(dir, UUID.fromString(id) + ".dat");
    }

    public static String put(NBTTagCompound data) throws IOException {
        File dir = dir();
        Files.createDirectories(dir.toPath());
        String id = UUID.randomUUID().toString();
        File tmp = new File(dir, id + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            CompressedStreamTools.writeCompressed(data, out);
        }
        Files.move(tmp.toPath(), file(dir, id).toPath(), StandardCopyOption.REPLACE_EXISTING);
        return id;
    }

    /** @return null when the contents were already placed or the file is missing */
    public static NBTTagCompound read(String id) {
        try {
            File file = file(dir(), id);
            if (PLACED.containsKey(id) || !file.isFile()) {
                return null;
            }
            try (InputStream in = new FileInputStream(file)) {
                return CompressedStreamTools.readCompressed(in);
            }
        } catch (IOException | IllegalArgumentException e) {
            ChestPlus.LOG.error("Cannot read chest contents " + id, e);
            return null;
        }
    }

    public static void placed(String id) {
        PLACED.put(id, 2);
    }

    /** The placement was cancelled: the item is valid again. */
    public static void unplaced(String id) {
        PLACED.remove(id);
    }

    private static void putAway(String id) {
        try {
            File used = new File(dir(), "used");
            Files.createDirectories(used.toPath());
            File from = file(dir(), id), to = file(used, id);
            if (from.isFile()) {
                Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
                to.setLastModified(System.currentTimeMillis());
            }
        } catch (IOException e) {
            ChestPlus.LOG.error("Cannot put away chest contents " + id, e);
        }
    }

    static void serverStarted() {
        dir = null;
        PLACED.clear();
        File[] old = new File(dir(), "used").listFiles((d, name) -> name.endsWith(".dat"));
        if (old != null) {
            for (File f : old) {
                if (System.currentTimeMillis() - f.lastModified() > KEEP_USED_MS && !f.delete()) {
                    ChestPlus.LOG.warn("Cannot delete {}", f);
                }
            }
        }
    }

    /** Everything is saved by now. */
    static void serverStopped() {
        if (dir != null) {
            PLACED.keySet().forEach(Vault::putAway);
        }
        PLACED.clear();
    }

    public static final class Events {
        @SubscribeEvent
        public void onSave(WorldEvent.Save e) {
            if (e.getWorld().provider.getDimension() != 0 || PLACED.isEmpty()) {
                return;
            }
            for (Iterator<Map.Entry<String, Integer>> it = PLACED.entrySet().iterator(); it.hasNext();) {
                Map.Entry<String, Integer> one = it.next();
                if (one.getValue() > 0) {
                    one.setValue(one.getValue() - 1);
                } else {
                    putAway(one.getKey());
                    it.remove();
                }
            }
        }

        /** A dropped chest with contents never despawns and cannot be burnt or blown up. */
        @SubscribeEvent
        public void onJoin(EntityJoinWorldEvent e) {
            if (!e.getWorld().isRemote && e.getEntity() instanceof EntityItem) {
                EntityItem item = (EntityItem) e.getEntity();
                if (Packing.isPacked(item.getItem())) {
                    // setNoDespawn only adds five minutes; this age is the one that never grows
                    NBTTagCompound tag = new NBTTagCompound();
                    item.writeEntityToNBT(tag);
                    tag.setShort("Age", Short.MIN_VALUE);
                    item.readEntityFromNBT(tag);
                    item.setEntityInvulnerable(true);
                }
            }
        }
    }
}
