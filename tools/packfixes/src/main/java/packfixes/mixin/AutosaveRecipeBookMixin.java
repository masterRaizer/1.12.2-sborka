package packfixes.mixin;

import java.util.BitSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.stats.RecipeBook;
import net.minecraft.stats.RecipeBookServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Autosave;
import packfixes.Stalls;

/**
 * The recipe book of a player holds the names of all known recipes, more than a megabyte in this pack. The autosave makes
 * the two lists of names anew only when the player has learned something. Nobody changes a finished list.
 */
@Mixin(value = RecipeBookServer.class, remap = false)
public abstract class AutosaveRecipeBookMixin extends RecipeBook {
    @Unique private BitSet packfixes$known;
    @Unique private BitSet packfixes$shown;
    @Unique private NBTTagList packfixes$knownNames;
    @Unique private NBTTagList packfixes$shownNames;

    @Inject(method = "func_192824_e", at = @At("HEAD"), cancellable = true)
    private void packfixes$unchanged(CallbackInfoReturnable<NBTTagCompound> cir) {
        if (!Autosave.running || !Stalls.asyncAutosave || !recipes.equals(packfixes$known) || !newRecipes.equals(packfixes$shown)) return;
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("isGuiOpen", isGuiOpen);
        tag.setBoolean("isFilteringCraftable", isFilteringCraftable);
        tag.setTag("recipes", packfixes$knownNames);
        tag.setTag("toBeDisplayed", packfixes$shownNames);
        cir.setReturnValue(tag);
    }

    @Inject(method = "func_192824_e", at = @At("RETURN"))
    private void packfixes$remember(CallbackInfoReturnable<NBTTagCompound> cir) {
        if (!Autosave.running || !Stalls.asyncAutosave || cir.getReturnValue().getTag("recipes") == packfixes$knownNames) return;
        packfixes$knownNames = (NBTTagList) cir.getReturnValue().getTag("recipes");
        packfixes$shownNames = (NBTTagList) cir.getReturnValue().getTag("toBeDisplayed");
        packfixes$known = (BitSet) recipes.clone();
        packfixes$shown = (BitSet) newRecipes.clone();
    }
}
