package backpackplus.mixin;

import backpackplus.PanelState;
import backpackplus.client.PanelClient;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.slot.BackpackSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackSlot.class, remap = false)
public abstract class BackpackSlotMixin {
    @Shadow @Final private BackpackPanel panel;
    @Unique private ItemStack bp$checked;
    @Unique private int bp$version = -1;
    @Unique private boolean bp$match;

    @Inject(method = "draw", at = @At("TAIL"))
    private void bp$search(ModularGuiContext context, WidgetThemeEntry<?> theme, CallbackInfo ci) {
        PanelState state = ((PanelState.Holder) (Object) this.panel).bp$state();
        if (state.query.isEmpty()) {
            return;
        }
        ItemStack stack = ((BackpackSlot) (Object) this).getSlot().getStack();
        if (this.bp$checked != stack || this.bp$version != state.version) {
            this.bp$checked = stack;
            this.bp$version = state.version;
            this.bp$match = !stack.isEmpty() && backpackplus.client.SearchIndex.matches(stack, state.query);
        }
        PanelClient.mark(this.bp$match, stack.isEmpty());
    }
}
