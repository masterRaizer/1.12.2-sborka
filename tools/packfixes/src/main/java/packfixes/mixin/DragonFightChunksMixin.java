package packfixes.mixin;

import java.util.UUID;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.end.DragonFightManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.Stalls;

/**
 * Before it looks for the dragon the fight loads the 289 chunks of the main island, all in one tick. Now they are loaded over
 * the next ticks, and the fight goes on when the last one is there.
 */
@Mixin(value = DragonFightManager.class, remap = false)
public abstract class DragonFightChunksMixin {
    @Shadow @Final private BossInfoServer field_186109_c;
    @Shadow @Final private WorldServer field_186110_d;
    @Shadow private int field_186113_g;
    @Shadow private boolean field_186117_k;
    @Shadow private UUID field_186119_m;
    @Shadow private boolean field_186120_n;

    @Inject(method = "func_186105_b", at = @At("HEAD"), cancellable = true)
    private void packfixes$chunksFirst(CallbackInfo info) {
        if (!Stalls.dragonChunksGradually || field_186109_c.getPlayers().isEmpty()) return;
        boolean looking = field_186120_n || !field_186117_k && (field_186119_m == null || field_186113_g + 1 >= 1200);
        if (looking && !Stalls.loadSome(field_186110_d, 8)) info.cancel();
    }
}
