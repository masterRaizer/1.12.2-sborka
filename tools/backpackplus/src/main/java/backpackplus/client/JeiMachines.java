package backpackplus.client;

import backpackplus.BackpackPlus;
import backpackplus.auto.Net;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.IStackHelper;
import mezz.jei.api.recipe.VanillaRecipeCategoryUid;
import mezz.jei.ingredients.Ingredients;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.oredict.OreDictionary;

/** Reads the recipes of machines out of JEI. */
@JEIPlugin
public class JeiMachines implements IModPlugin {
    private static final int MAX_WAYS = 40, WAYS_OF_ONE = 8, MAX_KINDS = 12, MAX_PARTS = 16;
    /** Lists that only name an item: quests, tool parts, decorative variants. */
    private static final Pattern NOT_MACHINES = Pattern.compile("^(howtoget|jeresources|ftbquests|tinkersjei)|chisel");
    private static final Pattern MATERIAL = Pattern.compile("^(dust|ingot|gem|plate|gear|block|nugget|crystal|stick|rod)[A-Z]");
    /** Moulds and presses stand in the recipe like materials, but stay in the machine. */
    private static final Pattern KEPT = Pattern.compile("mou?ld|(?<!com|ex)press(?!ure|ed)|cast(?!le|er|ing)|geardie|template", Pattern.CASE_INSENSITIVE);

    private static IStackHelper helper;

    @Override
    public void register(IModRegistry registry) {
        helper = registry.getJeiHelpers().getStackHelper();
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IRecipeRegistry recipes = runtime.getRecipeRegistry();
        MachineHint.source(stack -> machine(recipes, stack), stack -> hint(recipes, stack));
    }

    /** It lies in the ground, grows or drops from mobs. */
    private static boolean natural(String id) {
        return id.equals("jeresources.worldgen") || id.equals("jeresources.mob") || id.equals("jeresources.plant");
    }

    private static boolean isMachine(String id) {
        return !id.equals(VanillaRecipeCategoryUid.CRAFTING) && !id.equals(VanillaRecipeCategoryUid.SMELTING) && !id.equals(VanillaRecipeCategoryUid.INFORMATION)
            && !id.equals(VanillaRecipeCategoryUid.ANVIL) && !id.equals(VanillaRecipeCategoryUid.FUEL) && !NOT_MACHINES.matcher(id).find();
    }

    @SuppressWarnings("rawtypes")
    private static String machine(IRecipeRegistry recipes, ItemStack stack) {
        String found = "";
        for (IRecipeCategory category : recipes.getRecipeCategories(recipes.createFocus(IFocus.Mode.OUTPUT, stack))) {
            if (natural(category.getUid())) {
                return "";
            }
            if (found.isEmpty() && isMachine(category.getUid())) {
                found = category.getTitle();
            }
        }
        return found;
    }

    /** null = nothing to tell: the item is simply found in the world. */
    private static Net.Hint hint(IRecipeRegistry recipes, ItemStack stack) {
        Net.Hint hint = new Net.Hint(stack);
        if (!collect(recipes, stack, hint)) {
            return null;
        }
        if (hint.ways.isEmpty() && Net.fluidOf(stack) == null) {
            // the pack keeps one dust of many, but the machines may be shown with another one
            for (int ore : OreDictionary.getOreIDs(stack)) {
                String name = OreDictionary.getOreName(ore);
                if (MATERIAL.matcher(name).find()) {
                    for (ItemStack other : OreDictionary.getOres(name, false)) {
                        if (hint.ways.size() < MAX_WAYS && other.getMetadata() != OreDictionary.WILDCARD_VALUE) {
                            collect(recipes, other, hint);
                        }
                    }
                }
            }
        }
        return hint;
    }

