package blackbox;

import blackbox.core.BB;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLConstructionEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = "blackbox", name = "Black Box", version = BB.VERSION, clientSideOnly = true, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.12.2]")
public class BlackBoxMod {
    @Mod.EventHandler public void construct(FMLConstructionEvent e) { if (e.getSide() == Side.CLIENT && BB.on()) blackbox.client.Klient.construct(); }
    @Mod.EventHandler public void preInit(FMLPreInitializationEvent e) { if (e.getSide() == Side.CLIENT && BB.on()) blackbox.client.Klient.preInit(); }
    @Mod.EventHandler public void done(FMLLoadCompleteEvent e) { if (e.getSide() == Side.CLIENT && BB.on()) blackbox.client.Klient.loadComplete(); }
}
