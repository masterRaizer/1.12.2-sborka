package chestplus.mixin.early;

import chestplus.IBigContainer;
import chestplus.client.SmallCount;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Three and more digits run into the next cell: chest windows show them smaller, 30720 as 30k. */
@Mixin(value = GuiContainer.class, remap = false)
public abstract class GuiContainerMixin {
    @ModifyArg(method = "func_146977_a", index = 4, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/RenderItem;func_180453_a(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V"))
    private String cp$shortCount(FontRenderer font, ItemStack stack, int x, int y, String text) {
        if (text != null || stack.getCount() < 100 || !(((GuiContainer) (Object) this).inventorySlots instanceof IBigContainer)) {
            return text;
        }
        SmallCount.draw(font, stack.getCount(), x, y);
        return "";
    }
}
