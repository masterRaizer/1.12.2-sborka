package packfixes.mixin;

import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.VeinMinerTicks;
import portablejim.veinminer.core.MinerInstance;

/** See VeinMinerTicks. */
@Mixin(value = MinerInstance.class, remap = false)
public abstract class VeinMinerEventBusMixin {

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/common/eventhandler/EventBus;register(Ljava/lang/Object;)V"))
    private void packfixes$register(EventBus bus, Object miner) {
        if (VeinMinerTicks.enabled) VeinMinerTicks.add((MinerInstance) miner);
        else bus.register(miner);
    }

    @Redirect(method = "cleanUp", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/common/eventhandler/EventBus;unregister(Ljava/lang/Object;)V"))
    private void packfixes$unregister(EventBus bus, Object miner) {
        if (!VeinMinerTicks.remove((MinerInstance) miner)) bus.unregister(miner);
    }
}
