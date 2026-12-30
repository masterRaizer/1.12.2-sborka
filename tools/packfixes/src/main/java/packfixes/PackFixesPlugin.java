package packfixes;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.service.MixinService;
import zone.rong.mixinbooter.IEarlyMixinLoader;

/** Early mixins: vanilla classes that are already loaded when the mods are found, too late for PackFixesMixinLoader. */
@IFMLLoadingPlugin.Name("packfixes")
@IFMLLoadingPlugin.MCVersion("1.12.2")
public class PackFixesPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    private static final Logger LOG = LogManager.getLogger("packfixes");
    private static final String DEOBFUSCATION = "net.minecraftforge.fml.common.asm.transformers.DeobfuscationTransformer";

    /**
     * The server sometimes did not start ("ItemBlock - no holder field declared"). Java loads the classes of a method's
     * signature right before it compiles the method, at a random moment. When that happens inside Forge's
     * DeobfuscationTransformer, Mixin takes it for a re-entrant transformer, stops using it, and class names stay
     * obfuscated. So never let Mixin exclude this one transformer. Called when MixinBooter asks for our configs: Mixin's
     * own classes are ready by then, and it has not used the transformers yet.
     */
    private static void keepDeobfuscation() {
        try {
            Field field = MixinService.getService().getClass().getDeclaredField("excludeTransformers");
            field.setAccessible(true);
            Field modifiers = Field.class.getDeclaredField("modifiers");
            modifiers.setAccessible(true);
            modifiers.setInt(field, field.getModifiers() & ~Modifier.FINAL);
            field.set(null, new KeepSet((Set<?>) field.get(null)));
        } catch (Throwable t) {
            LOG.warn("Could not protect the deobfuscation transformer, the game may sometimes fail to start", t);
        }
    }

    private static final class KeepSet extends HashSet<Object> {
        KeepSet(Set<?> old) {
            super(old);
        }

        @Override
        public boolean add(Object name) {
            if (DEOBFUSCATION.equals(name)) {
                LOG.info("Mixin wanted to stop using the deobfuscation transformer, kept it");
                return false;
            }
            return super.add(name);
        }
    }

    @Override
    public List<String> getMixinConfigs() {
        keepDeobfuscation();
        return Arrays.asList("mixins.packfixes.early.json", "mixins.packfixes.stalls.json");
    }

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
