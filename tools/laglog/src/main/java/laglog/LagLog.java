package laglog;

import java.io.File;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Server only: writes the reason of every TPS drop to logs/laglog. In a normal tick it only notes the time; the stack of
 * the server thread is looked at only while a tick is already too long. No chat, no commands of the players are written.
 */
@Mod(modid = LagLog.ID, name = "Lag Log", version = "1.0.1", serverSideOnly = true,
        acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.12.2]")
public class LagLog {

    public static final String ID = "laglog";
    static final Logger LOG = LogManager.getLogger(ID);

    static int slowTickMs, freezeMs, sampleMs, lookEverySec, fileMb, files;
    static boolean toClients;
    private Watcher watcher;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Configuration cfg = new Configuration(event.getSuggestedConfigurationFile());
        slowTickMs = cfg.getInt("slowTickMs", "general", 60, 50, 60000, "Write ticks longer than this, in milliseconds.");
        freezeMs = cfg.getInt("freezeMs", "general", 700, 200, 60000,
                "Write moments when the whole Java process stood still for longer than this, in milliseconds.");
        sampleMs = cfg.getInt("sampleMs", "general", 20, 10, 1000,
                "How often the watcher wakes up, in milliseconds.");
        lookEverySec = cfg.getInt("lookEverySec", "general", 10, 1, 3600,
                "Look at the server thread at most once in this many seconds. Every look stops all of Java for a moment.");
        fileMb = cfg.getInt("fileMb", "general", 5, 1, 100, "Largest size of one log file, in megabytes.");
        files = cfg.getInt("files", "general", 6, 1, 100, "How many log files to keep.");
        toClients = cfg.getBoolean("sendToClients", "general", true,
                "Send a short summary of every drop to players who have the Black Box client mod.");
        if (cfg.hasChanged()) cfg.save();
        Summary.registerChannel();
    }

    @Mod.EventHandler
    public void starting(FMLServerStartingEvent event) {
        event.registerServerCommand(new LagLogCommand(this));
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) {
        Causes.loadMods();
        watcher = new Watcher(Thread.currentThread(), new LogFile(new File("logs/laglog"), fileMb * 1048576L, files));
        MinecraftForge.EVENT_BUS.register(this);
        watcher.start();
        LOG.info("Lag log is on: logs/laglog, ticks over {} ms", slowTickMs);
    }

    @Mod.EventHandler
    public void stopping(FMLServerStoppingEvent event) {
        if (watcher == null) return;
        MinecraftForge.EVENT_BUS.unregister(this);
        watcher.finish();
        watcher = null;
    }

    Watcher watcher() {
        return watcher;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void tickStart(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START && watcher != null) watcher.tickStarted();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tickEnd(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || watcher == null) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        watcher.tickEnded(server);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void dig(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.getPlayer()).dig++;
    }

    @SubscribeEvent
    public void place(BlockEvent.PlaceEvent event) {
        if (event.getPlayer() instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.getPlayer()).place++;
    }

    @SubscribeEvent
    public void craft(PlayerEvent.ItemCraftedEvent event) {
        if (event.player instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.player).craft++;
    }

    @SubscribeEvent
    public void open(PlayerContainerEvent.Open event) {
        if (event.getEntityPlayer() instanceof EntityPlayerMP) {
            Activity.of((EntityPlayerMP) event.getEntityPlayer()).window = event.getContainer().getClass().getSimpleName();
        }
    }

    @SubscribeEvent
    public void close(PlayerContainerEvent.Close event) {
        if (event.getEntityPlayer() instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.getEntityPlayer()).window = null;
    }

    @SubscribeEvent
    public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.player).changedDimension = true;
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) Activity.of((EntityPlayerMP) event.player).joined = true;
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        Activity.forget(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void chunkLoaded(ChunkEvent.Load event) {
        Activity.chunksLoaded++;
    }

    @SubscribeEvent
    public void chunkMade(PopulateChunkEvent.Post event) {
        Activity.chunksMade++;
    }
}
