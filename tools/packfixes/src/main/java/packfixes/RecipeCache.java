package packfixes;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Iterator;
import com.google.common.collect.Iterators;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

/**
 * Remembers which recipe the crafting grid matched. Vanilla walks through all recipes (14 thousand in this pack) several
 * times for every crafted item, so a shift-click on a full stack stopped the server for 3-6 seconds.
 * The remembered recipe is only put in front of the walk: vanilla still checks that it matches, and still walks through
 * all recipes for a grid that was not seen before.
 */
public final class RecipeCache {
    private static final int SIZE = 32;
    private static volatile boolean index = Stalls.recipeIndex;

    public static volatile boolean enabled = true;
    /** Recipes may still change until the game has loaded. */
    private static volatile boolean loaded;
    private static final ThreadLocal<ArrayDeque<Search>> SEARCHES = ThreadLocal.withInitial(ArrayDeque::new);

    static void gameLoaded() {
        loaded = true;
    }

    /** Builds the recipe index before the first crafting. */
    static void prepare() {
        if (!enabled || !loaded || !index) return;
        try {
            RecipeIndex.get();
        } catch (Throwable t) {
            index = false;
            PackFixes.LOG.warn("craftingRecipeIndex switched itself off", t);
        }
    }

    public static Iterator<?> recipes(InventoryCrafting grid, Iterator<?> all) {
        if (!enabled || !loaded) return all;
        ArrayDeque<Search> searches = SEARCHES.get();
        for (Iterator<Search> it = searches.iterator(); it.hasNext(); ) {
            Search search = it.next();
            if (!search.sameGrid(grid)) continue;
            it.remove();
            if (!search.found()) break;
            searches.addFirst(search);
            PerfFixes.working("craftingRecipeCache");
            return Iterators.concat(Collections.singleton(search.last).iterator(), all);
        }
        if (index) {
            try {
                all = RecipeIndex.get().candidates(grid);
            } catch (Throwable t) {
                index = false;
                PackFixes.LOG.error("craftingRecipeIndex is off, all recipes are walked through as before", t);
            }
        }
        Search search = new Search(grid, all);
        searches.addFirst(search);
        if (searches.size() > SIZE) searches.removeLast();
        return search;
    }

    /** One walk through the recipes. The caller stops at the first match, so that is the last recipe it has taken. */
    private static final class Search implements Iterator<Object> {
        private final int width;
        private final ItemStack[] grid;
        private Iterator<?> all;
        private Object last;
        private boolean exhausted;

        Search(InventoryCrafting crafting, Iterator<?> all) {
            this.all = all;
            width = crafting.getWidth();
            grid = new ItemStack[crafting.getSizeInventory()];
            for (int i = 0; i < grid.length; i++) grid[i] = crafting.getStackInSlot(i).copy();
        }

        @Override
        public boolean hasNext() {
            boolean more = all.hasNext();
            if (!more) exhausted = true;
            return more;
        }

        @Override
        public Object next() {
            last = all.next();
            return last;
        }

        boolean found() {
            all = null;
            return !exhausted && last != null;
        }

        /** Same items, damage and NBT. The amount matters only as "one" or "more", some recipes ask for that. */
        boolean sameGrid(InventoryCrafting crafting) {
            if (crafting.getSizeInventory() != grid.length || crafting.getWidth() != width) return false;
            for (int i = 0; i < grid.length; i++) {
                ItemStack now = crafting.getStackInSlot(i);
                ItemStack then = grid[i];
                if (now.isEmpty() != then.isEmpty()) return false;
                if (now.isEmpty()) continue;
                if (now.getItem() != then.getItem() || now.getItemDamage() != then.getItemDamage()
                        || (now.getCount() > 1) != (then.getCount() > 1)
                        || !ItemStack.areItemStackTagsEqual(now, then)) return false;
            }
            return true;
        }
    }

    private RecipeCache() {}
}
