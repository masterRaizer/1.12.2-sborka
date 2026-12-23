package chestplus.mixin;

import cpw.mods.ironchest.common.tileentity.chest.TileEntityCrystalChest;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The items shown inside are sent with a byte count. */
@Mixin(value = TileEntityCrystalChest.class, remap = false)
public abstract class TileEntityCrystalChestMixin {
    @Inject(method = "buildItemStackDataList", at = @At("RETURN"))
    private void cp$smallCounts(CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        NonNullList<ItemStack> list = cir.getReturnValue();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getCount() > 64) {
                ItemStack shown = list.get(i).copy();
                shown.setCount(64);
                list.set(i, shown);
            }
        }
    }
}
