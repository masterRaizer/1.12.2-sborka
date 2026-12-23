package backpackplus.client;

import java.util.List;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.VanillaRecipeCategoryUid;
import net.minecraft.item.ItemStack;

@JEIPlugin
public class JeiMachines implements IModPlugin {
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IRecipeRegistry recipes = runtime.getRecipeRegistry();
        MachineHint.source(stack -> machine(recipes, stack));
    }

    @SuppressWarnings("rawtypes")
    private static String machine(IRecipeRegistry recipes, ItemStack stack) {
        List<IRecipeCategory> all = recipes.getRecipeCategories(recipes.createFocus(IFocus.Mode.OUTPUT, stack));
        String found = "";
        for (IRecipeCategory category : all) {
            String id = category.getUid();
            if (id.startsWith("jeresources")) {
                // it lies in the ground or drops from mobs
                return "";
            }
            if (found.isEmpty() && !id.equals(VanillaRecipeCategoryUid.CRAFTING) && !id.equals(VanillaRecipeCategoryUid.SMELTING)
                && !id.equals(VanillaRecipeCategoryUid.INFORMATION) && !id.equals(VanillaRecipeCategoryUid.ANVIL) && !id.equals(VanillaRecipeCategoryUid.FUEL)
                && !id.startsWith("howtoget")) {
                found = category.getTitle();
            }
        }
        return found;
    }
}
