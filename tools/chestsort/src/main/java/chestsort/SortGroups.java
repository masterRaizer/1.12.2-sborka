package chestsort;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotShulkerBox;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Finds the slot groups that may be sorted. Used on both sides with the same rules, so the client's list of
 * slots matches the server's (the server refuses when the lengths differ).
 */
public final class SortGroups {
    public static final int MAX_SLOTS = 512;

    private SortGroups() {
    }

    /**
     * Slot methods that change how a slot stores or hands out items (MCP and SRG names). A modded slot class that
     * overrides none of them (only isItemValid, which the server checks for every placement) behaves like a
     * plain storage slot, e.g. Iron Chests' ValidatingChestSlot or Useful Backpacks' SlotBackpack.
     */
    private static final Set<String> RISKY = new HashSet<>(Arrays.asList(
            "canTakeStack", "func_82869_a", "getSlotStackLimit", "func_75219_a", "getItemStackLimit", "func_178170_b",
            "onTake", "func_190901_a", "putStack", "func_75215_d", "decrStackSize", "func_75209_a",
            "getStack", "func_75211_c", "isEnabled", "func_111238_b", "getHasStack", "func_75216_d",
            "isSameInventory", "isHere", "func_75217_a"));
    private static final Map<Class<?>, Boolean> PLAIN = new ConcurrentHashMap<>();

    static boolean plainSlot(Slot s) {
        Class<?> c = s.getClass();
        if (c == Slot.class || c == SlotItemHandler.class || c == SlotShulkerBox.class
                || SortConfig.extraSlotClasses.contains(c.getName())) return true;
        if (!SortConfig.autoModSlots || SortConfig.blockedSlotClasses.contains(c.getName())) return false;
        return PLAIN.computeIfAbsent(c, SortGroups::plainClass);
    }

    private static boolean plainClass(Class<?> c) {
        try {
            for (Class<?> k = c; k != Slot.class && k != SlotItemHandler.class; k = k.getSuperclass()) {
                if (k == null || k == Object.class) return false;
                for (Method m : k.getDeclaredMethods()) {
                    if (RISKY.contains(m.getName())) return false;
                }
            }
            return true;
        } catch (Throwable t) { // missing client-only classes etc.
            return false;
        }
    }

    /** Player main inventory (rows above the hotbar, or all 36 with hotbar). null if not cleanly present. */
    public static int[] playerGroup(Container c, EntityPlayer p, boolean withHotbar) {
        int from = withHotbar ? 0 : 9;
        List<Integer> out = new ArrayList<>();
        boolean[] seen = new boolean[36];
        for (int i = 0; i < c.inventorySlots.size(); i++) {
            Slot s = c.inventorySlots.get(i);
            if (s.inventory != p.inventory) continue;
            int idx = s.getSlotIndex();
            if (idx < from || idx >= 36) continue;
            if (!plainSlot(s) || seen[idx]) return null; // locked/special slot (e.g. a backpack being open) or duplicate
            seen[idx] = true;
            out.add(i);
        }
        if (out.size() != 36 - from) return null;
        return toArray(out);
    }

    /** The biggest non-player storage inventory of the container. null if there is none that is safe to sort. */
    public static int[] containerGroup(Container c, EntityPlayer p, int minSlots) {
        Map<Object, List<Integer>> groups = new IdentityHashMap<>();
        for (int i = 0; i < c.inventorySlots.size(); i++) {
            Slot s = c.inventorySlots.get(i);
            if (s.inventory instanceof InventoryPlayer) continue;
            Object key = s instanceof SlotItemHandler ? ((SlotItemHandler) s).getItemHandler() : s.inventory;
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
        }
        List<Integer> best = null;
        for (List<Integer> g : groups.values()) {
            if (best == null || g.size() > best.size()) best = g;
        }
        if (best == null || best.size() < minSlots || best.size() > MAX_SLOTS) return null;
        for (int i : best) {
            Slot s = c.inventorySlots.get(i);
            if (!plainSlot(s) || s.getSlotStackLimit() != 64) return null;
            if (s instanceof SlotItemHandler && !(((SlotItemHandler) s).getItemHandler() instanceof IItemHandlerModifiable)) return null;
        }
        return toArray(best);
    }

    private static int[] toArray(List<Integer> l) {
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }
}
