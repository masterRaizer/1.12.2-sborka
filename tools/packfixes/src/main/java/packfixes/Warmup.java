package packfixes;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraftforge.fml.common.Loader;

/** The first tick of a server: work that mods put off until their first use, which would otherwise stop the game. */
public final class Warmup {
    public static void run() {
        if (!Stalls.warmUp) return;
        RecipeCache.prepare();
        if (!Loader.isModLoaded("lootr")) return;
        try {
            // makes one block entity of every block to find out which ones are chests with loot
            Class.forName("noobanidus.mods.lootr.config.ConfigManager").getMethod("replacement", IBlockState.class)
                    .invoke(null, Blocks.AIR.getDefaultState());
        } catch (ReflectiveOperationException | LinkageError e) {
            org.apache.logging.log4j.LogManager.getLogger("packfixes").warn("Could not prepare Lootr in advance", e);
        }
    }

    private Warmup() {}
}
