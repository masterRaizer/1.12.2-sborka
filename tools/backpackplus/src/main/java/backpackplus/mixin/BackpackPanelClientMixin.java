package backpackplus.mixin;

import backpackplus.PanelState;
import backpackplus.client.PanelClient;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackPanel.class, remap = false)
public abstract class BackpackPanelClientMixin {
    @Inject(method = "postDraw", at = @At("TAIL"))
    private void bp$arrows(ModularGuiContext context, boolean transformed, CallbackInfo ci) {
        PanelClient.tabArrows((BackpackPanel) (Object) this, ((PanelState.Holder) (Object) this).bp$state());
    }
}
