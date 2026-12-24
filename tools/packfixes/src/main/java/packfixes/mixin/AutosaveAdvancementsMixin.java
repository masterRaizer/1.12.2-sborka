package packfixes.mixin;

import net.minecraft.advancements.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Autosave;
import packfixes.Stalls;

/** The autosave does not write the advancements of a player again when nothing was granted or revoked since the last time. */
@Mixin(value = PlayerAdvancements.class, remap = false)
public abstract class AutosaveAdvancementsMixin {
    @Unique private boolean packfixes$saved;

    @Inject(method = "func_192749_b", at = @At("HEAD"), cancellable = true)
    private void packfixes$unchanged(CallbackInfo ci) {
        if (packfixes$saved && Autosave.running && Stalls.asyncAutosave) ci.cancel();
        packfixes$saved = true;
    }

    /** load (start and /reload), grantCriterion, revokeCriterion */
    @Inject(method = "func_192740_f", at = @At("HEAD"))
    private void packfixes$loaded(CallbackInfo ci) {
        packfixes$saved = false;
    }

    @Inject(method = {"func_192750_a", "func_192744_b"}, at = @At("HEAD"))
    private void packfixes$changed(CallbackInfoReturnable<Boolean> cir) {
        packfixes$saved = false;
    }
}
