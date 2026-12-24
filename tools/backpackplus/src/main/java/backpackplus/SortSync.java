package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.backpack.BackpackInventoryHelper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The base mod sends the whole sorted inventory from the client and the server trusts it. A big backpack does not fit
 * into a client packet (32 KB), so only the order is sent and the server lays out its own items.
 */
public final class SortSync {
    private SortSync() {}

    public static void write(BackpackWrapper bag, PacketBuffer buf) {
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack stack = bag.getStackInSlot(i);
            buf.writeVarInt(stack.isEmpty() ? 0 : stack.getCount());
            if (!stack.isEmpty()) {
                buf.writeLong(key(stack));
            }
        }
    }

    private static long key(ItemStack stack) {
        long key = Item.getIdFromItem(stack.getItem()) * 65536L + (stack.getMetadata() & 65535);
        return key * 1000003L + (stack.hasTagCompound() ? stack.getTagCompound().hashCode() : 0);
    }

    public static void read(BackpackWrapper bag, PacketBuffer buf) {
        int size = bag.getSlots();
        int[] counts = new int[size];
        long[] keys = new long[size];
        for (int i = 0; i < size; i++) {
            counts[i] = buf.readVarInt();
            keys[i] = counts[i] > 0 ? buf.readLong() : 0;
        }
        List<ItemStack> layout = layout(bag, counts, keys);
        if (layout == null) {
            // the client saw something else: sort by the server's own view
            BackpackInventoryHelper.INSTANCE.sortInventory(bag);
            return;
        }
        for (int i = 0; i < size; i++) {
            bag.getBackpackItemStackHandler().setStackInSlot(i, layout.get(i));
        }
    }

    /** Builds the requested layout out of the server's stacks, null if it is not exactly the same set of items. */
    private static List<ItemStack> layout(BackpackWrapper bag, int[] counts, long[] keys) {
        Map<Long, Deque<ItemStack>> pool = new HashMap<>();
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack stack = bag.getStackInSlot(i);
            if (!stack.isEmpty()) {
                pool.computeIfAbsent(key(stack), k -> new ArrayDeque<>()).add(stack.copy());
            }
        }
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            int need = counts[i];
            ItemStack made = ItemStack.EMPTY;
            Deque<ItemStack> source = pool.get(keys[i]);
            while (need > 0) {
                ItemStack head = source == null ? null : source.peek();
                if (head == null || !made.isEmpty() && !ItemHandlerHelper.canItemStacksStack(made, head)) {
                    return null;
                }
                int take = Math.min(need, head.getCount());
                if (made.isEmpty()) {
                    made = ItemHandlerHelper.copyStackWithSize(head, take);
                } else {
                    made.grow(take);
                }
                head.shrink(take);
                need -= take;
                if (head.isEmpty()) {
                    source.remove();
                }
            }
            if (!made.isEmpty() && (bag.isSlotLocked(i) || bag.isSlotMemorized(i))
                && !ItemHandlerHelper.canItemStacksStack(made, bag.getStackInSlot(i))) {
                return null;
            }
            if (made.getCount() > (long) made.getMaxStackSize() * bag.getTotalStackMultiplier()
                && made.getCount() > bag.getStackInSlot(i).getCount()) {
                return null;
            }
            out.add(made);
        }
        for (Deque<ItemStack> rest : pool.values()) {
            if (!rest.isEmpty()) {
                return null;
            }
        }
        return out;
    }
}
