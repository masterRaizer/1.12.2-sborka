package chestplus.mixin;

import chestplus.Packing;
import com.cleanroommc.retrosophisticatedbackpacks.inventory.BackpackItemStackHandler;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A chest with contents does not go into a backpack. */
@Mixin(value = BackpackItemStackHandler.class, remap = false)
public abstract class BackpackItemStackHandlerMixin {
    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true)
    private void cp$valid(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Packing.isPacked(stack)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void cp$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (Packing.isPacked(stack)) {
            cir.setReturnValue(stack);
        }
    }
}
