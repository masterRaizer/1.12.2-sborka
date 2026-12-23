package blackbox.core;

import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.apache.logging.log4j.LogManager;

import java.io.File;
import java.util.Map;

/** Starts before the other mods, so crashes during loading are recorded too. Changes no game code. */
@IFMLLoadingPlugin.Name("BlackBox")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions({"blackbox.core.", "blackbox.report."})
public class BlackBoxPlugin implements IFMLLoadingPlugin {
    public BlackBoxPlugin() {
        if (!FMLLaunchHandler.side().isClient()) return;
        BB.start(Launch.minecraftHome != null ? Launch.minecraftHome : new File("."));
        if (!BB.on()) return;
        LogManager.getLogger("BlackBox").info("Чёрный ящик {}, сеанс {}", BB.VERSION, BB.id); // the collector finds the right log by this line
        Object args = Launch.blackboard.get("launchArgs");
        if (args instanceof Map) {
            Object t = ((Map<?, ?>) args).get("--accessToken");
            if (t != null) BB.secret('T', t.toString());
        }
        ZhurnalLogov.install();
        Storozh.launch();
    }

    @Override public void injectData(Map<String, Object> data) {
        if (BB.on() && data.get("coremodLocation") instanceof File) BB.startWatcher((File) data.get("coremodLocation"));
    }

    @Override public String[] getASMTransformerClass() { return new String[0]; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public String getAccessTransformerClass() { return null; }
}
