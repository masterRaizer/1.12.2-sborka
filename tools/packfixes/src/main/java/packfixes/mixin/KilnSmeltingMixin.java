package packfixes.mixin;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.KilnRecipes;

/** See {@link KilnRecipes}. */
@Mixin(targets = "com.teammetallurgy.atum.blocks.machines.tileentity.TileEntityKiln", remap = false)
public class KilnSmeltingMixin {

    @Inject(method = "getSmeltingResult", at = @At("RETURN"), cancellable = true)
    private void packfixes$repeatedName(ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty()) return;
        ItemStack result = KilnRecipes.result(input);
        if (!result.isEmpty()) cir.setReturnValue(result);
    }
}
