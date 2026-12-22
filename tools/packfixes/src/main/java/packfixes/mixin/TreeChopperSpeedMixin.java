package packfixes.mixin;

import net.minecraftforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.TinkersAxeSpeedFix;
import treechopper.proxy.CommonProxy;

/** TreeChopper's only speed handler; felling itself (BreakEvent) is not touched. */
@Mixin(value = CommonProxy.class, remap = false)
public abstract class TreeChopperSpeedMixin {

    @Inject(method = "BreakingBlock", at = @At("HEAD"), cancellable = true)
    private void packfixes$tinkersFullSpeed(PlayerEvent.BreakSpeed event, CallbackInfo ci) {
        if (TinkersAxeSpeedFix.keepsSpeed(event)) ci.cancel();
    }
}
