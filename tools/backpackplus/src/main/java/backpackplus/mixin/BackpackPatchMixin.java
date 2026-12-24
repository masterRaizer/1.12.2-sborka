package backpackplus.mixin;

import backpackplus.Content;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packpatch.BackpackPatch;

/** Upgrade places: also applied to existing backpacks when they load. */
@Mixin(value = BackpackPatch.class, remap = false)
public abstract class BackpackPatchMixin {
    @Inject(method = "minSlots", at = @At("HEAD"), cancellable = true)
    private static void bp$places(int slots, int places, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.max(places, Content.upgradePlaces(slots)));
    }
}
