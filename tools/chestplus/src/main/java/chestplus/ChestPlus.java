package chestplus;

import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = ChestPlus.ID, name = "Chest Plus", version = "0.1.0", acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:ironchest;required-after:retro_sophisticated_backpacks;required-after:mixinbooter;"
        + "after:draconicevolution;after:modernbackports;after:chestsort;after:inventorysorter;after:quark;after:carryon")
public class ChestPlus implements IGuiHandler {
    public static final String ID = "chestplus";
    public static final Logger LOG = LogManager.getLogger(ID);
    public static final SimpleNetworkWrapper NET = NetworkRegistry.INSTANCE.newSimpleChannel(ID);
    public static final BlockBigChest BLOCK = new BlockBigChest();

    @Mod.Instance(ID)
    public static ChestPlus instance;
    @SidedProxy(serverSide = "chestplus.CommonProxy", clientSide = "chestplus.client.ClientProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NET.registerMessage(MsgCells.Handler.class, MsgCells.class, 0, Side.CLIENT);
        NetworkRegistry.INSTANCE.registerGuiHandler(this, this);
        GameRegistry.registerTileEntity(TileBigChest.class, new ResourceLocation(ID, "big_chest"));
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Vault.Events());
        proxy.preInit();
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        Vault.serverStarted();
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent e) {
        Vault.serverStopped();
    }

    @SubscribeEvent
    public void blocks(RegistryEvent.Register<Block> e) {
        e.getRegistry().register(BLOCK);
    }

    @SubscribeEvent
    public void items(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(new ItemBigChest(BLOCK).setRegistryName(BLOCK.getRegistryName()));
        BLOCK.setCreativeTab(CreativeTabs.DECORATIONS);
    }

    @SubscribeEvent
    public void recipes(RegistryEvent.Register<IRecipe> e) {
        ItemStack diamond = new ItemStack(net.minecraft.init.Items.DIAMOND);
        Item iron = item("ironchest:iron_chest");
        for (int meta : new int[] {2, 5}) {
            add(e, "netherite_from_" + (meta == 2 ? "diamond" : "crystal"), Tier.NETHERITE,
                new ItemStack(iron, 1, meta), stack("modernbackports:netherite_ingot"), diamond);
        }
        add(e, "draconium", Tier.DRACONIUM, chest(Tier.NETHERITE),
            stack("draconicevolution:draconium_block"), stack("draconicevolution:wyvern_core"));
        add(e, "awakened", Tier.AWAKENED, chest(Tier.DRACONIUM),
            stack("draconicevolution:draconic_block"), stack("draconicevolution:awakened_core"));
        add(e, "chaotic", Tier.CHAOTIC, chest(Tier.AWAKENED),
            stack("draconicevolution:chaos_shard"), stack("draconicevolution:chaotic_core"));
    }

    private static ItemStack chest(Tier tier) {
        return new ItemStack(BLOCK, 1, tier.ordinal());
    }

    private static Item item(String id) {
        return Item.REGISTRY.getObject(new ResourceLocation(id));
    }

    private static ItemStack stack(String id) {
        Item item = item(id);
        if (item == null) {
            LOG.warn("No item {}: a chest recipe is skipped", id);
        }
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static void add(RegistryEvent.Register<IRecipe> e, String name, Tier tier, ItemStack chest, ItemStack corner, ItemStack edge) {
        if (!corner.isEmpty() && !edge.isEmpty()) {
            e.getRegistry().register(new ChestRecipe(chest(tier), chest, corner, edge).setRegistryName(ID, name));
        }
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        return te instanceof TileBigChest ? new ContainerBigChest(player.inventory, (TileBigChest) te) : null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        return te instanceof TileBigChest ? proxy.gui(player, (TileBigChest) te) : null;
    }

    /** 999, 1.5k, 30k, 2.1M: at most four signs, always rounded down. */
    public static String shortCount(long n) {
        if (n < 1000) {
            return Long.toString(n);
        }
        String unit = "k";
        long part = 1000;
        if (n >= 1_000_000_000L) {
            unit = "G";
            part = 1_000_000_000L;
        } else if (n >= 1_000_000L) {
            unit = "M";
            part = 1_000_000L;
        }
        long tenths = n / (part / 10);
        return tenths >= 100 || tenths % 10 == 0 ? tenths / 10 + unit : String.format(Locale.ROOT, "%d.%d%s", tenths / 10, tenths % 10, unit);
    }
}
