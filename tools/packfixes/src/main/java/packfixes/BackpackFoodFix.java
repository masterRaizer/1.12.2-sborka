package packfixes;

import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Field;

/**
 * Retro Sophisticated Backpacks: the feeding upgrades (basic and advanced) only accept vanilla-style food
 * ({@code instanceof ItemFood}) in their filter slots and when picking what to eat. Artifacts' everlasting food
 * (everlasting porkchop, beef, fish, ...) is a plain Item, so it could not be put into the filter and was never eaten.
 * With this fix the filter slots take it, the load-time filter cleanup keeps it, and the upgrade eats it first
 * (it is not used up: eating returns the same stack). Which items are eaten is still decided by the filter.
 */
public final class BackpackFoodFix {

    /** Config "backpackEverlastingFood". */
    public static volatile boolean enabled = true;

    private static final String EVERLASTING_CLASS = "artifacts.common.item.ItemEverlastingFood";
    private static volatile boolean resolved;
    private static Class<?> everlastingClass;
    private static Field amountField;

    private BackpackFoodFix() {}

    /** Replacement for {@code item instanceof ItemFood} in the feeding upgrade filters. */
    public static boolean isFood(Object item) {
        if (item instanceof ItemFood) return true;
        return enabled && isEverlasting(item);
    }

    /** True for Artifacts everlasting food (only while the fix is enabled). */
    public static boolean isEverlasting(Object item) {
        if (!enabled || item == null) return false;
        resolve();
        boolean ever = everlastingClass != null && everlastingClass.isInstance(item);
        if (ever) PerfFixes.working("backpackEverlastingFood");
        return ever;
    }

    public static boolean isEverlasting(ItemStack stack) {
        return stack != null && !stack.isEmpty() && isEverlasting(stack.getItem());
    }

    /** Hunger points the everlasting item restores (its private "amount" field). */
    public static int healAmount(Item item) {
        resolve();
        try {
            return amountField == null ? 0 : amountField.getInt(item);
        } catch (IllegalAccessException e) {
            return 0;
        }
    }

    private static void resolve() {
        if (resolved) return;
        synchronized (BackpackFoodFix.class) {
            if (resolved) return;
            try {
                Class<?> c = Class.forName(EVERLASTING_CLASS, false, BackpackFoodFix.class.getClassLoader());
                Field f = c.getDeclaredField("amount");
                f.setAccessible(true);
                everlastingClass = c;
                amountField = f;
            } catch (Throwable t) {
                // Artifacts not installed or changed: the fix does nothing
                PackFixes.LOG.info("backpackEverlastingFood: Artifacts everlasting food not found ({})", t.toString());
            }
            resolved = true;
        }
    }
}
