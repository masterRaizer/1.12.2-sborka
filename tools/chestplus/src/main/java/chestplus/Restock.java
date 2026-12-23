package chestplus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

/** Sorting and mass moving in a big chest for the buttons of other mods, which only know normal stacks. */
public final class Restock {
    private Restock() {}

    private static final class Kind {
        final ItemStack sample;
        long count;
        int rank;

        Kind(ItemStack sample, int rank) {
            this.sample = sample;
            this.rank = rank;
        }
    }

    /** Merges equal items and puts them back by rank; without ranks by item number. Totals never change. */
    public static boolean sort(BigLogic logic, EntityPlayer player, int[] ranks) {
        IBigStore store = logic.store;
        if (!logic.container.canInteractWith(player) || ranks != null && ranks.length != logic.cells) {
            return false;
        }
        java.util.Map<net.minecraft.item.Item, List<Kind>> byItem = new java.util.HashMap<>();
        List<Kind> kinds = new ArrayList<>();
        for (int i = 0; i < logic.cells; i++) {
            ItemStack cell = store.cpCells().get(i);
            if (cell.isEmpty()) {
                continue;
            }
            int rank = ranks != null ? ranks[i] : net.minecraft.item.Item.getIdFromItem(cell.getItem()) << 15 | cell.getMetadata() & 0x7FFF;
            Kind kind = null;
            List<Kind> alike = byItem.computeIfAbsent(cell.getItem(), k -> new ArrayList<>());
            for (Kind one : alike) {
                if (ItemHandlerHelper.canItemStacksStack(one.sample, cell)) {
                    kind = one;
                    break;
                }
            }
            if (kind == null) {
                kind = new Kind(cell.copy(), rank);
                alike.add(kind);
                kinds.add(kind);
            }
            kind.rank = Math.min(kind.rank, rank);
            kind.count += cell.getCount();
        }
        kinds.sort((a, b) -> Integer.compare(a.rank, b.rank));
        List<ItemStack> out = new ArrayList<>();
        for (Kind kind : kinds) {
            int limit = store.cpLimit(kind.sample);
            for (long left = kind.count; left > 0; left -= limit) {
                out.add(ItemHandlerHelper.copyStackWithSize(kind.sample, (int) Math.min(left, limit)));
            }
        }
        if (out.isEmpty() || out.size() > logic.cells) {
            return false;
        }
        for (int i = 0; i < logic.cells; i++) {
            store.cpCells().set(i, i < out.size() ? out.get(i) : ItemStack.EMPTY);
        }
        store.markDirty();
        logic.container.detectAndSendChanges();
        return true;
    }

    private static boolean among(BigLogic logic, int from, int to, ItemStack stack) {
        for (int i = from; i < to; i++) {
            ItemStack in = logic.container.inventorySlots.get(i).getStack();
            if (!in.isEmpty() && ItemHandlerHelper.canItemStacksStack(in, stack)) {
                return true;
            }
        }
        return false;
    }

    /** Everything, or only what the player already carries, out of the chest. */
    public static void toPlayer(BigLogic logic, EntityPlayer player, boolean onlyKnown) {
        if (!logic.container.canInteractWith(player)) {
            return;
        }
        int end = logic.cells + 36;
        for (int i = 0; i < logic.cells; i++) {
            Slot slot = logic.container.inventorySlots.get(i);
            if (onlyKnown && slot.getHasStack() && !among(logic, logic.cells, end, slot.getStack())) {
                continue;
            }
            for (int before = -1; slot.getHasStack() && slot.getStack().getCount() != before;) {
                before = slot.getStack().getCount();
                logic.shift(slot, player);
            }
        }
        logic.container.detectAndSendChanges();
    }

    /** The main inventory without the hotbar goes into the chest. */
    public static void toChest(BigLogic logic, EntityPlayer player, boolean onlyKnown, Predicate<ItemStack> keep) {
        if (!logic.container.canInteractWith(player)) {
            return;
        }
        for (int i = logic.cells; i < logic.cells + 27; i++) {
            ItemStack stack = logic.container.inventorySlots.get(i).getStack();
            if (!stack.isEmpty() && !keep.test(stack) && (!onlyKnown || among(logic, 0, logic.cells, stack))) {
                logic.merge(stack, 0, logic.cells, false);
                logic.container.inventorySlots.get(i).putStack(stack.isEmpty() ? ItemStack.EMPTY : stack);
            }
        }
        logic.container.detectAndSendChanges();
    }
}
