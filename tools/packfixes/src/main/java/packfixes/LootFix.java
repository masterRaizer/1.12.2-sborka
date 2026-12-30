package packfixes;

import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Splitting of loot stacks that never makes more pieces than there are free slots. */
public final class LootFix {
    /** Server: chests keep all of their loot (config option lootNoOverfill). */
    public static volatile boolean enabled = true;

    /**
     * Same as vanilla LootTable.shuffleItems, except for the loop condition. Vanilla subtracts the number of single
     * items from the free slots once and never counts the pieces it makes afterwards, so big stacks are split into more
     * pieces than fit; fillInventory then logs "Tried to over-fill a container" and drops the rest. Minecraft 1.13+
     * has this same condition.
     */
    public static void shuffle(List<ItemStack> stacks, int freeSlots, Random rand) {
        List<ItemStack> big = new ArrayList<>();
        for (Iterator<ItemStack> it = stacks.iterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            if (stack.isEmpty()) {
                it.remove();
            } else if (stack.getCount() > 1) {
                big.add(stack);
                it.remove();
            }
        }
        while (freeSlots - stacks.size() - big.size() > 0 && !big.isEmpty()) {
            ItemStack rest = big.remove(MathHelper.getInt(rand, 0, big.size() - 1));
            ItemStack part = rest.splitStack(MathHelper.getInt(rand, 1, rest.getCount() / 2));
            (rest.getCount() > 1 && rand.nextBoolean() ? big : stacks).add(rest);
            (part.getCount() > 1 && rand.nextBoolean() ? big : stacks).add(part);
        }
        stacks.addAll(big);
        Collections.shuffle(stacks, rand);
    }

    private LootFix() {}
}
