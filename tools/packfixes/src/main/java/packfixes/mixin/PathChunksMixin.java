package packfixes.mixin;

import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.Stalls;

/** The piece of the world a mob looks for its way in: chunks that are not loaded stay so. */
@Mixin(value = ChunkCache.class, remap = false)
public abstract class PathChunksMixin {

    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;func_72964_e(II)Lnet/minecraft/world/chunk/Chunk;"))
    private Chunk packfixes$loadedOnly(World world, int x, int z) {
        return Stalls.findingPath ? Stalls.loadedOrEmpty(world, x, z) : world.getChunk(x, z);
    }
}
