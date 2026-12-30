package packfixes;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * To notice changes the game compares every inventory slot with its last sent copy every tick. For a Retro Sophisticated
 * Backpack this writes the whole contents of both to NBT and compares them, for each carried backpack. As long as the
 * same backpack lies in the slot, only its contents can have changed, and the client needs them for the tooltip only
 * (an open backpack has a container of its own). So look at each of them once a second.
 */
public final class BackpackSync {
    public static volatile boolean enabled = true;
    private static final int EVERY = 20;
    private static final Map<Item, Boolean> BACKPACKS = new IdentityHashMap<>();

    /** Server thread only. */
    static boolean isBackpack(Item item) {
        Boolean known = BACKPACKS.get(item);
        if (known == null) {
            known = item.getClass().getName().startsWith("com.cleanroommc.retrosophisticatedbackpacks.")
                    && item.getClass().getSimpleName().equals("BackpackItem");
            BACKPACKS.put(item, known);
        }
        return known;
    }

    /** True when the comparison of this slot may wait for a later tick. */
    public static boolean later(ItemStack sent, ItemStack current, ItemStack lastSeen, int slot, int tick) {
        if (!enabled || current != lastSeen || current.isEmpty() || sent.getItem() != current.getItem()
                || sent.getCount() != current.getCount() || !isBackpack(current.getItem())
                || (tick + slot * 7) % EVERY == 0) {
            return false;
        }
        PerfFixes.working("backpackSync");
        return true;
    }

    private BackpackSync() {}
}
