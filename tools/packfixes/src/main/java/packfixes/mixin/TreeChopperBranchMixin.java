package packfixes.mixin;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.TreeLuck;
import treechopper.proxy.CommonProxy;

/** Dynamic Trees fell their trees themselves; when TreeChopper breaks the branches first, no logs drop. */
@Mixin(value = CommonProxy.class, remap = false)
public abstract class TreeChopperBranchMixin {

    @Inject(method = "CheckWoodenBlock", at = @At("HEAD"), cancellable = true)
    private void packfixes$leaveDynamicTrees(World world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (TreeLuck.dynamicTreesFellThemselves && TreeLuck.isDynamicBranch(world.getBlockState(pos).getBlock())) {
            cir.setReturnValue(false);
        }
    }
}
