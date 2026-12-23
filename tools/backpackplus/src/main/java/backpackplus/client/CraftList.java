package backpackplus.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;

/** Everything that a crafting table or a furnace can make, with a search that works in small portions. */
final class CraftList {
    private static final long SLICE_NANOS = 12_000_000;

    private static final class Entry {
        final ItemStack stack;
        SearchIndex.Names names;

        Entry(ItemStack stack) {
            this.stack = stack;
        }
    }

    private static List<Entry> all;
    private static String made = "";

    private String query;
    private int at;
    private final List<Entry> hits = new ArrayList<>();
    private List<ItemStack> shown = new ArrayList<>();

    private static List<Entry> all() {
        Collection<ItemStack> smelted = FurnaceRecipes.instance().getSmeltingList().values();
        String now = CraftingManager.REGISTRY.getKeys().size() + "/" + smelted.size() + "/"
            + Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode();
        if (all == null || !now.equals(made)) {
            List<Entry> list = new ArrayList<>();
            Set<String> known = new HashSet<>();
            for (IRecipe recipe : CraftingManager.REGISTRY) {
                if (!recipe.isDynamic() && !recipe.getIngredients().isEmpty()) {
                    add(list, known, recipe.getRecipeOutput());
                }
            }
            smelted.forEach(stack -> add(list, known, stack));
            all = list;
            made = now;
        }
        return all;
    }

    private static void add(List<Entry> list, Set<String> known, ItemStack stack) {
        if (!stack.isEmpty() && known.add(stack.getItem().getRegistryName() + "@" + stack.getMetadata() + stack.getTagCompound())) {
            ItemStack one = stack.copy();
            one.setCount(1);
            list.add(new Entry(one));
        }
    }

    void search(String text) {
        String now = SearchIndex.normal(text);
        if (!now.equals(this.query)) {
            this.query = now;
            this.at = 0;
            this.hits.clear();
        }
    }

    boolean busy() {
        return this.query != null && this.at < all().size();
    }

    /** Continues the search. Returns true when the shown list has changed. */
    boolean work() {
        List<Entry> list = all();
        if (this.query == null || this.at >= list.size()) {
            return false;
        }
        long until = System.nanoTime() + SLICE_NANOS;
        while (this.at < list.size() && System.nanoTime() < until) {
            Entry entry = list.get(this.at++);
            if (!this.query.isEmpty()) {
                if (entry.names == null) {
                    entry.names = new SearchIndex.Names(entry.stack);
                }
                if (!entry.names.match(this.query)) {
                    continue;
                }
            }
            this.hits.add(entry);
        }
        if (this.query.isEmpty() ? this.at < list.size() : this.at < list.size() && this.hits.size() < 40) {
            return false;
        }
        if (!this.query.isEmpty()) {
            this.hits.sort(Comparator.comparingInt(e -> e.names.rank(this.query)));
        }
        List<ItemStack> out = new ArrayList<>(this.hits.size());
        for (Entry entry : this.hits) {
            out.add(entry.stack);
        }
        this.shown = out;
        return true;
    }

    List<ItemStack> shown() {
        return this.shown;
    }
}
