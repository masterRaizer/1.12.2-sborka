package packfixes.mixin;

import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.FeedingUpgradeWrapper;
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
 * Basic feeding upgrade: the filter check accepts Artifacts everlasting food, and the upgrade picks everlasting
 * food before normal food, with the same rule as for normal food (eat only when nothing is wasted).
 */
@Mixin(value = FeedingUpgradeWrapper.class, remap = false)
public abstract class FeedingUpgradeMixin {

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
            if (BackpackFoodFix.healAmount(stack.getItem()) <= 20 - foodLevel) {
                cir.setReturnValue(i);
                return;
            }
        }
    }
}
