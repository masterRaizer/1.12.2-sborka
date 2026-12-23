package cpperf;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.*;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AEPartLocation;
import appeng.api.util.AEColor;
import cofh.api.tileentity.IRedstoneControl.ControlMode;
import cofh.thermaldynamics.duct.attachments.servo.ServoItem;
import cofh.thermaldynamics.duct.tiles.TileGrid;
import crazypants.enderio.base.conduit.ConnectionMode;
import crazypants.enderio.base.conduit.IConduitBundle;
import crazypants.enderio.base.machine.modes.RedstoneControlMode;
import crazypants.enderio.conduits.conduit.item.*;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.*;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.*;
import net.minecraft.tileentity.*;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** 100 chests, each in two loops (hopper + Thermal servo, Ender IO conduit + hopper) and on an AE2 storage bus. */
@Mod(modid = "cpperf", dependencies = "after:*", acceptableRemoteVersions = "*")
public class Perf {
    static final String MODE = System.getProperty("cp.perf", "");
    static final int N = Integer.getInteger("cp.units", 100);
    WorldServer w; EntityPlayerMP p; int tick = -1; long before; double sum; long[] at = new long[4];
    List<BlockPos> units = new ArrayList<>();
    static final List<double[]> RES = new ArrayList<>();

    static void out(String s) { System.out.println("CPCHECK " + s); }

    @Mod.EventHandler public void started(FMLServerStartedEvent e) { if (!MODE.isEmpty()) { MinecraftForge.EVENT_BUS.register(this); tick = 0; } }

