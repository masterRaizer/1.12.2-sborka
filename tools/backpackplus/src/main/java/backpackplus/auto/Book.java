package backpackplus.auto;

import backpackplus.BackpackPlus;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.oredict.OreDictionary;

/**
 * All crafting table and furnace recipes in plain numbers. Built on the server thread in small portions;
 * after that the planner thread only reads the arrays it was given.
 */
final class Book {
    static final int WILD = OreDictionary.WILDCARD_VALUE;
    private static final int MAX_ROOTS = 300;
    /** Uses of a crafting tool that never wears out. */
    static final int ENDLESS = Integer.MAX_VALUE;

    private static final java.util.Set<String> RAW = new java.util.HashSet<>(Arrays.asList("logWood", "treeLeaves", "treeSapling", "cobblestone",
        "sand", "gravel", "dirt", "grass", "obsidian", "netherrack", "endstone", "string", "leather", "feather", "bone", "egg", "slimeball", "gunpowder", "enderpearl"));

    static final class Recipe {
        int out, outCount;
        /** Ingredient numbers by place, -1 = empty place. */
        int[] places;
        /** Grid width, 0 = unknown. */
        int width;
        /** null = furnace. */
        IRecipe recipe;
        /** Set when the real recipe disagrees with the book. */
        volatile boolean bad;
        /** Set when the recipe keeps nothing of a tool that other recipes give back. */
        volatile boolean eatsTools;
        /** Made by a machine: only shows what to get, never carried out here. */
        boolean machine;
        /** Distinct ingredients and how many of each one craft takes. */
        int[] parts, amounts;
        /** Of one craft, known when the book is ready. */
        float price;

        /** What so many items really cost: a recipe for four is a waste when one is needed. */
        float priceFor(long items) {
            return this.price * ((items + this.outCount - 1) / this.outCount);
        }
    }

    private static final class Key {
        final Item item;
        final int meta;
        final NBTTagCompound tag;

