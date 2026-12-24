package packfixes;

import net.minecraftforge.fml.common.Loader;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Arrays;
import java.util.List;

/** Late mixins (targets in other mods). Applied only when the target mod is installed. */
public class PackFixesMixinLoader implements ILateMixinLoader {

    @Override
    public List<String> getMixinConfigs() {
        return Arrays.asList("mixins.packfixes.json", "mixins.packfixes.corpse.json", "mixins.packfixes.radenchants.json",
                "mixins.packfixes.vanilla.json", "mixins.packfixes.backpack.json",
                "mixins.packfixes.treechopper.json", "mixins.packfixes.dynamictrees.json",
                "mixins.packfixes.draconic.json", "mixins.packfixes.randomtp.json",
                "mixins.packfixes.ftbquests.json", "mixins.packfixes.veinminer.json", "mixins.packfixes.quarkroots.json",
                "mixins.packfixes.melting.json", "mixins.packfixes.radclasses.json",
                "mixins.packfixes.mineshafts.json");
    }

    @Override
    public boolean shouldMixinConfigQueue(String mixinConfig) {
        if ("mixins.packfixes.quarkroots.json".equals(mixinConfig)) return Loader.isModLoaded("quark");
        if ("mixins.packfixes.radclasses.json".equals(mixinConfig)) return Loader.isModLoaded("radenchants");
        if ("mixins.packfixes.mineshafts.json".equals(mixinConfig)) return Loader.isModLoaded("bettermineshafts");
        if ("mixins.packfixes.melting.json".equals(mixinConfig)) return Loader.isModLoaded("tconstruct");
        if ("mixins.packfixes.corpse.json".equals(mixinConfig)) return Loader.isModLoaded("corpse");
        if ("mixins.packfixes.radenchants.json".equals(mixinConfig)) return Loader.isModLoaded("radenchants");
        if ("mixins.packfixes.vanilla.json".equals(mixinConfig)) return true;
        if ("mixins.packfixes.backpack.json".equals(mixinConfig)) return Loader.isModLoaded("retro_sophisticated_backpacks");
        if ("mixins.packfixes.treechopper.json".equals(mixinConfig)) return Loader.isModLoaded("treechopper");
        if ("mixins.packfixes.dynamictrees.json".equals(mixinConfig)) return Loader.isModLoaded("dynamictrees");
        if ("mixins.packfixes.draconic.json".equals(mixinConfig)) return Loader.isModLoaded("draconicevolution");
        if ("mixins.packfixes.randomtp.json".equals(mixinConfig)) return Loader.isModLoaded("randomtp");
        if ("mixins.packfixes.ftbquests.json".equals(mixinConfig)) return Loader.isModLoaded("ftbquests");
        if ("mixins.packfixes.veinminer.json".equals(mixinConfig)) return Loader.isModLoaded("veinminer");
        return Loader.isModLoaded("ic2");
    }
}
