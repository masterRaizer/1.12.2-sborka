package chestplus;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fml.common.Loader;
import zone.rong.mixinbooter.ILateMixinLoader;

public class LateMixins implements ILateMixinLoader {
    @Override
    public List<String> getMixinConfigs() {
        List<String> out = new ArrayList<>();
        out.add("mixins.chestplus.json");
        for (String mod : new String[] {"chestsort", "inventorysorter", "quark", "carryon"}) {
            if (Loader.isModLoaded(mod)) {
                out.add("mixins.chestplus." + mod + ".json");
            }
        }
        return out;
    }
}
