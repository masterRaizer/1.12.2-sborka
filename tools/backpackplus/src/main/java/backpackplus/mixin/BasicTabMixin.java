package backpackplus.mixin;

import backpackplus.SupplyUpgradeWrapper;
import backpackplus.client.UpgradeButtons;
import com.cleanroommc.modularui.widgets.layout.Row;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.BasicExpandedTabWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BasicExpandedTabWidget.class, remap = false)
public abstract class BasicTabMixin {
    @Shadow @Final private Row startingRow;

    @Inject(method = "<init>(ILcom/cleanroommc/retrosophisticatedbackpacks/capability/upgrade/UpgradeWrapper;Lnet/minecraft/item/ItemStack;Ljava/lang/String;Ljava/lang/String;II)V", at = @At("TAIL"))
    private void bp$supplyButtons(CallbackInfo ci) {
        BasicExpandedTabWidget<?> tab = (BasicExpandedTabWidget<?>) (Object) this;
        if ((Object) tab.getWrapper() instanceof SupplyUpgradeWrapper) {
            UpgradeButtons.supply(tab, this.startingRow);
        }
    }
}
