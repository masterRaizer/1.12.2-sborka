package chestplus.mixin;

import chestplus.IBigContainer;
import chestplus.client.UpgradePanel;
import cpw.mods.ironchest.client.gui.chest.GUIChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GUIChest.class, remap = false)
public abstract class GuiChestMixin extends GuiContainer {
    private GuiChestMixin(Container container) {
        super(container);
    }

    @Inject(method = "func_146976_a", at = @At("TAIL"))
    private void cp$panel(float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        UpgradePanel.draw(this, this.guiLeft, this.guiTop, IBigContainer.OLD_ROWS);
    }

    @Override
    protected boolean hasClickedOutside(int mouseX, int mouseY, int left, int top) {
        return super.hasClickedOutside(mouseX, mouseY, left, top) && !UpgradePanel.isOver(this, mouseX - left, mouseY - top, IBigContainer.OLD_ROWS);
    }
}
