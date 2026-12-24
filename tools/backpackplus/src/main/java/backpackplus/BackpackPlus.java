package backpackplus;

import backpackplus.auto.AutoServer;
import backpackplus.auto.Net;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = BackpackPlus.ID, name = "Backpack Plus", version = BackpackPlus.VERSION, acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:retro_sophisticated_backpacks;required-after:mixinbooter;after:draconicevolution;after:dynamictrees;after:treechopper;after:effortlessbuilding;after:jei")
public class BackpackPlus {
    public static final String ID = "backpackplus";
    public static final String VERSION = "0.3.0";
    public static final Logger LOG = LogManager.getLogger(ID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Content.create();
        MinecraftForge.EVENT_BUS.register(new TreeDrops());
        MinecraftForge.EVENT_BUS.register(new Supply());
        MinecraftForge.EVENT_BUS.register(new AutoServer());
        Net.register();
        if (event.getSide().isClient()) {
            MinecraftForge.EVENT_BUS.register(new backpackplus.client.GoalHud());
            MinecraftForge.EVENT_BUS.register(new backpackplus.client.MachineHint());
        }
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent event) {
        AutoServer.stop();
    }
}
