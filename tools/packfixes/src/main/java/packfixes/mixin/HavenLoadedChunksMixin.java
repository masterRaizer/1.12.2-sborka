package packfixes.mixin;

import com.vanyabaou.radenchants.Events.EventHandler;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.PerfFixes;

/**
 * The Haven enchantment looks for its wearers in the chunks around every monster about to spawn, and so loads or even
 * generates the chunks nobody has loaded. There are no players in those; look in the loaded ones only.
 */
@Mixin(value = EventHandler.class, remap = false)
public abstract class HavenLoadedChunksMixin {

    @Unique private static final ClassInheritanceMultiMap<?>[] PACKFIXES$NOBODY = new ClassInheritanceMultiMap<?>[0];

    @Redirect(method = "onEntitySpawning", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/WorldServer;func_72964_e(II)Lnet/minecraft/world/chunk/Chunk;"))
    private static Chunk packfixes$loadedChunk(WorldServer world, int x, int z) {
        if (!PerfFixes.havenLoadedChunks) return world.getChunkFromChunkCoords(x, z);
        PerfFixes.working("havenLoadedChunks");
        return world.getChunkProvider().getLoadedChunk(x, z);
    }

    @Redirect(method = "onEntitySpawning", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/chunk/Chunk;func_177429_s()[Lnet/minecraft/util/ClassInheritanceMultiMap;"))
    private static ClassInheritanceMultiMap<?>[] packfixes$entities(Chunk chunk) {
        return chunk == null ? PACKFIXES$NOBODY : chunk.getEntityLists();
    }
}
