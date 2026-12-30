package packfixes.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerList;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.Autosave;
import packfixes.Warmup;

/** Marks the autosave inside the server tick and saves waiting chunks after it. See Autosave. */
@Mixin(value = MinecraftServer.class, remap = false)
public abstract class AutosaveMixin {
    @Shadow public WorldServer[] field_71305_c;
    @Unique private boolean packfixes$warm;
    @Shadow public abstract void func_71267_a(boolean silent);

    @Redirect(method = "func_71217_p", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/management/PlayerList;func_72389_g()V"))
    private void packfixes$players(PlayerList list) {
        Autosave.running = true;
        try {
            list.saveAllPlayerData();
        } finally {
            Autosave.running = false;
        }
    }

    @Redirect(method = "func_71217_p", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;func_71267_a(Z)V"))
    private void packfixes$worlds(MinecraftServer server, boolean silent) {
        Autosave.running = true;
        try {
            func_71267_a(silent);
        } finally {
            Autosave.running = false;
        }
    }

    @Inject(method = "func_71190_q", at = @At("RETURN"))
    private void packfixes$chunks(CallbackInfo ci) {
        long until = System.nanoTime() + Autosave.CHUNK_NANOS;
        for (WorldServer world : field_71305_c) {
            if (world != null && !world.disableLevelSaving) ((Autosave.Chunks) world.getChunkProvider()).packfixes$saveSome(until);
        }
    }

    /** Before the first player is there, see Warmup. */
    @Inject(method = "func_71217_p", at = @At("HEAD"))
    private void packfixes$warmUp(CallbackInfo ci) {
        if (packfixes$warm) return;
        packfixes$warm = true;
        Warmup.run();
    }
}
