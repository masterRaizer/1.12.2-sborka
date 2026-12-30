package packfixes;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Small fixes for the 1.12.2 pack. Every fix can be turned off in config/packfixes.cfg.
 * Works on client and server; either side may run without it.
 */
@Mod(modid = "packfixes", name = "Pack Fixes", version = "0.8.11",
        acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.12.2]",
        // block models and the assets folder repair these mods, so packfixes has to load after them
        dependencies = "after:tinkers_reforged;after:dynamictrees;after:dynamictreesbop;"
                + "after:extrabees;after:novaeng_core;after:enderio;after:enderiomachines;after:tconstruct;after:tinkersbackports")
public class PackFixes {

    static final Logger LOG = LogManager.getLogger("packfixes");
    private static boolean simpleHammersModels;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Configuration cfg = new Configuration(event.getSuggestedConfigurationFile());
        boolean dtRings = cfg.getBoolean("dynamicTreesThickRings", "fixes", true,
                "Client: register Dynamic Trees thick-trunk ring textures before the block atlas is stitched. "
                        + "Without it, with VintageFix dynamic_resources the top/bottom of 3x3 trunks is purple-black.");
        boolean axes = cfg.getBoolean("vanillaAxesFullSpeed", "fixes", true,
                "Client and server: wooden, stone and iron axes keep their normal chopping speed while "
                        + "TreeChopper fells the whole tree (TreeChopper divides the speed by half the log count). "
                        + "Must match on client and server.");
        TinkersAxeSpeedFix.enabled = cfg.getBoolean("tinkersAxesFullSpeed", "fixes", true,
                "Client and server: Tinkers axes (hatchet, lumber axe, mattock) keep their normal chopping speed while "
                        + "TreeChopper fells the whole tree, the same speed as when sneaking. "
                        + "Must match on client and server.");
        TreeLuck.dynamicTreesFellThemselves = cfg.getBoolean("dynamicTreesFellThemselves", "fixes", true,
                "Client and server: TreeChopper leaves Dynamic Trees alone and they fall by their own rules. When "
                        + "TreeChopper breaks their branches first (chopping without sneaking), the tree drops no logs. "
                        + "Must match on client and server.");
        TreeLuck.enabled = cfg.getBoolean("tinkersLuckMoreLogs", "tree_luck", true,
                "Server: Luck (lapis) on Tinkers axes gives more logs from trees. Logs without living leaves nearby "
                        + "(buildings, placed logs) give no extra.");
        TreeLuck.percentPerLevel = cfg.getInt("percentPerLevel", "tree_luck", 25, 0, 1000,
                "Extra logs per Luck level, in percent of the felled logs. Used for Dynamic Trees too.");
        TreeLuck.maxLevel = cfg.getInt("maxLevel", "tree_luck", 20, 0, 1000,
                "Luck levels above this give no more logs (protects the server from thousands of dropped items).");
        IC2WorkbenchFix.enabled = cfg.getBoolean("ic2WorkbenchNoClientRecipeSearch", "fixes", true,
                "Client: the IC2 industrial workbench no longer searches all crafting recipes on the client for every "
                        + "synced grid slot (10-14 full searches when the GUI opens = freeze). The client shows the result "
                        + "the server sends, like the vanilla crafting table. Crafting itself is unchanged.");
        IC2WorkbenchFix.timing = cfg.getBoolean("ic2WorkbenchTiming", "debug", false,
                "Log every client recipe search of the IC2 industrial workbench (and its time when the fix is off).");
        CorpseSkinFix.enabled = cfg.getBoolean("corpseSkinAsync", "fixes", true,
                "Client: Corpse no longer asks the Mojang server for a dead player's skin on the render thread "
                        + "(0.3-1 s freeze the first time each player's corpse is seen, longer on a slow network). "
                        + "The corpse shows the default skin until the real one arrives.");
        PerfFixes.radEnchantsNameCache = cfg.getBoolean("radEnchantsNameCache", "performance", true,
                "Client and server: RadEnchants builds its enchantment name text with String.format every time it checks "
                        + "an item, for every enchanted item of every mob on every tick. Build it once.");
        PerfFixes.spawnerSkipEmptyWorlds = cfg.getBoolean("spawnerSkipEmptyWorlds", "performance", true,
                "Server: in a world (dimension) with no players natural spawning spawns nothing, but vanilla still counts "
                        + "all loaded entities for every mob type every tick. Skip that work (same result).");
        AdvancementCheck.enabled = cfg.getBoolean("fastInventoryAdvancements", "performance", true,
                "Server: every changed inventory slot (tool durability, backpack pickup) makes vanilla test all "
                        + "advancements the player has not earned against the whole inventory. Skip those that need an item "
                        + "the player does not carry. The same advancements are granted.");
        PerfFixes.draconicBreakSpeed = cfg.getBoolean("draconicBreakSpeed", "performance", true,
                "Client and server: Draconic Evolution copies all armor and baubles for every block an area tool checks. "
                        + "Skip it when neither its helmet nor its chestplate is worn (same dig speed).");
        PerfFixes.questItemCheck = cfg.getBoolean("questItemCheck", "performance", true,
                "Client and server: on every inventory change FTB Quests writes the whole contents of a carried backpack to "
                        + "NBT for every open item task. Do that only when the task asks for a backpack. "
                        + "Quests and their progress are unchanged.");
        boolean questIndex = cfg.getBoolean("questIndex", "performance", true,
                "Server: on every inventory change FTB Quests goes through all quests. Look only at the item tasks that ask "
                        + "for something the player carries. Quests and their progress are unchanged.");
        if (Loader.isModLoaded("ftbquests")) {
            QuestIndex.enabled = questIndex;
            DigWatch.questCheck = QuestIndex::check;
        }
        DigWatch.enabled = cfg.getBoolean("inventoryChecksWhileDigging", "performance", true,
                "Server: while a player breaks blocks, advancements and quests for items in the inventory are checked once "
                        + "after a series of changes (within a second) instead of for every block. A new kind of item is "
                        + "still checked at once, and so is everything crafted, cast or taken from a container.");
        BackpackSync.enabled = cfg.getBoolean("backpackSync", "performance", true,
                "Server: Retro Sophisticated Backpacks in the player's inventory are compared with the copy the client has "
                        + "once a second instead of every tick (that writes the whole contents of each to NBT). Only the "
                        + "tooltip of a closed backpack can be up to a second late.");
        PerfFixes.havenLoadedChunks = cfg.getBoolean("havenLoadedChunks", "performance", true,
                "Server: the Haven enchantment of RadEnchants no longer loads and generates chunks around every monster "
                        + "about to spawn. It works as before.");
        ItemCollisions.enabled = cfg.getBoolean("itemCollisions", "performance", true,
                "Server: a dropped item no longer looks through all other dropped items around it for something to collide "
                        + "with (items never collide with each other). Thousands of items on the ground cost much less.");
        GroundItems.restingItems = cfg.getBoolean("restingItems", "performance", true,
                "Server: a dropped item that lies still is updated fully only every tenth tick, or at once when the block "
                        + "under it or around it changes or something pushes it. It ages and despawns as before.");
        GroundItems.mergeDrops = cfg.getBoolean("mergeDrops", "performance", true,
                "Server: equal items that fall while a player digs lie down in full stacks (up to 6 blocks from their block) "
                        + "instead of one small stack per broken block. The number of items is the same.");
        PerfFixes.areaMiningTimeLeft = cfg.getBoolean("areaMiningTimeLeft", "performance", false,
                "Server: the queued part of a large Tinkers Overdrive area takes only the time left of the 50 ms tick. "
                        + "The same blocks are broken, but one area takes about twice as many ticks.");
        GroundItems.mergeOrbs = cfg.getBoolean("mergeOrbs", "performance", true,
                "Server: experience orbs that appear while a player digs join one that has just appeared within 6 blocks "
                        + "(needs Clumps). The amount of experience is the same.");
        Explosions.gradualChains = cfg.getBoolean("gradualExplosionChains", "performance", true,
                "Server: tiberium ore blown up by an explosion explodes in one of the next ticks. The whole chain in one tick "
                        + "stopped the server for up to 0.4 s.");
        Explosions.blockCache = cfg.getBoolean("explosionBlockCache", "performance", true,
                "Server: the rays of an explosion ask the world for each block once. The result is the same.");
        ClassWarmup.enabled = cfg.getBoolean("classWarmup", "performance", true,
                "Server: code that was first needed in the middle of the game (a new block, mob or machine) stops the server "
                        + "while it loads. Remember it in packfixes-classes.txt and load it at the next start instead.");
        boolean veinMiner = cfg.getBoolean("veinMinerEventBus", "performance", true,
                "Server: VeinMiner no longer adds itself to and removes itself from the event bus for every strike "
                        + "(~2 ms each). It works as before.");
        RecipeCache.enabled = cfg.getBoolean("craftingRecipeCache", "performance", true,
                "Client and server: remember which recipe the crafting grid matched. Vanilla walks through all recipes "
                        + "several times for every crafted item, a shift-click on a full stack stopped the server for "
                        + "seconds. The remembered recipe is still checked, the result is the same.");
        RtpLimit.load(cfg.getStringList("randomTeleportLimits", "performance", new String[]{"0=4800", "-1=1300", "1=1300"},
                "Server: /rtp and /rtpd never lead further than this from the centre of the world, as dimension=blocks. "
                        + "Set it a little below the pregenerated area: generating new chunks stops the server for seconds. "
                        + "Dimensions that are not listed have no limit. Empty list = off."));
        WorldLeakFix.enabled = cfg.getBoolean("clientWorldLeakFix", "performance", true,
                "Client: MoBends (preview data) and ToroHealth (health bar) no longer keep the previous world in memory "
                        + "after a dimension change. Without it every dimension change left a whole world in memory and "
                        + "Java froze the game for ~5 s to clean it up.");
        BackpackFoodFix.enabled = cfg.getBoolean("backpackEverlastingFood", "fixes", true,
                "Client and server: the feeding upgrades of Retro Sophisticated Backpacks accept Artifacts everlasting "
                        + "food (everlasting porkchop, beef, fish, ...) in their filter slots, keep it there after a reload "
                        + "and eat it before normal food. It is not used up. Should match on client and server.");
        boolean reforgedBlocks = cfg.getBoolean("tinkersReforgedBlockModels", "fixes", true,
                "Client: the kovar, lavium and qivium blocks of Tinkers' Reforged get their real textures. "
                        + "Without it they are purple-black, because the mod's own blockstate files are broken.");
        simpleHammersModels = cfg.getBoolean("simpleHammersModels", "fixes", true,
                "Client: gives the hammers of Simple Hammers their models again. The mod registers models and items in a "
                        + "random order, so on some launches the hammers are purple-black.");
        LootFix.enabled = cfg.getBoolean("lootNoOverfill", "fixes", true,
                "Server: loot chests keep all of their loot. Vanilla splits big stacks into more pieces than the chest has "
                        + "free slots and throws the rest away (\"Tried to over-fill a container\" in the log). "
                        + "Loot tables and chances are unchanged.");
        ChatLimit.enabled = cfg.getBoolean("longChatNoDisconnect", "fixes", true,
                "Server: a chat message that does not fit into a packet (for example /ct nbt on a full backpack) is "
                        + "shortened. Without it the player is disconnected with \"String too big\".");
        FoliaathFix.enabled = cfg.getBoolean("babyFoliaathClientFood", "fixes", true,
                "Client: the baby foliaath of Mowzie's Mobs no longer fails to appear on the client (its constructor reads "
                        + "loot tables, which only the server has).");
        LogFixes.conduitPlacement = cfg.getBoolean("conduitPlacement", "fixes", true,
                "Server: a placed Ender IO conduit is sent to the players before its contents. Without it the first contents "
                        + "are lost (\"invalid update packet for null tile entity\" in the client log).");
        LogFixes.tinkersModelPath = cfg.getBoolean("tinkersModelPath", "fixes", true,
                "Client: VintageFix no longer looks for Tinkers and Construct's Armory models in a place where they never are "
                        + "(\"Could not load multimodel\" in the log although the tool is drawn correctly).");
        LogFixes.kilnRecipes = cfg.getBoolean("kilnRecipesRepeatedNames", "fixes", true,
                "Client and server: Atum's kiln also bakes items whose name is the same in two mods (leaves of Forestry and "
                        + "Extra Trees). Atum gave a recipe to only one of them.");
        LogFixes.machineFurnaceRecipes = cfg.getBoolean("machineFurnaceRepeatedNames", "fixes", true,
                "Client and server: machines of Modular Machinery that smelt like a furnace also smelt items whose name is the "
                        + "same in two mods.");
        LogFixes.arsenalMaterials = cfg.getBoolean("arsenalMaterials", "fixes", true,
                "Client and server: Tinkers' Arsenal no longer reports materials of other mods as missing in its config. "
                        + "The materials themselves were never affected.");
        if (cfg.hasChanged()) cfg.save();

