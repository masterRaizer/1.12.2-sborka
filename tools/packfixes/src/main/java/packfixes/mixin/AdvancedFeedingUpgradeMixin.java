package packfixes.mixin;

import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.AdvancedFeedingUpgradeWrapper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.BackpackFoodFix;

/**
 * Advanced feeding upgrade: the filter check (whitelist or blacklist) accepts Artifacts everlasting food, and the
 * upgrade picks everlasting food before normal food. The hunger strategy (FULL, HALF, ALWAYS) and the
 * "eat when hurt" strategy work exactly as the upgrade does for normal food.
 */
@Mixin(value = AdvancedFeedingUpgradeWrapper.class, remap = false)
public abstract class AdvancedFeedingUpgradeMixin {

    @Shadow
    private AdvancedFeedingUpgradeWrapper.FeedingStrategy.Hunger hungerFeedingStrategy;
    @Shadow
    private AdvancedFeedingUpgradeWrapper.FeedingStrategy.HEALTH healthFeedingStrategy;

    @Shadow
    public abstract boolean checkFilter(ItemStack stack);

    @Redirect(method = "checkFilter",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemFood"), remap = false)
    private boolean packfixes$filterEverlasting(Object item, Class<?> type) {
        return BackpackFoodFix.isFood(item);
    }

    @Inject(method = "getFoodSlot", at = @At("HEAD"), cancellable = true, remap = false)
    private void packfixes$everlastingFirst(IItemHandler handler, int foodLevel, float health, float maxHealth,
                                            CallbackInfoReturnable<Integer> cir) {
        if (!BackpackFoodFix.enabled) return;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!BackpackFoodFix.isEverlasting(stack) || !checkFilter(stack)) continue;
            if (packfixes$shouldEat(BackpackFoodFix.healAmount(stack.getItem()), foodLevel, health, maxHealth)) {
                cir.setReturnValue(i);
                return;
            }
        }
    }

    /** Same decision as AdvancedFeedingUpgradeWrapper.getFoodSlot makes for an ItemFood. */
    private boolean packfixes$shouldEat(int heal, int foodLevel, float health, float maxHealth) {
        if (maxHealth > health && healthFeedingStrategy != null && "ALWAYS".equals(healthFeedingStrategy.name())) {
            return true;
        }
        String hunger = hungerFeedingStrategy == null ? "FULL" : hungerFeedingStrategy.name();
        switch (hunger) {
            case "HALF":
                return heal / 2 <= 20 - foodLevel;
            case "ALWAYS":
                return foodLevel < 20;
            default: // FULL
                return heal <= 20 - foodLevel;
        }
    }
}
