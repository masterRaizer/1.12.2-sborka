package joinguard;

import net.minecraftforge.fml.common.Loader;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

public class JoinGuardMixinLoader implements ILateMixinLoader {
    @Override public List<String> getMixinConfigs() { return Collections.singletonList("mixins.joinguard.mowzies.json"); }
    @Override public boolean shouldMixinConfigQueue(String config) { return Loader.isModLoaded("mowziesmobs"); }
}
