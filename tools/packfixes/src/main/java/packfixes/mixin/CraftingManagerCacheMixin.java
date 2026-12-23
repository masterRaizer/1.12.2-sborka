package packfixes.mixin;

import java.util.Iterator;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.util.registry.RegistryNamespaced;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.RecipeCache;

/**
 * Puts the remembered recipe in front of the walk through all recipes. See RecipeCache.
 * The three methods are findMatchingResult, findMatchingRecipe and getRemainingItems. Tinkers Overdrive answers with the
 * recipe the player has picked at the start of them, before this walk, so the pick still wins.
 */
@Mixin(value = CraftingManager.class, remap = false)
public abstract class CraftingManagerCacheMixin {

    @Redirect(method = {"func_82787_a", "func_192413_b", "func_180303_b"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/registry/RegistryNamespaced;iterator()Ljava/util/Iterator;"))
    private static Iterator<?> packfixes$rememberedFirst(RegistryNamespaced<?, ?> recipes, InventoryCrafting grid, World world) {
        return RecipeCache.recipes(grid, recipes.iterator());
    }
}
