package packfixes.mixin;

import java.util.Iterator;
import net.minecraftforge.common.chunkio.ChunkIOExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.Stalls;

/**
 * Chunks are read from the disk in a separate thread, but put into the world by the server, all that are ready in one tick.
 * After a teleport that is every chunk in sight. Now the server stops after a few milliseconds and goes on in the next tick.
 */
@Mixin(value = ChunkIOExecutor.class, remap = false)
public abstract class ChunkArrivalMixin {
    private static long packfixes$end;

    @Inject(method = "tick", at = @At("HEAD"))
    private static void packfixes$start(CallbackInfo info) {
        packfixes$end = System.nanoTime() + 10000000L;
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z"))
    private static boolean packfixes$more(Iterator<?> tasks) {
        return (!Stalls.chunkArrivalGradual || System.nanoTime() < packfixes$end) && tasks.hasNext();
    }
}
