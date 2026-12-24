package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.PerfFixes;

/**
 * Tinkers Overdrive digs a large area over several ticks, up to 20 ms of each for a fast tool, however long the rest of
 * the tick took. Give it only the time that is left of the 50 ms, but always its base share, so that digging never stops.
 */
@Mixin(targets = "overdrive.AreaMining", remap = false)
public abstract class AreaMiningBudgetMixin {

    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 0, target = "Ljava/lang/Math;max(JJ)J"))
    private static long packfixes$timeLeft(long atLeast, long wanted) {
        return PerfFixes.areaMiningTime(atLeast, wanted);
    }
}
