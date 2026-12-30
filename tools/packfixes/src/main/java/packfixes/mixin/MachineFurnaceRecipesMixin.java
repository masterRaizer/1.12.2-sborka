package packfixes.mixin;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.LogFixes;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Modular Machinery names a furnace recipe after the texts of its stacks, and the text has no mod name. Of two items with the
 * same text (leaves of Forestry and Extra Trees) only one was smelted, a random one on every launch. Such names get the full
 * name of the item, all others stay as they are.
 */
@Mixin(targets = "hellfirepvp.modularmachinery.common.crafting.adapter.AdapterMinecraftFurnace", remap = false)
public class MachineFurnaceRecipesMixin {

    @Unique
    private final Set<ItemStack> packfixes$repeated = Collections.newSetFromMap(new IdentityHashMap<>());

    @Inject(method = "createRecipesFor", at = @At("HEAD"))
    private void packfixes$findRepeated(CallbackInfoReturnable<Collection<?>> cir) {
        packfixes$repeated.clear();
        if (!LogFixes.machineFurnaceRecipes) return;
        Map<String, ItemStack> names = new HashMap<>();
        for (Map.Entry<ItemStack, ItemStack> smelting : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
            ItemStack other = names.putIfAbsent(smelting.getKey() + "_" + smelting.getValue(), smelting.getKey());
            if (other == null) continue;
            packfixes$repeated.add(other);
            packfixes$repeated.add(smelting.getKey());
        }
    }

    @Redirect(method = "createRecipesFor", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ljava/lang/StringBuilder;append(Ljava/lang/Object;)Ljava/lang/StringBuilder;"))
    private StringBuilder packfixes$fullName(StringBuilder name, Object input) {
        name.append(input);
        return packfixes$repeated.contains(input) ? name.append('@').append(((ItemStack) input).getItem().getRegistryName()) : name;
    }
}
