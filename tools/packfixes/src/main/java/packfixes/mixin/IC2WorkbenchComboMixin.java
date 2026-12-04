package packfixes.mixin;

import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.IC2WorkbenchFix;

/**
 * Hammer and cutter side grids: their slots call getOutputStack() on every change, which searches all recipes
 * when nothing is cached. On the client it returns the result already shown (sent by the server) instead.
 */
@Mixin(targets = "ic2.core.block.machine.tileentity.TileEntityIndustrialWorkbench$InvSlotCraftingCombo", remap = false)
public abstract class IC2WorkbenchComboMixin {

    @Shadow @Final public InventoryCraftResult resultInv;

    @Inject(method = "getOutputStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void packfixes$skipClientSearch(CallbackInfoReturnable<ItemStack> cir) {
        if (IC2WorkbenchFix.skip("hammer/cutter")) cir.setReturnValue(resultInv.getStackInSlot(0));
    }

    @Inject(method = "getOutputStack", at = @At("RETURN"), remap = false)
    private void packfixes$timing(CallbackInfoReturnable<ItemStack> cir) {
        IC2WorkbenchFix.done("hammer/cutter");
    }
}
