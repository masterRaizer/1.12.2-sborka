package backpackplus.mixin;

import backpackplus.PanelState;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.UpgradeSlotGroupWidget;
import com.cleanroommc.retrosophisticatedbackpacks.util.Utils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = UpgradeSlotGroupWidget.class, remap = false)
public abstract class UpgradeSlotGroupWidgetMixin {
    @Shadow @Final private static UITexture UPPER_TAB_TEXTURE;
    @Shadow @Final private static UITexture SLOT_SURROUNDING_TEXTURE;
    @Shadow @Final private static UITexture LOWER_TAB_TEXTURE;
    @Shadow @Final private int slotSize;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void bp$twoColumns(ModularGuiContext context, WidgetThemeEntry<?> entry, CallbackInfo ci) {
        WidgetTheme theme = Utils.INSTANCE.getThemeOrDefault(entry);
        for (int column = 0; column < 2; column++) {
            int x = column * PanelState.UPGRADE_PITCH;
            int rows = (this.slotSize + 1 - column) / 2;
            UPPER_TAB_TEXTURE.draw(context, x, 0, 25, 5, theme);
            for (int i = 0; i < rows; i++) {
                SLOT_SURROUNDING_TEXTURE.draw(context, x, 5 + i * 18, 25, 18, theme);
            }
            LOWER_TAB_TEXTURE.draw(context, x, 5 + rows * 18, 25, 5, theme);
        }
        ci.cancel();
    }
}
