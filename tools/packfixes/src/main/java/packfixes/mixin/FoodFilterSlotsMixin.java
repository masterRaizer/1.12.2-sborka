package packfixes.mixin;

import com.cleanroommc.retrosophisticatedbackpacks.inventory.ExposedItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.BackpackFoodFix;

/**
 * Filter slots of the Retro Sophisticated Backpacks feeding upgrades (basic and advanced): their item handlers
 * accept Artifacts everlasting food, not only ItemFood.
 */
@Mixin(targets = {
        "com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.FeedingUpgradeWrapper$filterItems$1",
        "com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.AdvancedFeedingUpgradeWrapper$filterItems$1"
}, remap = false)
public abstract class FoodFilterSlotsMixin extends ExposedItemStackHandler {

    private FoodFilterSlotsMixin() {
        super(0);
    }

    @Redirect(method = "isItemValid",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemFood"), remap = false)
    private boolean packfixes$acceptEverlasting(Object item, Class<?> type) {
        return BackpackFoodFix.isFood(item);
    }
}