        Key(Item item, int meta, NBTTagCompound tag) {
            this.item = item;
            this.meta = meta;
            this.tag = tag;
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(this.item) * 31 + this.meta) * 31 + (this.tag == null ? 0 : this.tag.hashCode());
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key && ((Key) o).item == this.item && ((Key) o).meta == this.meta && Objects.equals(((Key) o).tag, this.tag);
        }
    }

    private final Map<Key, Integer> ids = new HashMap<>();
    ItemStack[] protos = new ItemStack[4096];
    int size;
    /** What stays after crafting with this item: -1 nothing, else an id. -2 = not asked yet. */
    int[] left = new int[4096];
    /** Uses of a crafting tool, 0 = not a tool. */
    int[] uses = new int[4096];

    final List<Recipe> recipes = new ArrayList<>();
    final List<int[]> ingredients = new ArrayList<>();
    private final List<Ingredient> sources = new ArrayList<>();
    private final Map<List<Integer>, Integer> ingredientIds = new HashMap<>();
    private final IdentityHashMap<Ingredient, Integer> known = new IdentityHashMap<>();
    /** Ingredients that take an item without listing it, asked once per item. */
    final Map<Integer, int[]> extraOf = new HashMap<>();
    final Map<Item, IntArrayList> ingredientsOf = new IdentityHashMap<>();

    /** Filled at the end: recipes by output id. */
    Recipe[][] byOut;
    /** Rough price of getting one item from nothing, and the recipe that gives it (null = get the item itself). */
    float[] cost;
    Recipe[] best;
    /** Everything is counted; may be set by another thread. */
    volatile boolean ready;
    /** All recipes are read, {@link #arrange} may start. */
    boolean read;
    int coal;
    /** Price of finding an item, infinite when it is normally crafted. */
    private float[] found = new float[4096];
    /** Ingots, gems and dusts. */
    private boolean[] metal = new boolean[4096];
    /** Never looked for in machines: ores, vanilla things and what grows or is dug. */
    private boolean[] raw = new boolean[4096];
    private int scanned;
    private Ways ways;

    private final Iterator<IRecipe> todo;
    private Iterator<Map.Entry<ItemStack, ItemStack>> smelting;
    private final java.util.Set<Integer> natural = new java.util.HashSet<>(), notNatural = new java.util.HashSet<>();
    private final int total;
    private int done;

    Book() {
        List<IRecipe> all = new ArrayList<>();
        CraftingManager.REGISTRY.forEach(all::add);
        this.todo = all.iterator();
        Map<ItemStack, ItemStack> smelt = FurnaceRecipes.instance().getSmeltingList();
        this.smelting = new ArrayList<>(smelt.entrySet()).iterator();
        this.total = Math.max(1, all.size() + smelt.size());
    }

    int percent() {
        return this.ready ? 100 : (int) (this.done * 99L / this.total);
    }

    /** Works until the given moment. Returns true when everything is read. */
    boolean build(long until) {
        while (!this.read && System.nanoTime() < until) {
            this.done++;
            try {
                if (this.todo.hasNext()) {
                    this.table(this.todo.next());
                } else if (this.smelting.hasNext()) {
                    this.furnace(this.smelting.next());
                } else if (this.scanned == 0) {
                    this.coal = this.intern(new ItemStack(Items.COAL));
                    this.group();
                    this.scan(this.scanned++);
                } else if (this.scanned < this.size) {
                    this.scan(this.scanned++);
                } else {
                    this.read = true;
                }
            } catch (RuntimeException | LinkageError e) {
                BackpackPlus.LOG.debug("Recipe skipped by the autocrafter", e);
            }
        }
        return this.read;
    }

    private void table(IRecipe recipe) {
        ItemStack out = recipe.getRecipeOutput();
        NonNullList<Ingredient> parts = recipe.getIngredients();
        if (out.isEmpty() || recipe.isDynamic() || parts.isEmpty() || parts.size() > 9 || !recipe.canFit(3, 3)) {
            return;
        }
        int[] places = new int[parts.size()];
        boolean any = false;
        for (int i = 0; i < places.length; i++) {
            Ingredient part = parts.get(i);
            places[i] = part == Ingredient.EMPTY ? -1 : this.ingredient(part);
            if (places[i] == -2) {
                return;
            }
            any |= places[i] >= 0;
        }
        if (any) {
            this.add(recipe, out, places, recipe instanceof IShapedRecipe ? ((IShapedRecipe) recipe).getRecipeWidth() : 0);
        }
    }

    private void furnace(Map.Entry<ItemStack, ItemStack> entry) {
        ItemStack in = entry.getKey(), out = entry.getValue();
        if (in.isEmpty() || out.isEmpty() || in.isItemStackDamageable()) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        expand(in, stacks);
        IntArrayList accepted = new IntArrayList();
        for (ItemStack stack : stacks) {
            int id = this.intern(stack);
            this.oreDrop(stack, id);
            // several entries may cover one item, the furnace uses only one of them
            ItemStack real = FurnaceRecipes.instance().getSmeltingResult(this.protos[id]);
            if (ItemStack.areItemStacksEqual(real, out)) {
                accepted.add(id);
            }
        }
        if (!accepted.isEmpty()) {
            this.add(null, out, new int[] {this.ingredient(accepted.toIntArray(), null)}, 1);
        }
    }

    private static boolean isOre(ItemStack stack) {
        for (int name : OreDictionary.getOreIDs(stack)) {
            if (OreDictionary.getOreName(name).startsWith("ore")) {
                return true;
            }
        }
        return false;
    }

    /** Diamond ore gives diamonds when mined, so the goal must ask for diamonds and not for the ore block. */
    private void oreDrop(ItemStack stack, int id) {
        if (!(stack.getItem() instanceof ItemBlock)) {
            return;
        }
        if (!isOre(stack)) {
            return;
        }
        try {
            Block block = ((ItemBlock) stack.getItem()).getBlock();
            IBlockState state = block.getStateFromMeta(stack.getItem().getMetadata(stack.getMetadata()));
            Item drop = block.getItemDropped(state, new Random(0), 0);
            if (drop != Items.AIR && drop != stack.getItem()) {
                this.natural.add(this.intern(new ItemStack(drop, 1, block.damageDropped(state))));
                this.notNatural.add(id);
            }
        } catch (RuntimeException e) {
            // the ore is then treated as an ordinary block
        }
    }

    private void add(IRecipe source, ItemStack out, int[] places, int width) {
        Recipe r = new Recipe();
        r.recipe = source;
        r.out = this.intern(out);
        r.outCount = Math.max(1, out.getCount());
        r.places = places;
        r.width = width;
        IntArrayList parts = new IntArrayList(), amounts = new IntArrayList();
        for (int place : places) {
            if (place < 0) {
                continue;
            }
            int at = parts.indexOf(place);
            if (at < 0) {
                parts.add(place);
                amounts.add(1);
            } else {
                amounts.set(at, amounts.getInt(at) + 1);
            }
        }
        r.parts = parts.toIntArray();
        r.amounts = amounts.toIntArray();
        this.recipes.add(r);
    }

    private static void expand(ItemStack stack, List<ItemStack> out) {
        if (stack.getMetadata() != WILD) {
            out.add(stack);
        } else if (stack.getItem().getHasSubtypes()) {
            NonNullList<ItemStack> all = NonNullList.create();
            stack.getItem().getSubItems(CreativeTabs.SEARCH, all);
            all.stream().filter(s -> !s.hasTagCompound()).forEach(out::add);
        } else {
            out.add(new ItemStack(stack.getItem(), 1, 0));
        }
    }

    /** -2 = nothing fits this ingredient. */
    private int ingredient(Ingredient part) {
        Integer old = this.known.get(part);
        if (old != null) {
            return old;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : part.getMatchingStacks()) {
            if (!stack.isEmpty()) {
                expand(stack, stacks);
            }
        }
        int id = stacks.isEmpty() ? -2 : this.ingredient(stacks.stream().mapToInt(this::intern).distinct().toArray(), part);
        this.known.put(part, id);
        return id;
    }

    private int ingredient(int[] accepted, Ingredient source) {
        List<Integer> key = new ArrayList<>(accepted.length + 1);
        key.add(source == null ? 0 : System.identityHashCode(source.getClass()));
        for (int id : accepted) {
            key.add(id);
        }
        Integer old = this.ingredientIds.get(key);
        if (old != null) {
            return old;
        }
        int id = this.ingredients.size();
        this.ingredients.add(accepted);
        this.sources.add(source);
        this.ingredientIds.put(key, id);
        for (int a : accepted) {
            IntArrayList list = this.ingredientsOf.computeIfAbsent(this.protos[a].getItem(), k -> new IntArrayList());
            if (!list.contains(id)) {
                list.add(id);
            }
        }
        return id;
    }

    /** May this stored stack go into the ingredient although the recipe does not list it exactly? */
    boolean fits(int ingredient, ItemStack stack) {
        Ingredient source = this.sources.get(ingredient);
        try {
            return source != null && source.apply(stack);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Like intern, but never learns new items: for stacks named by a client. */
    int find(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        Integer id = stack.isEmpty() ? null : this.ids.get(new Key(stack.getItem(), stack.getMetadata(), tag == null || tag.isEmpty() ? null : tag));
        return id == null ? -1 : id;
    }

    int intern(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.isEmpty()) {
            tag = null;
        }
        Key key = new Key(stack.getItem(), stack.getMetadata(), tag);
        Integer old = this.ids.get(key);
        if (old != null) {
            return old;
        }
        int id = this.size;
        if (id == this.protos.length) {
            this.protos = Arrays.copyOf(this.protos, id * 2);
            this.left = Arrays.copyOf(this.left, id * 2);
            this.uses = Arrays.copyOf(this.uses, id * 2);
        }
        ItemStack proto = new ItemStack(key.item, 1, key.meta);
        if (tag != null) {
            tag = tag.copy();
            proto.setTagCompound(tag);
        }
        this.protos[id] = proto;
        this.left[id] = -2;
        this.size++;
        this.ids.put(new Key(key.item, key.meta, tag), id);
        return id;
    }

    /** Counts the uses by wearing a copy out: tools differ in whether the last point of durability counts. */
    private static int lasts(ItemStack tool, int guess) {
        if (guess > 2000) {
            return guess - 1;
        }
        ItemStack now = tool.copy();
        int uses = 0;
        while (uses <= guess + 1 && !now.isEmpty() && now.getItem() == tool.getItem()) {
            now = ForgeHooks.getContainerItem(now.copy());
            uses++;
        }
        return uses;
    }

    /** Asks the item what stays in the grid after one craft. */
    void leftover(int id) {
        if (this.left[id] != -2) {
            return;
        }
        this.left[id] = -1;
        ItemStack proto = this.protos[id];
        try {
            if (!proto.getItem().hasContainerItem(proto)) {
                return;
            }
            ItemStack rest = ForgeHooks.getContainerItem(proto.copy());
            if (rest.getItem() == proto.getItem()) {
                int wear = rest.getMetadata() - proto.getMetadata();
                if (wear <= 0 || !proto.isItemStackDamageable()) {
                    this.uses[id] = ENDLESS;
                } else {
                    this.uses[id] = lasts(proto, Math.max(1, (proto.getMaxDamage() - proto.getMetadata()) / wear));
                }
                this.left[id] = id;
            } else if (rest.isEmpty()) {
                // a tool on its last use
                if (proto.isItemStackDamageable()) {
                    this.uses[id] = 1;
                    this.left[id] = id;
                }
            } else {
                int other = this.intern(rest);
                this.left[id] = other;
            }
        } catch (RuntimeException e) {
            // counts as an item without leftovers, the real recipe is checked before crafting anyway
        }
    }

    private final List<List<Recipe>> by = new ArrayList<>();

    private void group() {
        for (Recipe r : this.recipes) {
            while (this.by.size() <= r.out) {
                this.by.add(null);
            }
            if (this.by.get(r.out) == null) {
                this.by.set(r.out, new ArrayList<>(2));
            }
            this.by.get(r.out).add(r);
        }
    }

    /** Asks the game about one item; may add new ones (an empty bucket). */
    private void scan(int id) {
        if (id == this.found.length) {
            this.found = Arrays.copyOf(this.found, id * 2);
            this.metal = Arrays.copyOf(this.metal, id * 2);
            this.raw = Arrays.copyOf(this.raw, id * 2);
        }
        this.leftover(id);
        ItemStack stack = this.protos[id];
        // of equal things the goal names the vanilla one
        boolean vanilla = vanilla(stack), block = stack.getItem() instanceof ItemBlock, substitute = false, raw = false;
        for (int ore : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(ore);
            raw |= RAW.contains(name) && (vanilla || !name.equals("string")) || name.startsWith("crop") || name.startsWith("ore") && !block;
            this.metal[id] |= name.startsWith("ingot") || name.startsWith("gem") || name.startsWith("dust") && !name.startsWith("dustTiny");
            // a decorative iron block is not what one looks for when there is no iron
            if (!vanilla && !substitute) {
                for (ItemStack other : OreDictionary.getOres(name, false)) {
                    substitute |= vanilla(other);
                }
            }
        }
        this.raw[id] = vanilla || raw || this.natural.contains(id) || this.notNatural.contains(id) || block && isOre(stack);
        if (stack.getItem() == Items.POTIONITEM) {
            // a bucket is the usual way to bring water
            this.found[id] = 20;
        } else if (this.notNatural.contains(id)) {
            this.found[id] = 50;
        } else if (this.natural.contains(id) || raw) {
            this.found[id] = vanilla ? 1 : 1.05F;
        } else if (id < this.by.size() && this.by.get(id) != null) {
            this.found[id] = Float.POSITIVE_INFINITY;
        } else {
            this.found[id] = (stack.isItemStackDamageable() ? 100 : vanilla ? block ? 1 : 2 : block ? 3 : 4) * (substitute ? 30 : 1);
        }
    }

    /** Learns and prices an item named by a machine recipe. Server thread, after the book is ready. */
    int price(ItemStack stack, Fluid fluid) {
        int id = this.intern(stack);
        while (this.scanned < this.size) {
            this.scan(this.scanned++);
        }
        if (fluid != null) {
            this.found[id] = 0.01F;
            this.raw[id] = fluid == FluidRegistry.LAVA || fluid == FluidRegistry.WATER;
        }
        return id;
    }

    /** Prices of the items as they are found, for those that no recipe of the book makes. */
    float[] prices() {
        while (this.scanned < this.size) {
            this.scan(this.scanned++);
        }
        return Arrays.copyOf(this.found, this.size);
    }

    boolean raw(int id) {
        return this.raw[id];
    }

    float found(int id) {
        return this.found[id];
    }

    /** Without machines. */
    Ways ways() {
        if (this.ways == null) {
            this.ways = new Ways(this);
        }
        return this.ways;
    }

    /** Dug, grown or dropped: the goal stops here even if some recipe makes it out of something cheaper. */
    boolean plain(int id) {
        return this.found[id] <= 1.05F && this.raw[id];
    }

    private static boolean vanilla(ItemStack stack) {
        return stack.getItem().getRegistryName() != null && "minecraft".equals(stack.getItem().getRegistryName().getNamespace());
    }

    /** The long part of the work. Only numbers, so it runs outside the server thread. */
    void arrange() {
        long start = System.nanoTime();
        this.byOut = new Recipe[this.size][];
        this.cost = Arrays.copyOf(this.found, this.size);
        this.best = new Recipe[this.size];
        for (int i = 0; i < this.by.size(); i++) {
            if (this.by.get(i) != null) {
                this.byOut[i] = this.by.get(i).toArray(new Recipe[0]);
            }
        }
        this.settle();
        // what is left can only be made from itself (ingot, block, ingot): get the item most other things need
        for (int root, n = 0; n < MAX_ROOTS && (root = this.root()) >= 0; n++) {
            this.cost[root] = 20;
            this.settle();
        }
        for (int i = 0; i < this.size; i++) {
            if (this.cost[i] == Float.POSITIVE_INFINITY) {
                this.cost[i] = 20;
            }
        }
        this.settle();
        for (Recipe[] list : this.byOut) {
            if (list != null) {
                Arrays.sort(list, (a, b) -> Float.compare(this.price(a), this.price(b)));
            }
        }
        for (Recipe r : this.recipes) {
            r.price = this.price(r) * r.outCount;
        }
        this.ready = true;
        BackpackPlus.LOG.info("Autocrafter: {} recipes, {} items, sorted in {} ms", this.recipes.size(), this.size, (System.nanoTime() - start) / 1_000_000);
    }

    /** The unresolved item that most other unresolved items are made from, ingots and gems first; -1 = none. */
    private int root() {
        int[] score = new int[this.size];
        int at = -1;
        for (Recipe r : this.recipes) {
            if (this.cost[r.out] != Float.POSITIVE_INFINITY) {
                continue;
            }
            for (int part : r.parts) {
                int[] accepted = this.ingredients.get(part);
                boolean open = true;
                for (int id : accepted) {
                    open &= this.cost[id] == Float.POSITIVE_INFINITY && id != r.out;
                }
                for (int id : accepted) {
                    if (open) {
                        score[id] += 1;
                    }
                }
            }
        }
        for (int id = 0; id < this.size; id++) {
            if (score[id] > 0) {
                if (this.metal[id]) {
                    score[id] += 1000;
                }
                if (at < 0 || score[id] > score[at]) {
                    at = id;
                }
            }
        }
        return at;
    }

    private void settle() {
        for (int round = 0; round < 64; round++) {
            boolean changed = false;
            for (Recipe r : this.recipes) {
                float price = this.price(r);
                if (price < this.cost[r.out] * 0.999F) {
                    this.cost[r.out] = price;
                    this.best[r.out] = r;
                    changed = true;
                }
            }
            if (!changed) {
                return;
            }
        }
    }

    /** Price of one item made by this recipe. */
    float price(Recipe r) {
        float sum = 0.05F;
        for (int i = 0; i < r.parts.length; i++) {
            float min = Float.POSITIVE_INFINITY;
            for (int id : this.ingredients.get(r.parts[i])) {
                float one = this.cost[id];
                if (this.uses[id] > 1) {
                    one *= 0.1F;
                }
                min = Math.min(min, one);
            }
            sum += min * r.amounts[i];
        }
        return sum / r.outCount + 0.01F;
    }

    Recipe[] recipesFor(int id) {
        Recipe[] list = id < this.byOut.length ? this.byOut[id] : null;
        return list == null ? new Recipe[0] : list;
    }
}
