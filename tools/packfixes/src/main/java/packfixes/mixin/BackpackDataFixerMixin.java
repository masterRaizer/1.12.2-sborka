package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.BackpackFoodFix;

/**
 * When a feeding upgrade is loaded, Retro Sophisticated Backpacks clears every filter slot that is not ItemFood.
 * Keep Artifacts everlasting food there, or it would vanish from the filter after a relog or server restart.
 */
@Mixin(targets = "com.cleanroommc.retrosophisticatedbackpacks.backpack.BackpackDataFixer", remap = false)
public abstract class BackpackDataFixerMixin {

    @Redirect(method = "fixFeedingUpgrade",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemFood"), remap = false)
    private boolean packfixes$keepEverlasting(Object item, Class<?> type) {
        return BackpackFoodFix.isFood(item);
    }
}
