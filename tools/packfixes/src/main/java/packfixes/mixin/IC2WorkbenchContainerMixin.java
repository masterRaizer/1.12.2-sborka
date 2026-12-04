package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.IC2WorkbenchFix;

/** Main 3x3 grid: onCraftMatrixChanged (func_75130_a) runs CraftingManager.findMatchingResult. */
@Mixin(targets = "ic2.core.block.machine.container.ContainerIndustrialWorkbench", remap = false)
public abstract class IC2WorkbenchContainerMixin {

    @Inject(method = "func_75130_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void packfixes$skipClientSearch(CallbackInfo ci) {
        if (IC2WorkbenchFix.skip("grid")) ci.cancel();
    }

    @Inject(method = "func_75130_a", at = @At("RETURN"), remap = false)
    private void packfixes$timing(CallbackInfo ci) {
        IC2WorkbenchFix.done("grid");
    }
}
