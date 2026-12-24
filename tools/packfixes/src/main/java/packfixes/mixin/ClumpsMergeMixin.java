package packfixes.mixin;

import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.GroundItems;

/** Clumps joins experience orbs slowly, one pair in five ticks: while a player digs, join them as they appear. */
@Mixin(targets = "com.blamejared.clumps.events.CommonEventHandler", remap = false)
public abstract class ClumpsMergeMixin {

    @Inject(method = "updateEntities", at = @At("HEAD"), cancellable = true)
    private void packfixes$join(EntityJoinWorldEvent event, CallbackInfo ci) {
        if (GroundItems.joinOrb(event.getEntity())) {
            event.setCanceled(true);
            ci.cancel();
        }
    }
}
