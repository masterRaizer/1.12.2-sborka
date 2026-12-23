package backpackplus.mixin;

import backpackplus.Bags;
import backpackplus.BigMatrixHandler;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.ModularUpgradeSlot;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModularUpgradeSlot.class, remap = false)
public abstract class ModularUpgradeSlotMixin {
    @Inject(method = {"canTakeStack", "func_82869_a"}, at = @At("HEAD"), cancellable = true)
    private void bp$keepFullGrid(EntityPlayer player, CallbackInfoReturnable<Boolean> cir) {
        UpgradeWrapper<?> upgrade = Bags.upgrade(((ModularSlot) (Object) this).getStack());
        if (upgrade instanceof CraftingUpgradeWrapper) {
            Object matrix = ((CraftingUpgradeWrapper) upgrade).getCraftMatrix();
            if (matrix instanceof BigMatrixHandler && ((BigMatrixHandler) matrix).hasOversized()) {
                cir.setReturnValue(false);
            }
        }
    }
}
