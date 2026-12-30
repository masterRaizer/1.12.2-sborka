package packfixes;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.oredict.OreIngredient;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * Which recipes can match a grid at all. A recipe that needs iron cannot match a grid without iron, so it is skipped.
 * The order of the recipes stays the same, and the recipe itself still decides whether it matches, so the result is the
 * one the full walk gives. Recipes and ingredients with matching rules of their own are never skipped.
 */
final class RecipeIndex {
    private static volatile RecipeIndex current;

    private final int size;
    private final IRecipe[] recipes;
    /** Recipes that are always asked. */
    private final BitSet always = new BitSet();
    private final Map<Item, int[]> byItem = new IdentityHashMap<>();

    /** Null if the recipes cannot be indexed; the caller then walks through all of them. */
    static RecipeIndex get() {
        int now = ForgeRegistries.RECIPES.getKeys().size();
        RecipeIndex index = current;
        if (index == null || index.size != now) {
            synchronized (RecipeIndex.class) {
                index = current;
                if (index == null || index.size != now) {
                    long start = System.nanoTime();
                    index = new RecipeIndex(now);
                    PackFixes.LOG.info("craftingRecipeIndex: {} recipes, {} of them always checked, {} items, {} ms", index.recipes.length,
                            index.always.cardinality(), index.byItem.size(), (System.nanoTime() - start) / 1000000);
                    current = index;
                }
            }
        }
        return index;
    }

    static void reset() {
        current = null;
    }

    private RecipeIndex(int size) {
        this.size = size;
        List<IRecipe> all = new ArrayList<>(size);
        for (IRecipe recipe : CraftingManager.REGISTRY) all.add(recipe);
        recipes = all.toArray(new IRecipe[0]);
        Map<Item, List<Integer>> lists = new IdentityHashMap<>();
        Map<Class<?>, Boolean> plain = new HashMap<>();
        for (int i = 0; i < recipes.length; i++) {
            Set<Item> items = null;
            try {
                if (plain.computeIfAbsent(recipes[i].getClass(), RecipeIndex::needsAllIngredients)) items = rarest(ingredients(recipes[i]));
            } catch (Throwable t) {
                PackFixes.LOG.debug("craftingRecipeIndex: {} is always checked", recipes[i].getRegistryName(), t);
            }
            if (items == null) always.set(i);
            else for (Item item : items) lists.computeIfAbsent(item, k -> new ArrayList<>()).add(i);
        }
        for (Map.Entry<Item, List<Integer>> e : lists.entrySet()) byItem.put(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
    }

    /** Candidates in registry order. */
    Iterator<IRecipe> candidates(InventoryCrafting grid) {
        BitSet set = (BitSet) always.clone();
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            ItemStack stack = grid.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            int[] list = byItem.get(stack.getItem());
            if (list != null) for (int n : list) set.set(n);
        }
        return new Iterator<IRecipe>() {
            private int next = set.nextSetBit(0);

            @Override
            public boolean hasNext() {
                return next >= 0;
            }

            @Override
            public IRecipe next() {
                if (next < 0) throw new NoSuchElementException();
                IRecipe recipe = recipes[next];
                next = set.nextSetBit(next + 1);
                return recipe;
            }
        };
    }

    // ---- what a recipe needs

    private static boolean declaredIn(Class<?> type, Class<?>[] args, String srg, String mcp, String... owners) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if ((m.getName().equals(srg) || m.getName().equals(mcp)) && java.util.Arrays.equals(m.getParameterTypes(), args) && !m.isBridge()) {
                    for (String owner : owners) if (c.getName().equals(owner)) return true;
                    return false;
                }
            }
        }
        return false;
    }

    /** The matching rule is one of those known to ask for every ingredient. */
    private static boolean needsAllIngredients(Class<?> type) {
        if (!declaredIn(type, new Class<?>[]{InventoryCrafting.class, World.class}, "func_77569_a", "matches",
                "net.minecraft.item.crafting.ShapedRecipes", "net.minecraft.item.crafting.ShapelessRecipes",
                "net.minecraftforge.oredict.ShapedOreRecipe", "net.minecraftforge.oredict.ShapelessOreRecipe",
                "shadows.placebo.util.FastShapelessRecipe",
                "crazypants.enderio.base.config.recipes.ShapedRecipe", "crazypants.enderio.base.config.recipes.ShapelessRecipe")) return false;
        return !ShapedOreRecipe.class.isAssignableFrom(type) || declaredIn(type,
                new Class<?>[]{InventoryCrafting.class, int.class, int.class, boolean.class}, "checkMatch", "checkMatch", "net.minecraftforge.oredict.ShapedOreRecipe");
    }

    private static final Field SHAPED_ORE = ReflectionHelper.findField(ShapedOreRecipe.class, "input");
    private static final Field SHAPELESS_ORE = ReflectionHelper.findField(ShapelessOreRecipe.class, "input");
    private static final Field ORES = ReflectionHelper.findField(OreIngredient.class, "ores");
    private static final Field STACKS = stacksField();

    private static Field stacksField() {
        for (Field field : Ingredient.class.getDeclaredFields()) {
            if (field.getType() == ItemStack[].class) {
                field.setAccessible(true);
                return field;
            }
        }
        throw new IllegalStateException("Ingredient has no list of items");
    }

    @SuppressWarnings("unchecked")
    private static List<Ingredient> ingredients(IRecipe recipe) throws IllegalAccessException {
        if (recipe instanceof ShapedRecipes) return ((ShapedRecipes) recipe).recipeItems;
        if (recipe instanceof ShapelessRecipes) return ((ShapelessRecipes) recipe).recipeItems;
        if (recipe instanceof ShapedOreRecipe) return (List<Ingredient>) SHAPED_ORE.get(recipe);
        if (recipe instanceof ShapelessOreRecipe) return (List<Ingredient>) SHAPELESS_ORE.get(recipe);
        return null;
    }

    /** Items of the ingredient with the fewest of them, or null if no ingredient has a plain rule. */
    private static Set<Item> rarest(List<Ingredient> ingredients) throws IllegalAccessException {
        Set<Item> best = null;
        if (ingredients == null) return null;
        for (Ingredient ingredient : ingredients) {
            if (ingredient == Ingredient.EMPTY) continue;
            Set<Item> items = items(ingredient);
            if (items != null && (best == null || items.size() < best.size())) best = items;
        }
        return best;
    }

    private static final Map<Class<?>, Integer> RULES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Null: the rule is not known, or there is nothing the ingredient takes. */
    private static Set<Item> items(Ingredient ingredient) throws IllegalAccessException {
        int rule = RULES.computeIfAbsent(ingredient.getClass(), type -> {
            Class<?>[] stack = {ItemStack.class};
            if (declaredIn(type, stack, "apply", "apply", "net.minecraft.item.crafting.Ingredient")) return 1;
            return declaredIn(type, stack, "apply", "apply", "net.minecraftforge.oredict.OreIngredient") ? 2 : 0;
        });
        if (rule == 0) return null;
        Set<Item> items = new HashSet<>();
        if (rule == 1) for (ItemStack stack : (ItemStack[]) STACKS.get(ingredient)) items.add(item(stack));
        else for (Object stack : (List<?>) ORES.get(ingredient)) items.add(item((ItemStack) stack));
        return items.isEmpty() ? null : items;
    }

    /** The item itself, also for an emptied stack, because an ingredient compares items. */
    private static Item item(ItemStack stack) {
        return stack.getItem();
    }
}
