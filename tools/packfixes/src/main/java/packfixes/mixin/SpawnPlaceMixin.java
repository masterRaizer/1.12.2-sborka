package packfixes.mixin;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Stalls;

/** A group of mobs spreads a few blocks from its first place. No mob is placed (and no chunk loaded for it) outside the loaded area. */
@Mixin(value = WorldEntitySpawner.class, remap = false)
public abstract class SpawnPlaceMixin {

    @Inject(method = "func_180267_a", at = @At("HEAD"), cancellable = true)
    private static void packfixes$loadedOnly(EntityLiving.SpawnPlacementType type, World world, BlockPos pos,
                                             CallbackInfoReturnable<Boolean> result) {
        if (Stalls.spawnsLoadedChunks && !world.isRemote && !world.isBlockLoaded(pos)) result.setReturnValue(false);
    }
}
