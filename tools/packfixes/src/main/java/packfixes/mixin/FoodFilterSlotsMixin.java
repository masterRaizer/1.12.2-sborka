package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.BackpackFoodFix;

/**
 * Filter slots of the Retro Sophisticated Backpacks feeding upgrades: the item handlers of both upgrades and the
 * GUI sync handler of the slot (client and server) accept Artifacts everlasting food, not only ItemFood.
 */
@Mixin(targets = {
        "com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.FeedingUpgradeWrapper$filterItems$1",
        "com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.AdvancedFeedingUpgradeWrapper$filterItems$1",
        "com.cleanroommc.retrosophisticatedbackpacks.sync.FoodFilterSlotSH"
}, remap = false)
public abstract class FoodFilterSlotsMixin {

    @Redirect(method = "isItemValid",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemFood"), remap = false)
    private boolean packfixes$acceptEverlasting(Object item, Class<?> type) {
        return BackpackFoodFix.isFood(item);
    }
}
