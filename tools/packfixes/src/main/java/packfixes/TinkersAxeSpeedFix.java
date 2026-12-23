package packfixes;

import net.minecraft.item.Item;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * TreeChopper replaces the break speed with original / (logs / 2) while the player is not sneaking, so the
 * bigger the tree, the slower a Tinkers axe. For Tinkers tools its speed handler is skipped
 * (TreeChopperSpeedMixin): the speed is the same as when sneaking, trait bonuses included, and the whole
 * tree still falls.
 */
public class TinkersAxeSpeedFix {

    public static boolean enabled;

    public static boolean keepsSpeed(PlayerEvent.BreakSpeed event) {
        if (!enabled) return false;
        Item held = event.getEntityPlayer().getHeldItemMainhand().getItem();
        return String.valueOf(held.getRegistryName()).startsWith("tconstruct:");
    }
}
