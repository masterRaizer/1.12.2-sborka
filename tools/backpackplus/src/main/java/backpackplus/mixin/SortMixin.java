package backpackplus.mixin;

import backpackplus.SortSync;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import net.minecraft.network.PacketBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackPanel.class, remap = false)
public abstract class SortMixin {
    @Inject(method = "addSortingButtons$lambda$2$0", at = @At("HEAD"), cancellable = true)
    private static void bp$sendOrder(BackpackPanel panel, PacketBuffer buf, CallbackInfo ci) {
        SortSync.write(panel.getBackpackWrapper$Retro_Sophisticated_Backpacks(), buf);
        ci.cancel();
    }
}
