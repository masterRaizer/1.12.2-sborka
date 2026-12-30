package packfixes.mixin;

import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.world.ChunkCache;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.Stalls;

/** Tells PathChunksMixin that the piece of the world is for a path. The methods are getPathToPos and getPathToEntityLiving. */
@Mixin(value = PathNavigate.class, remap = false)
public abstract class PathNavigateMixin {

    @Redirect(method = {"func_179680_a", "func_75494_a"}, at = @At(value = "NEW", target = "net/minecraft/world/ChunkCache"))
    private ChunkCache packfixes$loadedOnly(World world, BlockPos from, BlockPos to, int sub) {
        Stalls.findingPath = Stalls.pathsLoadedChunks && !world.isRemote;
        try {
            return new ChunkCache(world, from, to, sub);
        } finally {
            Stalls.findingPath = false;
        }
    }
}
