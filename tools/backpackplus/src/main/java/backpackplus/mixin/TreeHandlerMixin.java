package backpackplus.mixin;

import backpackplus.TreeDrops;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import treechopper.common.handler.TreeHandler;

@Mixin(value = TreeHandler.class, remap = false)
public abstract class TreeHandlerMixin {
    @Inject(method = "DestroyTree", at = @At("HEAD"))
    private void bp$begin(World world, EntityPlayer player, CallbackInfo ci) {
        if (!world.isRemote) {
            TreeDrops.begin(player);
        }
    }

    @Inject(method = "DestroyTree", at = @At("RETURN"))
    private void bp$end(World world, EntityPlayer player, CallbackInfo ci) {
        if (!world.isRemote) {
            TreeDrops.end();
        }
    }
}
