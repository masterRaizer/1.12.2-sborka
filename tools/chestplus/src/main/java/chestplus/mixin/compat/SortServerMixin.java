package chestplus.mixin.compat;

import chestplus.BigLogic;
import chestplus.IBigContainer;
import chestplus.Restock;
import chestsort.MsgSort;
import chestsort.SortServer;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SortServer.class, remap = false)
public abstract class SortServerMixin {
    @Inject(method = "sort", at = @At("HEAD"), cancellable = true)
    private static void cp$sort(EntityPlayerMP player, int window, int target, int[] ranks, CallbackInfoReturnable<Boolean> cir) {
        if (target != MsgSort.TARGET_PLAYER && player.openContainer instanceof IBigContainer && player.openContainer.windowId == window) {
            BigLogic logic = ((IBigContainer) player.openContainer).cpLogic();
            if (logic != null) {
                cir.setReturnValue(player.inventory.getItemStack().isEmpty() && Restock.sort(logic, player, ranks));
            }
        }
    }
}
