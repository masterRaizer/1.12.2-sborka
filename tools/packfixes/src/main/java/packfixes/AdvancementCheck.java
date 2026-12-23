package packfixes;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.ICriterionInstance;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Cheap pre-check for the "inventory changed" advancement trigger. Vanilla walks the whole inventory once for every
 * advancement the player has not earned yet, each time a slot changes (a tool loses durability, a backpack picks an
 * item up). With the pack's thousands of recipe advancements that is 10+ ms per changed slot.
 *
 * The pre-check only says "certainly not": the advancement asks for an item (and metadata) that is not in the
 * inventory at all. Everything else still goes through the vanilla test, so the same advancements are granted.
 * Vanilla predicates only; other mods' predicate classes (ore dictionary, ...) are never skipped.
 */
public final class AdvancementCheck {
    public static volatile boolean enabled = true;

    private static final Field PREDICATES = field(InventoryChangeTrigger.Instance.class, ItemPredicate[].class);
    private static final Field ITEM = field(ItemPredicate.class, Item.class);
    private static final Field METADATA = field(ItemPredicate.class, Integer.class);
    private static final Object[] ANYTHING = new Object[0];

    /** Item, metadata (Integer or null) pairs every one of which the inventory must hold; per criterion. */
    private final Map<Object, Object[]> needs = new IdentityHashMap<>();
    /** Criteria listeners by the first item they ask for; null when it must be built again. */
    private Map<Item, List<Object>> byItem;
    /** Listeners that ask for no particular item: always tested. */
    private final List<Object> always = new ArrayList<>();
    private final Map<Item, List<ItemStack>> held = new IdentityHashMap<>();

    /**
     * The listeners worth testing: those that ask for an item the inventory holds, and those that ask for none.
     * Takes stock of the inventory for {@link #hopeless}.
     */
    public Iterator<Object> candidates(Collection<?> listeners, InventoryPlayer inventory) {
        if (byItem == null) {
            index(listeners);
        }
        held.clear();
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                held.computeIfAbsent(stack.getItem(), ignored -> new ArrayList<>(2)).add(stack);
            }
        }
        List<Object> found = new ArrayList<>(always);
        for (Item item : held.keySet()) {
            List<Object> asking = byItem.get(item);
            if (asking != null) {
                found.addAll(asking);
            }
        }
        PerfFixes.working("fastInventoryAdvancements");
        return found.iterator();
    }

    /** True when the vanilla test could only answer false. */
    public boolean hopeless(ICriterionInstance criterion) {
        Object[] need = needs.get(criterion);
        if (need == null) {
            return false;
        }
        for (int i = 0; i < need.length; i += 2) {
            List<ItemStack> stacks = held.get(need[i]);
            if (stacks == null || !hasMetadata(stacks, (Integer) need[i + 1])) {
                return true;
            }
        }
        return false;
    }

    /** Lets go of the item stacks after the test. */
    public void end() {
        held.clear();
    }

    /** The player gained or lost listeners: build the index again at the next test. */
    public void listenersChanged() {
        byItem = null;
    }

    private void index(Collection<?> listeners) {
        byItem = new IdentityHashMap<>();
        always.clear();
        needs.clear();
        for (Object listener : listeners) {
            ICriterionInstance criterion = ((ICriterionTrigger.Listener<?>) listener).getCriterionInstance();
            Object[] need = read(criterion);
            needs.put(criterion, need);
            if (need.length == 0) {
                always.add(listener);
            } else {
                byItem.computeIfAbsent((Item) need[0], ignored -> new ArrayList<>(2)).add(listener);
            }
        }
    }

    public static boolean usable() {
        return enabled && PREDICATES != null && ITEM != null && METADATA != null;
    }

    private static boolean hasMetadata(List<ItemStack> stacks, Integer metadata) {
        if (metadata == null) {
            return true;
        }
        for (ItemStack stack : stacks) {
            if (stack.getMetadata() == metadata) {
                return true;
            }
        }
        return false;
    }

    private static Object[] read(ICriterionInstance criterion) {
        if (criterion.getClass() != InventoryChangeTrigger.Instance.class) {
            return ANYTHING;
        }
        try {
            List<Object> need = new ArrayList<>();
            for (ItemPredicate predicate : (ItemPredicate[]) PREDICATES.get(criterion)) {
                if (predicate.getClass() == ItemPredicate.class && ITEM.get(predicate) != null) {
                    need.add(ITEM.get(predicate));
                    need.add(METADATA.get(predicate));
                }
            }
            return need.isEmpty() ? ANYTHING : need.toArray();
        } catch (IllegalAccessException e) {
            return ANYTHING;
        }
    }

    /** By type, so it does not depend on the field names. Null when the class does not look like vanilla. */
    private static Field field(Class<?> owner, Class<?> type) {
        Field found = null;
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() == type && !Modifier.isStatic(field.getModifiers())) {
                if (found != null) {
                    return null;
                }
                found = field;
            }
        }
        if (found != null) {
            found.setAccessible(true);
        }
        return found;
    }
}
