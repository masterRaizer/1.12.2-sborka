package packfixes.mixin;

import net.minecraft.entity.player.InventoryPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.DigWatch;

/** See DigWatch. */
@Mixin(targets = "net.minecraft.advancements.critereon.InventoryChangeTrigger$Listeners", remap = false)
public abstract class InventoryChecksWhileDiggingMixin {

    @Inject(method = "func_192486_a", at = @At("HEAD"), cancellable = true)
    private void packfixes$afterTheSeries(InventoryPlayer inventory, CallbackInfo ci) {
        if (DigWatch.postpone(inventory.player, DigWatch.ADVANCEMENTS)) ci.cancel();
    }
}