    /** False = the item is found in the world. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean collect(IRecipeRegistry recipes, ItemStack stack, Net.Hint hint) {
        Fluid fluid = Net.fluidOf(stack);
        IFocus<?> focus = fluid == null ? recipes.createFocus(IFocus.Mode.OUTPUT, stack)
            : recipes.createFocus(IFocus.Mode.OUTPUT, new FluidStack(fluid, Fluid.BUCKET_VOLUME));
        List<IRecipeCategory> categories = recipes.getRecipeCategories(focus);
        for (IRecipeCategory category : categories) {
            if (natural(category.getUid())) {
                return false;
            }
        }
        Set<String> seen = new HashSet<>();
        for (IRecipeCategory category : categories) {
            if (!isMachine(category.getUid())) {
                continue;
            }
            int before = hint.ways.size();
            for (IRecipeWrapper wrapper : (List<IRecipeWrapper>) recipes.getRecipeWrappers(category, focus)) {
                if (hint.ways.size() >= MAX_WAYS || hint.ways.size() - before >= WAYS_OF_ONE) {
                    break;
                }
                try {
                    Net.Way way = way(wrapper, stack, fluid);
                    if (way != null && seen.add(way.toString())) {
                        hint.ways.add(way);
                    }
                } catch (RuntimeException | LinkageError e) {
                    // a recipe that JEI could not show either
                    BackpackPlus.LOG.debug("Machine recipe skipped", e);
                }
            }
        }
        return true;
    }

    private static Net.Way way(IRecipeWrapper wrapper, ItemStack stack, Fluid fluid) {
        Ingredients all = new Ingredients();
        wrapper.getIngredients(all);
        Net.Way way = new Net.Way();
        List<List<ItemStack>> items = all.getOutputs(VanillaTypes.ITEM);
        int at = -1, of = 0;
        if (fluid == null) {
            // by-products come after the main one and only by chance
            List<ItemStack> main = items.isEmpty() ? null : items.get(0);
            for (int i = 0; main != null && i < main.size() && at < 0; i++) {
                if (main.get(i) != null && main.get(i).getItem() == stack.getItem() && helper.isEquivalent(main.get(i), stack)) {
                    at = i;
                    of = main.size();
                    way.count = main.get(i).getCount();
                }
            }
        } else {
            List<List<FluidStack>> fluids = all.getOutputs(VanillaTypes.FLUID);
            if (!fluids.isEmpty() && !fluids.get(0).isEmpty() && fluids.get(0).get(0) != null && fluids.get(0).get(0).getFluid() == fluid) {
                at = 0;
                way.count = fluids.get(0).get(0).amount;
            }
        }
        if (at < 0 || way.count <= 0) {
            return null;
        }
        for (List<ItemStack> slot : all.getInputs(VanillaTypes.ITEM)) {
            // a list that turns together with the output
            List<ItemStack> now = of > 1 && slot.size() == of ? Collections.singletonList(slot.get(at)) : slot;
            Net.Part part = new Net.Part();
            for (ItemStack one : now) {
                if (one != null && !one.isEmpty() && part.stacks.size() < MAX_KINDS) {
                    ItemStack kind = one.copy();
                    if (part.stacks.isEmpty()) {
                        part.amount = one.getCount();
                    }
                    kind.setCount(1);
                    if (kind.getMetadata() == OreDictionary.WILDCARD_VALUE) {
                        kind.setItemDamage(0);
                    }
                    if (kind.hasTagCompound() && kind.getTagCompound().hasKey("Material")) {
                        // parts of Tinkers tools, melted down
                        return null;
                    }
                    part.stacks.add(kind);
                }
            }
            if (!part.stacks.isEmpty()) {
                if (fluid != null && FluidUtil.getFluidContained(part.stacks.get(0)) != null) {
                    // poured out of a can
                    return null;
                }
                if (!kept(part.stacks.get(0))) {
                    add(way, part);
                }
            }
        }
        for (List<FluidStack> slot : all.getInputs(VanillaTypes.FLUID)) {
            FluidStack one = slot.isEmpty() ? null : slot.get(0);
            // water is everywhere
            if (one != null && one.amount > 0 && one.getFluid() != FluidRegistry.WATER) {
                Net.Part part = new Net.Part();
                part.stacks.add(Net.Hint.fluid(one.getFluid()));
                part.amount = one.amount;
                add(way, part);
            }
        }
        return way.parts.isEmpty() || way.parts.size() > MAX_PARTS ? null : way;
    }

    /** Nine places with the same thing are one part. */
    private static void add(Net.Way way, Net.Part part) {
        for (Net.Part old : way.parts) {
            if (old.stacks.size() == part.stacks.size() && ItemStack.areItemStacksEqual(old.stacks.get(0), part.stacks.get(0))) {
                old.amount += part.amount;
                return;
            }
        }
        way.parts.add(part);
    }

    private static boolean kept(ItemStack stack) {
        return KEPT.matcher(stack.getTranslationKey() + " " + stack.getItem().getRegistryName().getPath()).find();
    }
}
