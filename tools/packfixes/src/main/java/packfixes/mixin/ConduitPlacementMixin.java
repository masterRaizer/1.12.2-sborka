package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import packfixes.LogFixes;

/**
 * Ender IO places a conduit without telling the clients about the new block and then sends the conduit's contents. The
 * contents came first, to a block the client did not have yet ("invalid update packet for null tile entity"), and were
 * thrown away. Flag 2 sends the block at once.
 */
@Mixin(targets = "crazypants.enderio.conduits.conduit.AbstractItemConduit", remap = false)
public class ConduitPlacementMixin {

    @ModifyArg(method = "func_180614_a", index = 2, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;"
            + "func_180501_a(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"))
    private int packfixes$tellClients(int flags) {
        return LogFixes.conduitPlacement ? flags | 2 : flags;
    }
}
