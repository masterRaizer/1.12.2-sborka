package backpackplus;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = BackpackPlus.ID, name = "Backpack Plus", version = BackpackPlus.VERSION, acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:retro_sophisticated_backpacks;required-after:mixinbooter;after:draconicevolution;after:dynamictrees;after:treechopper;after:effortlessbuilding;after:jei")
public class BackpackPlus {
    public static final String ID = "backpackplus";
    public static final String VERSION = "0.1.0";
    public static final Logger LOG = LogManager.getLogger(ID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Content.create();
        MinecraftForge.EVENT_BUS.register(new TreeDrops());
        MinecraftForge.EVENT_BUS.register(new Supply());
    }
}
