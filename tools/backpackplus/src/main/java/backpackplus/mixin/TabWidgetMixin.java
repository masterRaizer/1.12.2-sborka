package backpackplus.mixin;

import backpackplus.PanelState;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.widget.SingleChildWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.TabWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Upgrade tabs that do not fit into the window height are reached with the wheel. */
@Mixin(value = TabWidget.class, remap = false)
public abstract class TabWidgetMixin extends SingleChildWidget<TabWidget> implements Interactable {
    @Shadow private int tabOrder;

    @Unique
    private PanelState.Holder bp$holder() {
        return this.isValid() && this.getPanel() instanceof PanelState.Holder ? (PanelState.Holder) this.getPanel() : null;
    }

    @Inject(method = "_init_$lambda$0", at = @At("RETURN"), cancellable = true)
    private static void bp$scrolledTop(TabWidget tab, CallbackInfoReturnable<Double> cir) {
        PanelState.Holder holder = ((TabWidgetMixin) (Object) tab).bp$holder();
        if (holder != null) {
            cir.setReturnValue(cir.getReturnValueD() - holder.bp$state().tabOffset * 30.0);
        }
    }

    @Override
    public boolean isEnabled() {
        if (!super.isEnabled()) {
            return false;
        }
        PanelState.Holder holder = this.bp$holder();
        return holder == null || holder.bp$state().tabVisible(this.tabOrder);
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        PanelState.Holder holder = this.bp$holder();
        if (holder == null) {
            return false;
        }
        holder.bp$scrollTabs(direction.isUp() ? -1 : 1);
        return true;
    }
}
