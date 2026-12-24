package packfixes;

import java.io.File;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.util.math.ChunkPos;
import net.minecraftforge.common.config.Configuration;

/** Switches for the fixes of short server freezes, config/packfixes-stalls.cfg. */
public final class Stalls {
    private static final Configuration CFG = new Configuration(new File(Launch.minecraftHome, "config/packfixes-stalls.cfg"));

    public static final boolean recipeIndex = flag("craftingRecipeIndex",
            "Client and server: look only at the recipes that use an item lying in the grid. Vanilla walks through all recipes "
                    + "(17 thousand) for every item put into a crafting grid. The recipe found is the same.");
    public static final boolean rootsLoadedChunks = flag("quarkRootsOnlyLoadedChunks",
            "Server: cave roots of Quark at the edge of the loaded area do not load or generate the neighbouring chunk to grow there.");
    public static final boolean pathsLoadedChunks = flag("mobPathsOnlyLoadedChunks",
            "Server: a mob looking for its way does not load or generate chunks around it, it sees air there.");
    public static final boolean relightLoadedChunks = flag("lightChecksOnlyLoadedChunks",
            "Client and server: the light check of a new chunk does not load or generate the chunk behind its edge. That chunk "
                    + "checks the same edge itself when it is loaded.");
    public static final boolean spawnsLoadedChunks = flag("mobSpawnsOnlyLoadedChunks",
            "Server: natural spawning does not load chunks at the edge of the loaded area to put a mob there.");
    public static final boolean dragonChunksGradually = flag("dragonFightChunksGradually",
            "Server: the 289 chunks of the main island of the End are loaded over several ticks when the dragon fight looks for "
                    + "the dragon, and not all in one tick.");
    public static final boolean chunkArrivalGradual = flag("loadedChunksGradually",
            "Server: chunks read from the disk are put into the world for at most 10 milliseconds a tick, the rest in the next "
                    + "ticks. Before, all chunks in sight came in one tick after a teleport.");
    public static final boolean chunkUnloadGradual = flag("unloadedChunksGradually",
            "Server: chunks that are left are saved and unloaded for at most 10 milliseconds a tick, the rest in the next ticks. "
                    + "Before, the whole place a player had left was saved in one tick after a teleport.");
    public static final boolean mineshaftDice = flag("mineshaftDiceFirst",
            "Server: Better Mineshafts looks at the biomes of 289 chunks for every loaded chunk. Roll the dice for a mineshaft "
                    + "before that. The mineshafts stay where they are.");
    public static final boolean asyncAutosave = flag("autosaveFilesInBackground",
            "Server: the autosave every 45 seconds packs and writes player files and level.dat in a separate thread. "
                    + "/save-all, leaving the game and stopping the server write at once, as before.");
    public static final boolean smoothAutosave = flag("autosaveChunksGradually",
            "Server: the autosave every 45 seconds saves the chunks over the next ticks, a few milliseconds each, and not all "
                    + "in one tick. /save-all, leaving chunks and stopping the server save at once, as before.");

    public static final boolean classNames = flag("radEnchantsClassNames",
            "Server: RadEnchants goes through the names of all parent classes of every carried item, eight times a second. "
                    + "Collect the names once per class.");
    public static final boolean meltingCache = flag("smelteryRecipeCache",
            "Client and server: remember which melting recipe of Tinkers' Construct belongs to an item.");
    public static final boolean warmUp = flag("warmUpAtStart",
            "Server: things that mods prepare at their first use (the chest list of Lootr takes seconds) are prepared at the "
                    + "start of the server, not while someone plays.");

    static {
        if (CFG.hasChanged()) CFG.save();
    }

    /** Loads chunks around 0 0 until the time of this tick is over; true if all of them are loaded. */
    public static boolean loadSome(WorldServer world, int radius) {
        long end = System.nanoTime() + 8000000L;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) != null) continue;
                if (System.nanoTime() > end) return false;
                world.getChunk(x, z);
            }
        }
        return true;
    }

    private static boolean flag(String name, String comment) {
        return CFG.getBoolean(name, "stalls", true, comment);
    }

    /** True while a path is being prepared (server thread only). */
    public static boolean findingPath;

    /** One chunk of air per world. It is never put into the world, nobody writes to it. */
    private static final java.util.Map<World, Chunk> AIR = new java.util.WeakHashMap<>();

    /** The chunk if it is loaded, else air. Server thread only. */
    public static Chunk loadedOrEmpty(World world, int x, int z) {
        if (!(world instanceof WorldServer)) return world.getChunk(x, z);
        Chunk chunk = ((WorldServer) world).getChunkProvider().loadedChunks.get(ChunkPos.asLong(x, z));
        return chunk != null ? chunk : air(world);
    }

    private static Chunk air(World world) {
        Chunk air = AIR.get(world);
        // a chunk knows its world, so the old one is dropped by hand when the world is gone
        if (air == null) {
            AIR.keySet().removeIf(old -> net.minecraftforge.common.DimensionManager.getWorld(old.provider.getDimension()) != old);
            AIR.put(world, air = new Chunk(world, 0, 0));
        }
        return air;
    }

    private Stalls() {}
}
