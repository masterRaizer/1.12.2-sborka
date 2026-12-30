package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import packfixes.KilnRecipes;

import java.util.Collection;

/** Shows the recipes of {@link KilnRecipes} in JEI (the third addRecipes call is the kiln's). */
@Mixin(targets = "com.teammetallurgy.atum.integration.jei.JEIIntegration", remap = false)
public class KilnJeiMixin {

    @ModifyArg(method = "register", index = 0, at = @At(value = "INVOKE", ordinal = 2,
            target = "Lmezz/jei/api/IModRegistry;addRecipes(Ljava/util/Collection;Ljava/lang/String;)V"))
    private Collection<?> packfixes$repeatedNames(Collection<?> recipes) {
        return KilnRecipes.withExtra(recipes);
    }
}
