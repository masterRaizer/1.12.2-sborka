package packfixes.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayDeque;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Autosave;
import packfixes.PerfFixes;
import packfixes.Stalls;

/** The autosave writes down which chunks are loaded and saves them over the next ticks. */
@Mixin(value = ChunkProviderServer.class, remap = false)
public abstract class AutosaveChunksMixin implements Autosave.Chunks {
    @Shadow @Final public Long2ObjectMap<Chunk> field_73244_f;
    @Shadow private void func_73243_a(Chunk chunk) {}
    @Shadow private void func_73242_b(Chunk chunk) {}
    @Unique private final ArrayDeque<Chunk> packfixes$waiting = new ArrayDeque<>();

    @Inject(method = "func_186027_a", at = @At("HEAD"), cancellable = true)
    private void packfixes$later(boolean all, CallbackInfoReturnable<Boolean> cir) {
        if (!all) return;
        packfixes$waiting.clear();
        if (!Autosave.running || !Stalls.smoothAutosave) return;
        packfixes$waiting.addAll(field_73244_f.values());
        PerfFixes.working("autosaveChunksGradually");
        cir.setReturnValue(true);
    }

    /** At least one chunk per tick, so the list always gets empty before the next autosave comes round. */
    @Override
    public void packfixes$saveSome(long until) {
        Chunk chunk;
        while ((chunk = packfixes$waiting.poll()) != null) {
            // an unloaded chunk was saved when it was unloaded
            if (field_73244_f.get(net.minecraft.util.math.ChunkPos.asLong(chunk.x, chunk.z)) != chunk) continue;
            func_73243_a(chunk);
            if (!chunk.needsSaving(true)) continue;
            func_73242_b(chunk);
            chunk.setModified(false);
            if (System.nanoTime() > until) return;
        }
    }
}
