package backpackplus.mixin;

import backpackplus.UpgradeSync;
import com.cleanroommc.retrosophisticatedbackpacks.sync.UpgradeSlotSH;
import net.minecraft.network.PacketBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = UpgradeSlotSH.class, remap = false)
public abstract class UpgradeSlotSHMixin {
    @Inject(method = "readOnServer", at = @At("HEAD"), cancellable = true)
    private void bp$server(int id, PacketBuffer buf, CallbackInfo ci) {
        if (UpgradeSync.onServer((UpgradeSlotSH) (Object) this, id)) {
            ci.cancel();
        }
    }

    @Inject(method = "readOnClient", at = @At("HEAD"), cancellable = true)
    private void bp$client(int id, PacketBuffer buf, CallbackInfo ci) {
        if (UpgradeSync.onClient((UpgradeSlotSH) (Object) this, id, buf)) {
            ci.cancel();
        }
    }
}
