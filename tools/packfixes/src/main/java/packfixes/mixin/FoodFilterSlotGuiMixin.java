package packfixes.mixin;

import com.cleanroommc.retrosophisticatedbackpacks.sync.FilterSlotSH;
import com.cleanroommc.retrosophisticatedbackpacks.sync.FoodFilterSlotSH;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.BackpackFoodFix;

/** GUI sync handler of the feeding upgrade filter slot (client and server): accepts Artifacts everlasting food. */
@Mixin(value = FoodFilterSlotSH.class, remap = false)
public abstract class FoodFilterSlotGuiMixin extends FilterSlotSH {

    private FoodFilterSlotGuiMixin() {
        super(null);
    }

    @Redirect(method = "isItemValid",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemFood"), remap = false)
    private boolean packfixes$acceptEverlasting(Object item, Class<?> type) {
        return BackpackFoodFix.isFood(item);
    }
}
