package packfixes.mixin;

import java.util.Iterator;
import java.util.Set;
import net.minecraft.world.gen.ChunkProviderServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Stalls;

/**
 * Vanilla saves and unloads up to 100 chunks in one tick, after a teleport that is the whole place the player has left. Now it
 * stops after 10 milliseconds and goes on in the next tick. A long list (over 1000 chunks) is worked off without a limit.
 */
@Mixin(value = ChunkProviderServer.class, remap = false)
public abstract class ChunkUnloadMixin {
    @Shadow @Final private Set<Long> field_73248_b;
    @Unique private long packfixes$unloadUntil;

    @Inject(method = "func_73156_b", at = @At("HEAD"))
    private void packfixes$start(CallbackInfoReturnable<Boolean> result) {
        packfixes$unloadUntil = System.nanoTime() + 10000000L;
    }

    @Redirect(method = "func_73156_b", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z", ordinal = 1))
    private boolean packfixes$more(Iterator<?> chunks) {
        return (!Stalls.chunkUnloadGradual || System.nanoTime() < packfixes$unloadUntil || field_73248_b.size() > 1000) && chunks.hasNext();
    }
}
