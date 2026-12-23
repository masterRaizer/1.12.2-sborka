package backpackplus.mixin;

import backpackplus.Bags;
import backpackplus.PanelState;
import backpackplus.auto.AutoCraftWrapper;
import backpackplus.client.AutoTab;
import backpackplus.client.PanelClient;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.ExpandedTabWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.TabWidget;
import java.util.List;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackPanel.class, remap = false)
public abstract class BackpackPanelClientMixin {
    @Shadow @Final private int rowSize;
    @Shadow @Final private int colSize;
    @Shadow @Final private List<ItemSlot> upgradeSlotWidgets;
    @Shadow @Final private List<TabWidget> tabWidgets;

    /** The base mod knows only its own tabs, ours must be there before it looks. */
    @Inject(method = "updateUpgradeWidgets", at = @At("HEAD"))
    private void bp$autoTab(CallbackInfo ci) {
        for (int i = 0; i < this.upgradeSlotWidgets.size(); i++) {
            ItemStack stack = this.upgradeSlotWidgets.get(i).getSlot().getStack();
            UpgradeWrapper<?> upgrade = Bags.upgrade(stack);
            ExpandedTabWidget old = this.tabWidgets.get(i).getExpandedWidget();
            if (!(upgrade instanceof AutoCraftWrapper)) {
                if (old instanceof AutoTab) {
                    ((BackpackPanel) (Object) this).getContext().getRecipeViewerSettings().removeExclusionArea(old);
                    this.tabWidgets.get(i).setExpandedWidget(null);
                }
            } else if (old instanceof AutoTab) {
                ((AutoTab) old).setWrapper((AutoCraftWrapper) upgrade);
            } else {
                if (old != null) {
                    ((BackpackPanel) (Object) this).getContext().getRecipeViewerSettings().removeExclusionArea(old);
                }
                this.tabWidgets.get(i).setExpandedWidget(AutoTab.create(i, (AutoCraftWrapper) upgrade, stack, this.rowSize, this.colSize));
            }
        }
    }

    @Inject(method = "postDraw", at = @At("TAIL"))
    private void bp$arrows(ModularGuiContext context, boolean transformed, CallbackInfo ci) {
        PanelClient.tabArrows((BackpackPanel) (Object) this, ((PanelState.Holder) (Object) this).bp$state());
    }
}
