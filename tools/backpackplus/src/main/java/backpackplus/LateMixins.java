package backpackplus;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fml.common.Loader;
import zone.rong.mixinbooter.ILateMixinLoader;

public class LateMixins implements ILateMixinLoader {
    @Override
    public List<String> getMixinConfigs() {
        List<String> out = new ArrayList<>();
        out.add("mixins.backpackplus.json");
        for (String mod : new String[] {"dynamictrees", "treechopper", "effortlessbuilding", "jei"}) {
            if (Loader.isModLoaded(mod)) {
                out.add("mixins.backpackplus." + mod + ".json");
            }
        }
        return out;
    }
}
