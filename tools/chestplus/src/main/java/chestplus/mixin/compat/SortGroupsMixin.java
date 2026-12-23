package chestplus.mixin.compat;

import chestplus.BigSlot;
import chestsort.SortGroups;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SortGroups.class, remap = false)
public abstract class SortGroupsMixin {
    @Inject(method = "plainSlot", at = @At("HEAD"), cancellable = true)
    private static void cp$bigSlot(Slot slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot instanceof BigSlot) {
            cir.setReturnValue(true);
        }
    }
}
