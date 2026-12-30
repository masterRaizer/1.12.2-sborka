package packfixes;

import com.teammetallurgy.atum.api.recipe.RecipeHandlers;
import com.teammetallurgy.atum.api.recipe.kiln.IKilnRecipe;
import com.teammetallurgy.atum.api.recipe.kiln.KilnRecipe;
import com.teammetallurgy.atum.blocks.machines.tileentity.TileEntityKiln;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Furnace recipes that Atum's kiln left out. Atum names a kiln recipe after the item without its mod, so of two items with
 * the same name (leaves of Forestry and Extra Trees) only one got a recipe. The rest live here and not in Atum's registry:
 * the registry is compared when a player joins, and a client without this fix could not join any more.
 */
public class KilnRecipes {
    private static final List<IKilnRecipe> EXTRA = new ArrayList<>();

    public static void collect() {
        EXTRA.clear();
        for (Map.Entry<ItemStack, ItemStack> smelting : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
            ItemStack input = smelting.getKey(), output = smelting.getValue();
            if (input.isEmpty() || output.isEmpty()) continue;
            ResourceLocation in = input.getItem().getRegistryName(), out = output.getItem().getRegistryName();
            if (in == null || out == null) continue;
            if (TileEntityKiln.canKilnNotSmelt(input) || TileEntityKiln.canKilnNotSmelt(output)) continue;
            if (find(RecipeHandlers.kilnRecipes, input) != null || find(EXTRA, input) != null) continue;
            IKilnRecipe recipe = new KilnRecipe(input, output, FurnaceRecipes.instance().getSmeltingExperience(output));
            recipe.setRegistryName(new ResourceLocation("atum",
                    in.getNamespace() + "_" + in.getPath() + "_" + input.getMetadata() + "_" + out.getPath()));
            EXTRA.add(recipe);
        }
        PackFixes.LOG.info("Atum kiln: {} furnace recipes with a repeated name work again", EXTRA.size());
    }

    public static ItemStack result(ItemStack input) {
        IKilnRecipe recipe = input.isEmpty() ? null : find(EXTRA, input);
        return recipe == null ? ItemStack.EMPTY : recipe.getOutput();
    }

    public static Collection<?> withExtra(Collection<?> recipes) {
        List<Object> all = new ArrayList<>(recipes);
        all.addAll(EXTRA);
        return all;
    }

    /** Compares like TileEntityKiln.compareItemStacks. */
    private static IKilnRecipe find(Iterable<IKilnRecipe> recipes, ItemStack stack) {
        for (IKilnRecipe recipe : recipes) {
            ItemStack input = recipe.getInput().get(0);
            if (input.getItem() == stack.getItem()
                    && (input.getMetadata() == Short.MAX_VALUE || input.getMetadata() == stack.getMetadata())) return recipe;
        }
        return null;
    }
}
