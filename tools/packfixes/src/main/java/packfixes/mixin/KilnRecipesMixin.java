package packfixes.mixin;

import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.KilnRecipes;
import packfixes.LogFixes;

/** See {@link KilnRecipes}. */
@Mixin(targets = "com.teammetallurgy.atum.init.AtumRecipes", remap = false)
public class KilnRecipesMixin {

    @Redirect(method = "addKilnRecipes", require = 0, at = @At(value = "INVOKE",
            target = "Lorg/apache/logging/log4j/Logger;error(Ljava/lang/String;)V"))
    private static void packfixes$repeatedName(Logger log, String message) {
        if (LogFixes.kilnRecipes) log.debug(message);
        else log.error(message);
    }

    @Inject(method = "addKilnRecipes", at = @At("RETURN"))
    private static void packfixes$collect(CallbackInfo ci) {
        if (LogFixes.kilnRecipes) KilnRecipes.collect();
    }
}
