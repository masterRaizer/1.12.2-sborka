package backpackplus.mixin;

import backpackplus.BigSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.UpgradeSlotUpdateGroup;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = UpgradeSlotUpdateGroup.class, remap = false)
public abstract class UpgradeSlotUpdateGroupMixin {
    @Shadow @Final private int slotIndex;

    @Redirect(method = "<init>", at = @At(value = "NEW",
        target = "(Lnet/minecraftforge/items/IItemHandler;I)Lcom/cleanroommc/modularui/widgets/slot/ModularSlot;"))
    private ModularSlot bp$gridSlot(IItemHandler handler, int index) {
        return new BigSlot(handler, index, this.slotIndex);
    }
}
