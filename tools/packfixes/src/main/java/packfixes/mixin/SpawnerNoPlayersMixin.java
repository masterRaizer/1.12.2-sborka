package packfixes.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.PerfFixes;

/**
 * Natural mob spawning in a world without (non-spectator) players: the spawner has no chunks to spawn in and
 * spawns nothing, but still counts every loaded entity of the world for each creature type on every tick
 * (World.countEntities was 30-50 % of the server thread on the pack server). Returning 0 right away gives exactly
 * the same result.
 */
@Mixin(WorldEntitySpawner.class)
public abstract class SpawnerNoPlayersMixin {

    @Inject(method = "findChunksForSpawning", at = @At("HEAD"), cancellable = true)
    private void packfixes$skipWithoutPlayers(WorldServer world, boolean hostile, boolean peaceful, boolean animals,
                                              CallbackInfoReturnable<Integer> cir) {
        if (!PerfFixes.spawnerSkipEmptyWorlds) return;
        for (EntityPlayer p : world.playerEntities) {
            if (!p.isSpectator()) return;
        }
        PerfFixes.working("spawnerSkipEmptyWorlds");
        cir.setReturnValue(0);
    }
}
