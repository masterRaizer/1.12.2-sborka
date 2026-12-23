package chestplus.mixin.compat;

import chestplus.BigLogic;
import chestplus.BigSlot;
import chestplus.IBigContainer;
import chestplus.Restock;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The original cuts the contents into normal stacks and drops silently what does not fit into the chest any more. */
@Mixin(targets = "cpw.mods.inventorysorter.SortingHandler", remap = false)
public abstract class MiddleClickSortMixin {
    @Inject(method = "accept(Lcpw/mods/inventorysorter/ContainerContext;)V", at = @At("HEAD"), cancellable = true)
    private void cp$sort(@Coerce Object context, CallbackInfo ci) {
        ContainerContextAccessor click = (ContainerContextAccessor) context;
        if (click != null && click.cp$slot() instanceof BigSlot) {
            EntityPlayerMP player = click.cp$player();
            BigLogic logic = player.openContainer instanceof IBigContainer ? ((IBigContainer) player.openContainer).cpLogic() : null;
            if (logic != null) {
                Restock.sort(logic, player, null);
            }
            ci.cancel();
        }
    }
}
