package backpackplus.mixin;

import backpackplus.SortSync;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.sync.BackpackSH;
import net.minecraft.network.PacketBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackSH.class, remap = false)
public abstract class BackpackSHMixin {
    @Shadow @Final private BackpackWrapper wrapper;

    @Inject(method = "sortInventory", at = @At("HEAD"), cancellable = true)
    private void bp$applyOrder(PacketBuffer buf, CallbackInfo ci) {
        SortSync.read(this.wrapper, buf);
        ci.cancel();
    }
}
