package joinguard.mixin;

import com.bobmowzie.mowziesmobs.server.entity.MMBossInfoServer;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * The cause of the crash of 30.12.2026. When a chunk is sent, Mowzie's Mobs checks at once whether the boss sees the
 * player. The line of sight loads the next chunk, its entities join the list that the server is walking, and it stops.
 * Now the player waits in "unseen", which the boss checks every tick anyway: the bar appears one tick later.
 */
@Mixin(value = MMBossInfoServer.class, remap = false)
public abstract class BossBarMixin {

    @Shadow @Final private Set<EntityPlayerMP> unseen;

    @Inject(method = "func_186760_a", at = @At("HEAD"), cancellable = true)
    private void joinguard$checkOnTick(EntityPlayerMP player, CallbackInfo ci) {
        unseen.add(player);
        ci.cancel();
    }
}
