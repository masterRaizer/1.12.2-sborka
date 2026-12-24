package packfixes.mixin;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.Stalls;

/** Cave roots of Quark look two blocks sideways when they grow. They wait if the chunk there is not loaded. */
@Mixin(targets = "vazkii.quark.world.block.BlockRoots", remap = false)
public abstract class QuarkRootsMixin {

    @Inject(method = "func_176474_b", at = @At("HEAD"), cancellable = true)
    private void packfixes$loadedOnly(World world, Random rand, BlockPos pos, IBlockState state, CallbackInfo ci) {
        if (Stalls.rootsLoadedChunks && !world.isAreaLoaded(pos, 3)) ci.cancel();
    }
}
