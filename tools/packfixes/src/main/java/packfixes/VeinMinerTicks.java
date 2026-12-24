package packfixes;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import portablejim.veinminer.core.MinerInstance;

/**
 * VeinMiner makes an object for every strike and adds it to the Forge event bus until the next tick. Taking one off the
 * bus walks through the listener lists of all events, ~2 ms in this pack. This single listener passes the ticks on.
 */
public final class VeinMinerTicks {
    public static volatile boolean enabled = true;
    private static final Set<MinerInstance> ACTIVE = new LinkedHashSet<>();

    public static void add(MinerInstance miner) {
        ACTIVE.add(miner);
        PerfFixes.working("veinMinerEventBus");
    }

    /** False when it was registered on the event bus itself. */
    public static boolean remove(MinerInstance miner) {
        return ACTIVE.remove(miner);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (!ACTIVE.isEmpty()) {
            for (MinerInstance miner : new ArrayList<>(ACTIVE)) {
                miner.mineScheduled(event);
            }
        }
    }
}