        if (dtRings && event.getSide().isClient() && Loader.isModLoaded("dynamictrees")) {
            try {
                // by name, so the server never loads client-only classes
                Object fix = Class.forName("packfixes.DtThickRingFix").newInstance();
                MinecraftForge.EVENT_BUS.register(fix);
                LOG.info("Dynamic Trees thick ring fix enabled");
            } catch (Throwable t) {
                LOG.error("Dynamic Trees thick ring fix failed to start", t);
            }
        }
        if (reforgedBlocks && event.getSide().isClient() && Loader.isModLoaded("tinkers_reforged")) {
            try {
                // by name, so the server never loads client-only classes
                MinecraftForge.EVENT_BUS.register(Class.forName("packfixes.ReforgedBlocksFix").newInstance());
            } catch (Throwable t) {
                LOG.error("Tinkers' Reforged block model fix failed to start", t);
            }
        }
        MinecraftForge.EVENT_BUS.register(new DigWatch());
        MinecraftForge.EVENT_BUS.register(new Explosions());
        if (Loader.isModLoaded("veinminer")) {
            VeinMinerTicks.enabled = veinMiner;
            MinecraftForge.EVENT_BUS.register(new VeinMinerTicks());
        }
        if (event.getSide().isClient()) MinecraftForge.EVENT_BUS.register(new WorldLeakFix());
        if (TreeLuck.enabled) MinecraftForge.EVENT_BUS.register(new TreeLuck());
        if (axes && Loader.isModLoaded("treechopper")) {
            MinecraftForge.EVENT_BUS.register(new AxeSpeedFix());
            LOG.info("Vanilla axe speed fix enabled");
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (simpleHammersModels && event.getSide().isClient() && Loader.isModLoaded("simple_hammers")) {
            try {
                // by name, so the server never loads client-only classes
                Class.forName("packfixes.SimpleHammersFix").getDeclaredMethod("apply").invoke(null);
            } catch (Throwable t) {
                LOG.error("Simple Hammers model fix failed to start", t);
            }
        }
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        if (event.getSide().isServer()) ClassWarmup.load();
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        if (event.getSide().isServer()) ClassWarmup.started();
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        RecipeCache.gameLoaded();
    }
}