    @SubscribeEvent public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || tick < 0) return;
        tick++;
        if (w != null) w.resetUpdateEntityTick();
        try {
            if (tick == 5) { w = DimensionManager.getWorld(0); w.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                p = FakePlayerFactory.get(w, new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes("cp".getBytes()), "cpcheck")); }
            if (tick == 600) at[0] = report("empty rig");
            if (tick == 601) { for (int i = 0; i < N; i++) units.add(new BlockPos(-24 + i % 10 * 5, 120, -30 + i / 10 * 6)); for (BlockPos c : units) build(c); }
            if (tick == 620) { int servos = 0, eio = 0; for (BlockPos c : units) { if (servo(c, true)) servos++; if (conduit(c, true)) eio++; } before = total(); out("built servos " + servos + " conduits " + eio + " items " + before); ae(); before = total(); at[1] = total(); }
            if (tick == 1400) { report(MODE + " running"); long mv = 0; for (BlockPos c : units) mv += held(c.up(2)) + held(c.down(2)); long low = 0, up = 0; for (BlockPos c : units) { up += held(c.up(2)); low += held(c.down(2)); } out("in side chests: upper " + up + " lower " + low + " in ducts " + (before - total())); }
            if (tick > 1000 && tick <= 2000) { sum += w.getMinecraftServer().tickTimeArray[(w.getMinecraftServer().getTickCounter() + 99) % 100]; }
            if (tick == 2000) out(String.format(Locale.ROOT, "TICK1000 %s mean %.3f ms", MODE, sum / 1e9));
            if (tick == 2010) { stop(); }
            if (tick == 2400) { long now = total(); out((now == before ? "ok   " : "FAIL ") + "pipes: totals before " + before + " after " + now); out("DONE perf"); w.getMinecraftServer().initiateShutdown(); tick = -1; }
        } catch (Throwable x) { x.printStackTrace(); out("FAIL tick " + tick + " " + x); if (tick == 601) tick = -1; }
    }

    long report(String s) {
        long[] t = w.getMinecraftServer().tickTimeArray; double m = 0; long[] c = t.clone(); Arrays.sort(c); for (long x : t) m += x;
        out(String.format(Locale.ROOT, "TICK %s mean %.2f ms, median %.2f ms, max %.2f ms (100 ticks)", s, m / t.length / 1e6, c[50] / 1e6, c[99] / 1e6)); return 0;
    }

    void use(ItemStack s, BlockPos on, EnumFacing side) { p.setPosition(on.getX(), on.getY() + 2, on.getZ()); p.setHeldItem(EnumHand.MAIN_HAND, s); s.getItem().onItemUse(p, w, on, EnumHand.MAIN_HAND, side, .5f, .5f, .5f); }
    static Block block(String id) { return Block.REGISTRY.getObject(new ResourceLocation(id)); }

    void build(BlockPos c) {
        boolean chaotic = MODE.equals("chaotic");
        IBlockState main = chaotic ? block("chestplus:big_chest").getStateFromMeta(3) : block("ironchest:iron_chest").getStateFromMeta(5);
        w.setBlockState(c.down(2), Blocks.CHEST.getDefaultState()); w.setBlockState(c.up(2), Blocks.CHEST.getDefaultState());
        w.setBlockState(c, main); w.setBlockState(c.down(), Blocks.HOPPER.getStateFromMeta(0)); w.setBlockState(c.up(), Blocks.HOPPER.getStateFromMeta(0));
        if (chaotic) Fill.upgrades(w.getTileEntity(c));
        IInventory inv = (IInventory) w.getTileEntity(c); int i = 0;
        for (Item it : Item.REGISTRY) {
            if (i >= inv.getSizeInventory()) break;
            if (it == Items.AIR || it.getHasSubtypes() || it.getItemStackLimit() != 64 || it.getRegistryName() == null) continue;
            inv.setInventorySlotContents(i++, new ItemStack(it, chaotic ? 40000 : 50));
        }
        for (BlockPos d : new BlockPos[] {c.east(), c.east().down(), c.east().down(2)}) { w.setBlockState(d, block("thermaldynamics:duct_32").getStateFromMeta(0)); }
        ItemStack con = new ItemStack(Item.REGISTRY.getObject(new ResourceLocation("enderio:item_item_conduit")), 64);
        use(con, c, EnumFacing.WEST); use(con, c.up(), EnumFacing.WEST); use(con, c.up(2), EnumFacing.WEST);
        int col = units.indexOf(c) % 5;
        for (int x = 0; x <= (col < 4 ? 4 : 0); x++) part(c.north().east(x), AEApi.instance().definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1), AEPartLocation.INTERNAL);
        part(c.north(), AEApi.instance().definitions().parts().storageBus().maybeStack(1).get(), AEPartLocation.SOUTH);
        if (col == 0) w.setBlockState(c.north(2), AEApi.instance().definitions().blocks().energyCellCreative().maybeBlock().get().getDefaultState());
    }

    void part(BlockPos q, ItemStack s, AEPartLocation side) { AEApi.instance().partHelper().getOrPlacePartHost(w, q, true, p).addPart(s, side, p, EnumHand.MAIN_HAND); }

    boolean servo(BlockPos c, boolean on) {
        TileGrid g = (TileGrid) w.getTileEntity(c.east().down(2));
        if (g == null) return false;
        if (on) { ServoItem s = (ServoItem) cofh.thermaldynamics.init.TDItems.itemServo.getAttachment(EnumFacing.EAST, new ItemStack(cofh.thermaldynamics.init.TDItems.itemServo, 1, 4), g); s.setControl(ControlMode.DISABLED); return g.addAttachment(s) && g.getAttachment(EnumFacing.WEST.ordinal()) == s; }
        ((ServoItem) g.getAttachment(EnumFacing.WEST.ordinal())).setControl(ControlMode.HIGH); return true;
    }
    boolean conduit(BlockPos c, boolean on) {
        TileEntity t = w.getTileEntity(c.west());
        if (!(t instanceof IConduitBundle)) return false;
        IItemConduit k = ((IConduitBundle) t).getConduit(IItemConduit.class);
        k.setConnectionMode(EnumFacing.EAST, on ? ConnectionMode.INPUT : ConnectionMode.DISABLED);
        ((ItemConduit) k).setExtractionRedstoneMode(RedstoneControlMode.IGNORE, EnumFacing.EAST);
        IItemConduit k2 = ((IConduitBundle) w.getTileEntity(c.west().up(2))).getConduit(IItemConduit.class); k2.setConnectionMode(EnumFacing.EAST, ConnectionMode.OUTPUT);
        IConduitBundle mid = (IConduitBundle) w.getTileEntity(c.west().up()); mid.getConduit(IItemConduit.class).setConnectionMode(EnumFacing.EAST, ConnectionMode.DISABLED);
        return true;
    }

    void ae() {
        IItemStorageChannel ch = AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class);
        BlockPos c = units.get(0);
        IGridNode node = AEApi.instance().partHelper().getPart(w, c.north(), AEPartLocation.SOUTH).getGridNode();
        IStorageGrid g = node.getGrid().getCache(IStorageGrid.class);
        IMEMonitor<IAEItemStack> inv = g.getInventory(ch);
        long types = 0, all = 0; for (IAEItemStack s : inv.getStorageList()) { types++; all += s.getStackSize(); }
        out("ae2 active " + node.isActive() + " types " + types + " items " + all);
        long start = total();
        appeng.api.networking.security.IActionSource src = new appeng.me.helpers.BaseActionSource();
        ItemStack[] kinds = {((IInventory) w.getTileEntity(c)).getStackInSlot(3).copy(), new ItemStack(Items.APPLE), new ItemStack(Items.ENDER_PEARL)};
        long in = 0, outN = 0;
        for (ItemStack k : kinds) {
            IAEItemStack want = ch.createStack(k); want.setStackSize(20000);
            IAEItemStack left = inv.injectItems(want.copy(), Actionable.MODULATE, src); in += 20000 - (left == null ? 0 : left.getStackSize());
            want.setStackSize(7000);
            IAEItemStack got = inv.extractItems(want, Actionable.MODULATE, src); outN += got == null ? 0 : got.getStackSize();
        }
        long now = total();
        out((now == start + in - outN && (in > 0) && (MODE.equals("crystal") || in == 60000 && outN == 21000) ? "ok   " : "FAIL ") + "ae2 inject " + in + " extract " + outN + " totals " + start + " -> " + now);
    }
    void stop() { for (BlockPos c : units) { servo(c, false); conduit(c, false); } }
    long held(BlockPos q) { long n = 0; IInventory i = (IInventory) w.getTileEntity(q); for (int k = 0; k < i.getSizeInventory(); k++) n += i.getStackInSlot(k).getCount(); return n; }
    long total() { long n = 0; for (BlockPos c : units) for (int y = -2; y <= 2; y++) n += held(c.up(y)); return n; }
}
