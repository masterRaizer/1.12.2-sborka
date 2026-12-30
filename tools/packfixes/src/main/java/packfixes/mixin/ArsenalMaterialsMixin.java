package packfixes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.LogFixes;

/**
 * Tinkers' Arsenal looks up every material of every mod in its own config and reports each one it does not know. It then
 * ignores the answer (the event is never cancelled), so the lookup only fills the log with errors.
 */
@Mixin(targets = "io.github.redstoneparadox.tinkersarsenal.events.ArsenalRegistryEvents", remap = false)
public class ArsenalMaterialsMixin {

    @Redirect(method = "onMaterialRegistry", at = @At(value = "INVOKE", target = "Lio/github/redstoneparadox/tinkersarsenal/"
            + "misc/ArsenalConfig;isMaterialAllowed(Ljava/lang/String;)Z"))
    private boolean packfixes$ownMaterialsOnly(String material) {
        return !LogFixes.arsenalMaterials && packfixes$ask(material);
    }

    private static boolean packfixes$ask(String material) {
        return io.github.redstoneparadox.tinkersarsenal.misc.ArsenalConfig.isMaterialAllowed(material);
    }
}
