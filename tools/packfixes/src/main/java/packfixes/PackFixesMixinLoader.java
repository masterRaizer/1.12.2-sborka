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
                "mixins.packfixes.mowzies.json",
                "mixins.packfixes.draconic.json", "mixins.packfixes.randomtp.json",
                "mixins.packfixes.ftbquests.json", "mixins.packfixes.veinminer.json", "mixins.packfixes.overdrive.json",
                "mixins.packfixes.taiga.json", "mixins.packfixes.envcreepers.json", "mixins.packfixes.clumps.json",
                "mixins.packfixes.quarkroots.json",
                "mixins.packfixes.melting.json", "mixins.packfixes.radclasses.json",
                "mixins.packfixes.mineshafts.json",
                "mixins.packfixes.enderio.json", "mixins.packfixes.vintagefix.json", "mixins.packfixes.atum.json",
                "mixins.packfixes.modularmachinery.json", "mixins.packfixes.arsenal.json",
                "mixins.packfixes.immersive.json");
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
        if ("mixins.packfixes.mowzies.json".equals(mixinConfig)) return Loader.isModLoaded("mowziesmobs");
        if ("mixins.packfixes.ftbquests.json".equals(mixinConfig)) return Loader.isModLoaded("ftbquests");
        if ("mixins.packfixes.veinminer.json".equals(mixinConfig)) return Loader.isModLoaded("veinminer");
        if ("mixins.packfixes.envcreepers.json".equals(mixinConfig)) return Loader.isModLoaded("environmentalcreepers");
        if ("mixins.packfixes.taiga.json".equals(mixinConfig)) return Loader.isModLoaded("taiga");
        if ("mixins.packfixes.clumps.json".equals(mixinConfig)) return Loader.isModLoaded("clumps");
        if ("mixins.packfixes.immersive.json".equals(mixinConfig)) return Loader.isModLoaded("immersiveengineering");
        if ("mixins.packfixes.overdrive.json".equals(mixinConfig)) return Loader.isModLoaded("tinkersoverdrive");
        if ("mixins.packfixes.enderio.json".equals(mixinConfig)) return Loader.isModLoaded("enderioconduits");
        if ("mixins.packfixes.vintagefix.json".equals(mixinConfig)) return Loader.isModLoaded("vintagefix");
        if ("mixins.packfixes.atum.json".equals(mixinConfig)) return Loader.isModLoaded("atum");
        if ("mixins.packfixes.modularmachinery.json".equals(mixinConfig)) return Loader.isModLoaded("modularmachinery");
        if ("mixins.packfixes.arsenal.json".equals(mixinConfig)) return Loader.isModLoaded("tinkersarsenal");
        return Loader.isModLoaded("ic2");
    }
}
