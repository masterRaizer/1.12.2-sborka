package chestplus.mixin;

import chestplus.BigSlot;
import chestplus.IBigStore;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IronChestType.class, remap = false)
public abstract class IronChestTypeMixin {
    @Inject(method = "makeSlot", at = @At("HEAD"), cancellable = true)
    private void cp$bigSlot(IInventory chest, int index, int x, int y, CallbackInfoReturnable<Slot> cir) {
        if (chest instanceof IBigStore && ((IBigStore) chest).cpUpgrades().getSizeInventory() > 0) {
            cir.setReturnValue(new BigSlot((IBigStore) chest, index, x, y));
        }
    }
}
