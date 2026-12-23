package backpackplus.mixin;

import backpackplus.Supply;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import nl.requios.effortlessbuilding.helper.InventoryHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InventoryHelper.class, remap = false)
public abstract class InventoryHelperMixin {
    @Inject(method = "findItemStackInInventory", at = @At("RETURN"), cancellable = true)
    private static void bp$fromBackpack(EntityPlayer player, Block block, CallbackInfoReturnable<ItemStack> cir) {
        if (cir.getReturnValue().isEmpty()) {
            cir.setReturnValue(Supply.findBlock(player, block));
        }
    }

    @Inject(method = "findTotalBlocksInInventory", at = @At("RETURN"), cancellable = true)
    private static void bp$countBackpack(EntityPlayer player, Block block, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValueI() + Supply.countBlocks(player, block));
    }
}
