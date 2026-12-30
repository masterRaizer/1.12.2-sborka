package packfixes.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.Stalls;

/**
 * enqueueRelightChecks looks for lamps next to every air block of a chunk, also across the edge, and generates the neighbour
 * for that. There is nothing to relight in a chunk that is not there, and it checks its own edges once it is loaded.
 */
@Mixin(value = Chunk.class, remap = false)
public abstract class RelightChecksMixin {

    @Redirect(method = "func_76594_o", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_180495_p(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState packfixes$loadedOnly(World world, BlockPos pos) {
        return !Stalls.relightLoadedChunks || world.isBlockLoaded(pos) ? world.getBlockState(pos) : Blocks.AIR.getDefaultState();
    }
}
