package backpackplus.mixin;

import backpackplus.PanelState;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.BackpackGuiHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Window size: at most ten rows, a little wider when there is a scroll bar. */
@Mixin(value = BackpackGuiHolder.class, remap = false)
public abstract class BackpackGuiHolderMixin {
    @Shadow @Final private BackpackWrapper backpackWrapper;
    @Mutable @Shadow @Final private int colSize;

    @Inject(method = "<init>(Lcom/cleanroommc/retrosophisticatedbackpacks/capability/BackpackWrapper;)V", at = @At("TAIL"))
    private void bp$rows(BackpackWrapper wrapper, CallbackInfo ci) {
        this.colSize = Math.min(this.colSize, PanelState.MAX_ROWS);
    }

    @ModifyArg(method = "createPanel", index = 4, at = @At(value = "INVOKE",
        target = "Lcom/cleanroommc/retrosophisticatedbackpacks/client/gui/BackpackPanel$Companion;defaultPanel$Retro_Sophisticated_Backpacks(Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;Lnet/minecraft/entity/player/EntityPlayer;Lcom/cleanroommc/retrosophisticatedbackpacks/tileentity/BackpackTileEntity;Lcom/cleanroommc/retrosophisticatedbackpacks/capability/BackpackWrapper;IILjava/lang/Integer;)Lcom/cleanroommc/retrosophisticatedbackpacks/client/gui/BackpackPanel;"))
    private int bp$width(int width) {
        return PanelState.rows(this.backpackWrapper.getSlots()) > PanelState.MAX_ROWS ? width + PanelState.BAR : width;
    }
}
