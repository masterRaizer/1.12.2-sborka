package chestplus.mixin;

import chestplus.Cells;
import chestplus.IBigStore;
import cpw.mods.ironchest.common.lib.ICChestInventoryHandler;
import cpw.mods.ironchest.common.tileentity.chest.TileEntityIronChest;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ICChestInventoryHandler.class, remap = false)
public abstract class ICChestInventoryHandlerMixin {
    @Shadow TileEntityIronChest inv;

    /** Chests without upgrades keep their own code. */
    @Unique
    private boolean cp$big() {
        return ((IBigStore) this.inv).cpUpgrades().multiplier() > 1 || ((IBigStore) this.inv).cpPacked();
    }

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void cp$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (this.cp$big()) {
            cir.setReturnValue(Cells.insert((IBigStore) this.inv, slot, stack, simulate));
        }
    }

    @Inject(method = "extractItem", at = @At("HEAD"), cancellable = true)
    private void cp$extract(int slot, int amount, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (this.cp$big()) {
            cir.setReturnValue(Cells.extract((IBigStore) this.inv, slot, amount, simulate));
        }
    }

    @Inject(method = "getSlotLimit", at = @At("HEAD"), cancellable = true)
    private void cp$limit(int slot, CallbackInfoReturnable<Integer> cir) {
        if (this.cp$big()) {
            cir.setReturnValue(Cells.slotLimit((IBigStore) this.inv));
        }
    }
}
