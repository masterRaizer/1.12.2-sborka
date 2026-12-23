package chestplus.check;

import chestplus.*;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import java.nio.file.*;
import java.util.*;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.*;

/** Window check with a real client: commands come from files, clicks from the outside. -Dcp.rig=1 */
@Mod(modid = "chestplusrig", dependencies = "after:*", acceptableRemoteVersions = "*")
public class Rig {
    static final BlockPos A = new BlockPos(100, 100, 100);
    SelfTest t = new SelfTest();
    List<Item> items = new ArrayList<>();

    @Mod.EventHandler
    public void init(FMLPostInitializationEvent e) { if (System.getProperty("cp.rig") != null) MinecraftForge.EVENT_BUS.register(this); }

    static String read(String side) {
        try {
            Path p = Paths.get("/tmp/cp." + side);
            if (!Files.exists(p)) return null;
            String s = new String(Files.readAllBytes(p)).trim();
            Files.delete(p);
            return s;
        } catch (Exception x) { return null; }
    }

    static void dump(String side, EntityPlayer p) {
        StringBuilder b = new StringBuilder();
        long sum = 0;
        for (Slot s : p.openContainer.inventorySlots) {
            ItemStack i = s.getStack();
            sum += i.getCount();
            if (!i.isEmpty()) b.append(s.slotNumber).append(' ').append(SelfTest.key(i)).append(' ').append(i.getCount()).append('\n');
        }
        ItemStack c = p.inventory.getItemStack();
        b.append("cursor ").append(c.isEmpty() ? "-" : SelfTest.key(c) + " " + c.getCount()).append('\n');
        try { Files.write(Paths.get("/tmp/dump." + side), b.toString().getBytes("UTF-8")); } catch (Exception x) { x.printStackTrace(); }
        System.out.println("CPRIG " + side + " " + p.openContainer.getClass().getSimpleName() + " slots " + p.openContainer.inventorySlots.size() + " items " + (sum + c.getCount()));
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        String s = read("cli");
        if (s == null) return;
        Cl.run(s);
    }

    static class Cl {
        static void run(String s) {
        EntityPlayer p = net.minecraft.client.Minecraft.getMinecraft().player;
        if (s.equals("dump")) dump("cli", p);
        if (s.equals("close")) p.closeScreen();
        if (s.equals("nochat")) net.minecraft.client.Minecraft.getMinecraft().ingameGUI.getChatGUI().clearChatMessages(true);
            }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent e) {
        MinecraftServerHolder: {
            if (e.phase != TickEvent.Phase.END) return;
            List<EntityPlayerMP> l = FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers();
            if (l.isEmpty()) break MinecraftServerHolder;
            EntityPlayerMP p = l.get(0);
            if (p.ticksExisted == 1 || p.ticksExisted == 40) { p.setGameType(GameType.CREATIVE); }
            String s = read("srv");
            if (s == null) return;
            String[] a = s.split(" ");
            try {
                if (a[0].equals("scene")) scene(p);
                if (a[0].equals("open")) open(p, Integer.parseInt(a[1]));
                if (a[0].equals("dump")) dump("srv", p);
                if (a[0].equals("give")) for (int i = 1; i < a.length; i++) p.inventory.setInventorySlotContents(i - 1, new ItemStack(SelfTest.item(a[i].split("@")[0]), Integer.parseInt(a[i].split("@")[1])));
                if (a[0].equals("clear")) p.inventory.clear();
                if (a[0].equals("look")) p.connection.setPlayerLocation(Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5]));
                if (a[0].equals("survival")) p.setGameType(GameType.SURVIVAL);
                if (a[0].equals("creative")) p.setGameType(GameType.CREATIVE);
            } catch (Throwable x) { x.printStackTrace(); System.out.println("CPRIG ERR " + x + " " + Arrays.asList(x.getStackTrace()).subList(0, Math.min(5, x.getStackTrace().length))); }
            System.out.println("CPRIG did " + s);
        }
    }

    BlockPos at(int n) { return A.add(n < 7 ? n * 2 : (n - 7) * 2, 0, n < 7 ? 0 : -4); }

    void open(EntityPlayerMP p, int n) {
        BlockPos pos = at(n);
        p.world.getBlockState(pos).getBlock().onBlockActivated(p.world, pos, p.world.getBlockState(pos), p, net.minecraft.util.EnumHand.MAIN_HAND, net.minecraft.util.EnumFacing.SOUTH, .5F, .5F, .5F);
    }

    /** Front row: copper, iron, silver, gold, diamond, obsidian, crystal. Back row: the new ones. */
    void scene(EntityPlayerMP p) {
        t.w = p.getServerWorld();
        t.p = p;
        for (int x = -4; x < 18; x++) for (int z = -8; z < 10; z++) { t.w.setBlockState(A.add(x, -1, z), Blocks.QUARTZ_BLOCK.getDefaultState()); for (int y = 0; y < 6; y++) t.w.setBlockToAir(A.add(x, y, z)); }
        IronChestType[] types = {IronChestType.COPPER, IronChestType.IRON, IronChestType.SILVER, IronChestType.GOLD, IronChestType.DIAMOND, IronChestType.OBSIDIAN, IronChestType.CRYSTAL};
        for (Item i : Item.REGISTRY) if (i != Items.AIR && !(i instanceof ItemBlock && ((ItemBlock) i).getBlock() instanceof net.minecraft.block.BlockShulkerBox) && i.getRegistryName().getNamespace().matches("minecraft|thermalfoundation|tconstruct|enderio") && i.getCreativeTab() != null) items.add(i);
        System.out.println("CPRIG items " + items.size());
        for (int n = 0; n < 11; n++) try {
            IBigStore st = n < 7 ? t.iron(at(n), types[n]) : t.big(at(n), Tier.VALUES[n - 7]);
            if (n == 5 || n == 0) continue;
            int up = st.cpUpgrades().getSizeInventory();
            for (int i = 0; i < up; i++) if (n != 3 || i < 3) st.cpUpgrades().setInventorySlotContents(i, SelfTest.up(n == 4 ? 1 : n < 7 ? i % 5 : 4));
            for (int i = 0; i < st.cpCells().size(); i++) {
                if (i % 11 == 10) continue;
                ItemStack s = new ItemStack(items.get((i * 7 + n * 31) % items.size()));
                if (s.isEmpty()) continue;
                int lim = st.cpLimit(s);
                s.setCount(i % 3 == 0 ? lim : 1 + (i * 7919) % lim);
                st.cpCells().set(i, s);
            }
            st.markDirty();
            t.w.notifyBlockUpdate(at(n), t.w.getBlockState(at(n)), t.w.getBlockState(at(n)), 3);
        } catch (Throwable x) { System.out.println("CPRIG ERR " + n + " " + x + " " + Arrays.asList(x.getStackTrace()).subList(0, Math.min(5, x.getStackTrace().length))); }
        p.connection.setPlayerLocation(A.getX() + 6.5, A.getY() + 2, A.getZ() + 6.5, 180, 25);
        t.w.setWorldTime(6000);
    }
}
