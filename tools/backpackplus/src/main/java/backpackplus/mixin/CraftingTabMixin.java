package backpackplus.mixin;

import backpackplus.BigMatrixHandler;
import backpackplus.Content;
import backpackplus.client.UpgradeButtons;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.CraftingUpgradeWidget;
import kotlin.jvm.internal.DefaultConstructorMarker;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingUpgradeWidget.class, remap = false)
public abstract class CraftingTabMixin {
    /** The base tab always shows its own crafting upgrade. */
    @ModifyArg(method = "<init>", index = 3, at = @At(value = "INVOKE",
        target = "Lcom/cleanroommc/retrosophisticatedbackpacks/client/gui/widgets/upgrade/ExpandedUpgradeTabWidget;<init>(ILcom/cleanroommc/retrosophisticatedbackpacks/capability/upgrade/UpgradeWrapper;ILnet/minecraft/item/ItemStack;Ljava/lang/String;IILkotlin/jvm/internal/DefaultConstructorMarker;)V"))
    private static ItemStack bp$icon(int slot, UpgradeWrapper<?> wrapper, int covered, ItemStack icon, String title, int a, int b, DefaultConstructorMarker marker) {
        return ((CraftingUpgradeWrapper) wrapper).getCraftMatrix() instanceof BigMatrixHandler ? new ItemStack(Content.bigCrafting) : icon;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void bp$gridButtons(CallbackInfo ci) {
        UpgradeButtons.bigCrafting((CraftingUpgradeWidget) (Object) this);
    }
}
