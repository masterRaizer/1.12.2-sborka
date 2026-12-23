package chestplus.check;

import chestplus.*;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import cpw.mods.ironchest.common.core.IronChestBlocks;
import cpw.mods.ironchest.common.gui.chest.ContainerIronChest;
import java.io.File;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.*;
import net.minecraft.item.crafting.*;
import net.minecraft.nbt.*;
import net.minecraft.tileentity.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraftforge.common.*;
import net.minecraftforge.common.util.*;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.items.*;

@Mod(modid = "chestpluscheck", dependencies = "after:*", acceptableRemoteVersions = "*")
public class SelfTest {
    static int ok, bad;
    WorldServer w;
    EntityPlayerMP p;
    int tick = -1;
    static final Random R = new Random(7);
    static boolean cancelPlace;

    static void t(String name, boolean good, Object... info) {
        if (good) ok++; else bad++;
        System.out.println("CPCHECK " + (good ? "ok   " : "FAIL ") + name + (good && info.length == 0 ? "" : " " + Arrays.toString(info)));
    }

    static Item item(String id) { return Item.REGISTRY.getObject(new ResourceLocation(id)); }
    static ItemStack up(int tier) { return new ItemStack(item("retro_sophisticated_backpacks:stack_upgrade_" + (tier == 0 ? "starter_tier" : "tier_" + tier))); }
    static ItemStack exp() { return new ItemStack(item("retro_sophisticated_backpacks:exponential_stack_upgrade")); }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        if (System.getProperty("cp.rig") != null) return;
        MinecraftForge.EVENT_BUS.register(this);
        tick = 0;
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.PlaceEvent e) { if (cancelPlace) e.setCanceled(true); }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || tick < 0) return;
        tick++;
        try {
            if (tick == 5) { setup(); restartVerify(); }
            if (tick == 10) run(this::store, "store");
            if (tick == 12) run(this::clicks, "clicks");
            if (tick == 14) run(this::breaking, "breaking");
            if (tick == 16) run(this::compat, "compat");
            if (tick == 18) run(this::recipes, "recipes");
            if (tick == 20) run(this::hoppersStart, "hoppersStart");
            if (tick == 21) run(() -> Extra.run(this), "extra");
            if (tick == 330) run(this::hoppersEnd, "hoppersEnd");
            if (tick == 340) run(this::restartPrepare, "restartPrepare");
            if (tick == 345) {
                System.out.println("CPCHECK DONE ok=" + ok + " fail=" + bad);
                tick = -1;
                if (!Boolean.getBoolean("cp.stay")) w.getMinecraftServer().initiateShutdown();
            }
        } catch (Throwable x) { x.printStackTrace(); t("tick " + tick, false, x.toString()); }
    }

    void run(Runnable r, String name) {
        try { r.run(); } catch (Throwable x) { x.printStackTrace(); t(name + " crashed", false, x.toString()); }
    }

    static final BlockPos O = new BlockPos(8, 200, 8);

    void setup() {
        w = DimensionManager.getWorld(0);
        if (!file().exists()) System.out.println("CPCHECK new world"); else for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = -2; y < 8; y++) { w.removeTileEntity(O.add(x, y, z)); w.setBlockToAir(O.add(x, y, z)); }
        for (EntityItem i : drops(O)) i.setDead();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) w.setBlockState(O.add(x, -2, z), Blocks.BEDROCK.getDefaultState());
        p = FakePlayerFactory.get(w, new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes("cp".getBytes()), "cpcheck"));
        p.setPosition(O.getX() + .5, O.getY() + 1, O.getZ() + 2.5);
        p.interactionManager.setGameType(GameType.SURVIVAL);
    }

    IBigStore iron(BlockPos pos, IronChestType type) {
        clear(pos);
        w.setBlockState(pos, IronChestBlocks.ironChestBlock.getStateFromMeta(type.ordinal()));
        return (IBigStore) w.getTileEntity(pos);
    }

    IBigStore big(BlockPos pos, Tier tier) {
        clear(pos);
        w.setBlockState(pos, ChestPlus.BLOCK.getStateFromMeta(tier.ordinal()));
        return (IBigStore) w.getTileEntity(pos);
    }

    void clear(BlockPos pos) {
        w.removeTileEntity(pos);
        w.setBlockToAir(pos);
        for (EntityItem i : drops(pos)) i.setDead();
        w.loadedEntityList.removeIf(en -> en instanceof EntityItem && en.isDead);
    }

    List<EntityItem> drops(BlockPos pos) {
        List<EntityItem> l = w.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos).grow(6));
        l.removeIf(i -> i.isDead);
        return l;
    }

    static String key(ItemStack s) { return s.getItem().getRegistryName() + "@" + s.getItemDamage() + (s.hasTagCompound() ? s.getTagCompound() : ""); }

    static void add(Map<String, Long> m, ItemStack s) { if (!s.isEmpty()) m.merge(key(s), (long) s.getCount(), Long::sum); }

    static Map<String, Long> count(IBigStore st) {
        Map<String, Long> m = new TreeMap<>();
        for (ItemStack s : st.cpCells()) add(m, s);
        for (int i = 0; i < st.cpUpgrades().getSizeInventory(); i++) add(m, st.cpUpgrades().getStackInSlot(i));
        return m;
    }

    Map<String, Long> countAll(IBigStore st) {
        Map<String, Long> m = count(st);
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) add(m, p.inventory.getStackInSlot(i));
        add(m, p.inventory.getItemStack());
        return m;
    }

    static ItemStack[] kinds() {
        ItemStack named = new ItemStack(Items.IRON_INGOT); named.setStackDisplayName("Слиток");
        return new ItemStack[] {new ItemStack(Blocks.COBBLESTONE), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.DIAMOND_SWORD),
            new ItemStack(Items.DYE, 1, 4), named, new ItemStack(Items.IRON_INGOT)};
    }

    static void upgrades(IBigStore st, int tier) { for (int i = 0; i < st.cpUpgrades().getSizeInventory(); i++) st.cpUpgrades().setInventorySlotContents(i, up(tier)); }

    static void fill(IBigStore st, double part) {
        ItemStack[] k = kinds();
        for (int i = 0; i < st.cpCells().size(); i++) {
            ItemStack s = k[i % k.length].copy();
            s.setCount(Math.max(1, (int) (st.cpLimit(s) * part) - i % 7));
            st.cpCells().set(i, s);
        }
        st.markDirty();
    }

    Container open(IBigStore st) {
        Container c = st instanceof TileBigChest ? new ContainerBigChest(p.inventory, (TileBigChest) st)
            : new ContainerIronChest(p.inventory, st, ((cpw.mods.ironchest.common.tileentity.chest.TileEntityIronChest) st).getType(), 0, 0);
        c.windowId = 55;
        p.openContainer = c;
        return c;
    }

    void store() {
        int[] want = {3, 6, 9, 2, 4, 15, 9, 0};
        for (int i = 0; i < 8; i++) t("places " + IronChestType.VALUES[i], iron(O, IronChestType.VALUES[i]).cpUpgrades().getSizeInventory() == want[i]);
        IBigStore st = iron(O, IronChestType.CRYSTAL);
        t("refuse other upgrade", !st.cpUpgrades().isItemValidForSlot(0, new ItemStack(item("retro_sophisticated_backpacks:pickup_upgrade"))) && !st.cpUpgrades().isItemValidForSlot(0, new ItemStack(Items.APPLE)));
        IItemHandler h = ((TileEntity) st).getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
        t("no upgrades = 64", h.insertItem(0, new ItemStack(Blocks.STONE, 100), true).getCount() == 36);
        upgrades(st, 4);
        t("15 x T4 = x480", st.cpUpgrades().multiplier() == 480, st.cpUpgrades().multiplier());
        ItemStack left = new ItemStack(Blocks.STONE, 40000);
        left = h.insertItem(0, left, false);
        t("cell 30720", st.cpCells().get(0).getCount() == 30720 && left.getCount() == 9280, st.cpCells().get(0).getCount(), left.getCount());
        t("extract max 64", h.extractItem(0, 9999, true).getCount() == 64 && h.extractItem(0, 9999, false).getCount() == 64 && h.getStackInSlot(0).getCount() == 30656);
        t("pearls 16", h.insertItem(1, new ItemStack(Items.ENDER_PEARL, 9000), false).getCount() == Math.max(0, 9000 - 480 * Items.ENDER_PEARL.getItemStackLimit()) && h.extractItem(1, 64, true).getCount() == Items.ENDER_PEARL.getItemStackLimit(), Items.ENDER_PEARL.getItemStackLimit());
        t("take upgrade refused", !st.cpUpgrades().canSet(0, ItemStack.EMPTY) && !st.cpUpgrades().canSet(0, up(3)));
        for (int i = 0; i < 15; i++) st.cpUpgrades().removeStackFromSlot(i);
        st.cpCells().clear();
        for (int i = 0; i < 3; i++) st.cpUpgrades().setInventorySlotContents(i, up(4));
        t("sum 96", st.cpUpgrades().multiplier() == 96);
        t("exp ok, second exp not", st.cpUpgrades().isItemValidForSlot(3, exp()));
        st.cpUpgrades().setInventorySlotContents(3, exp());
        t("product 32768", st.cpUpgrades().multiplier() == 32768 && !st.cpUpgrades().isItemValidForSlot(4, exp()));
        st.cpUpgrades().setInventorySlotContents(4, up(4));
        t("overflow refused", !st.cpUpgrades().isItemValidForSlot(5, up(4)) && st.cpUpgrades().multiplier() == 1048576, st.cpUpgrades().multiplier());
        int huge = 64 * 1048576;
        h.insertItem(0, new ItemStack(Blocks.STONE, huge), false);
        t("cell 67108864", st.cpCells().get(0).getCount() == huge);
        t("exp locked", !st.cpUpgrades().canSet(3, ItemStack.EMPTY));
        for (IBigStore s : new IBigStore[] {st, big(O.up(3), Tier.CHAOTIC)}) {
            if (s != st) { upgrades(s, 4); fill(s, 1); }
            Map<String, Long> before = count(s);
            NBTTagCompound tag = ((TileEntity) s).writeToNBT(new NBTTagCompound());
            TileEntity copy = TileEntity.create(w, tag);
            t("nbt round trip " + s.getClass().getSimpleName(), before.equals(count((IBigStore) copy)) && ((IBigStore) copy).cpUpgrades().multiplier() == s.cpUpgrades().multiplier());
        }
        IBigStore c = big(O.up(3), Tier.CHAOTIC);
        t("chaotic 504/27", c.getSizeInventory() == 504 && c.cpUpgrades().getSizeInventory() == 27);
        upgrades(c, 4);
        t("comparator empty", w.getBlockState(O.up(3)).getComparatorInputOverride(w, O.up(3)) == 0);
        fill(c, 0.5);
        int half = w.getBlockState(O.up(3)).getComparatorInputOverride(w, O.up(3));
        fill(c, 1.0);
        t("comparator", half > 5 && half < 10 && w.getBlockState(O.up(3)).getComparatorInputOverride(w, O.up(3)) <= 15, half);
        iron(O, IronChestType.GOLD); st = (IBigStore) w.getTileEntity(O); upgrades(st, 4); fill(st, .5);
        int g = w.getBlockState(O).getComparatorInputOverride(w, O);
        t("comparator gold", g > 5 && g < 10, g);
        NBTTagCompound up = ((TileEntity) c).getUpdateTag();
        t("no contents in chunk packet", !up.hasKey("Cells"));
    }

    void clicks() {
        IBigStore[] stores = {iron(O, IronChestType.CRYSTAL), big(O.up(3), Tier.NETHERITE), iron(O.east(3), IronChestType.IRON)};
        for (IBigStore st : stores) {
            String n = st.getClass().getSimpleName();
            for (int mode = 0; mode < 3; mode++) {
                wipe();
                for (int i = 0; i < st.cpUpgrades().getSizeInventory(); i++) st.cpUpgrades().setInventorySlotContents(i, mode == 0 ? ItemStack.EMPTY : i % 2 == 0 ? up(1 + i % 4) : ItemStack.EMPTY);
                st.cpCells().clear();
                fill(st, mode == 2 ? 1 : .3);
                for (int i = 0; i < st.cpCells().size(); i += 3) st.cpCells().set(i, ItemStack.EMPTY);
                for (int i = 0; i < 20; i++) { ItemStack s = i % 5 == 0 ? up(R.nextInt(5)) : kinds()[R.nextInt(6)].copy(); s.setCount(1 + R.nextInt(s.getMaxStackSize())); p.inventory.setInventorySlotContents(R.nextInt(36), s); }
                p.inventory.setInventorySlotContents(3, exp());
                Container c = open(st);
                Map<String, Long> before = countAll(st), dropped = new TreeMap<>();
                String fail = null; int moves = 0;
                List<Slot> slots = c.inventorySlots; int cells = st.cpCells().size();
                for (int k = 0; k < 30000 && fail == null; k++) {
                    int id = R.nextInt(5) == 0 ? slots.size() - 1 - R.nextInt(st.cpUpgrades().getSizeInventory()) : R.nextInt(3) == 0 ? cells + R.nextInt(36) : R.nextInt(Math.min(cells, 30));
                    int a = R.nextInt(9); String what;
                    int curBefore = p.inventory.getItemStack().getCount();
                    if (a < 3) { int b = R.nextInt(2); what = "pickup" + b; c.slotClick(id, b, ClickType.PICKUP, p); }
                    else if (a == 3) { what = "shift"; c.slotClick(id, 0, ClickType.QUICK_MOVE, p); }
                    else if (a == 4) { what = "swap"; c.slotClick(id, R.nextInt(9), ClickType.SWAP, p); }
                    else if (a == 5) { what = "gather"; c.slotClick(id, R.nextInt(2), ClickType.PICKUP_ALL, p); }
                    else if (a == 6) { what = "throw"; if (R.nextInt(20) == 0) c.slotClick(id, R.nextInt(2), ClickType.THROW, p); }
                    else {
                        int m = R.nextInt(2); what = "drag" + m;
                        c.slotClick(-999, (0 | m << 2), ClickType.QUICK_CRAFT, p);
                        for (int q = R.nextInt(6); q >= 0; q--) c.slotClick(R.nextInt(3) == 0 ? cells + R.nextInt(36) : R.nextInt(30), (1 | m << 2), ClickType.QUICK_CRAFT, p);
                        c.slotClick(-999, (2 | m << 2), ClickType.QUICK_CRAFT, p);
                    }
                    for (EntityItem i : drops(p.getPosition())) { add(dropped, i.getItem()); i.setDead(); }
                    ItemStack cur = p.inventory.getItemStack();
                    if (cur.getCount() > cur.getMaxStackSize()) fail = what + " cursor " + cur;
                    for (Slot s : slots) { ItemStack in = s.getStack(); if (in.getCount() > (s instanceof BigSlot ? st.cpLimit(in) : in.getMaxStackSize()) ) fail = what + " slot " + s.slotNumber + " " + in; }
                    if (k % 50 == 0 || fail != null) {
                        Map<String, Long> now = countAll(st); dropped.forEach((x, y) -> now.merge(x, y, Long::sum));
                        if (!now.equals(before)) fail = what + " totals " + diff(before, now);
                    }
                    moves++;
                }
                t("fuzz " + n + " mode " + mode, fail == null, moves, fail);
                p.openContainer = p.inventoryContainer;
            }
        }
        // take one stack by shift, add over 64 by click
        IBigStore st = stores[1]; wipe(); st.cpCells().clear(); st.cpUpgrades().clear(); upgrades(st, 4);
        st.cpCells().set(5, new ItemStack(Blocks.STONE, 5000));
        Container c = open(st);
        c.slotClick(5, 0, ClickType.QUICK_MOVE, p);
        t("shift gives one stack", st.cpCells().get(5).getCount() == 4936 && p.inventory.getStackInSlot(8).getCount() == 64, p.inventory.getStackInSlot(8));
        c.slotClick(5, 0, ClickType.PICKUP, p);
        t("click takes one stack", p.inventory.getItemStack().getCount() == 64 && st.cpCells().get(5).getCount() == 4872);
        c.slotClick(5, 0, ClickType.PICKUP, p);
        t("click puts over 64", p.inventory.getItemStack().isEmpty() && st.cpCells().get(5).getCount() == 4936);
        t("shift from player", shiftBack(c, st));
        ItemStack packed = new ItemStack(ChestPlus.BLOCK, 1, 3); packed.setTagInfo("chestplus", new NBTTagCompound());
        t("no packed chest inside", !c.inventorySlots.get(9).isItemValid(packed) && !iron(O, IronChestType.IRON).isItemValidForSlot(0, packed));
        p.openContainer = p.inventoryContainer; wipe();
        for (EntityItem i : drops(p.getPosition())) i.setDead();
    }

    boolean shiftBack(Container c, IBigStore st) {
        c.slotClick(st.cpCells().size() + 27 + 8, 0, ClickType.QUICK_MOVE, p);
        return st.cpCells().get(5).getCount() == 5000 && p.inventory.isEmpty();
    }

    static String diff(Map<String, Long> a, Map<String, Long> b) {
        StringBuilder s = new StringBuilder(); Set<String> k = new TreeSet<>(a.keySet()); k.addAll(b.keySet());
        for (String x : k) if (!Objects.equals(a.get(x), b.get(x))) s.append(x).append(": ").append(a.get(x)).append(" -> ").append(b.get(x)).append("; ");
        return s.toString();
    }

    ItemStack single(String name, BlockPos pos) {
        List<EntityItem> d = drops(pos);
        t(name + ": one packed item", d.size() == 1 && Packing.isPacked(d.get(0).getItem()) && d.get(0).getItem().getCount() == 1, d.size(), d.isEmpty() ? "" : d.get(0).getItem());
        if (d.isEmpty()) return ItemStack.EMPTY;
        ItemStack s = d.get(0).getItem(); d.get(0).setDead();
        for (EntityItem i : d) i.setDead();
        return s;
    }

    IBigStore place(ItemStack s, BlockPos pos) {
        p.setHeldItem(EnumHand.MAIN_HAND, s);
        w.setBlockState(pos.down(), Blocks.BEDROCK.getDefaultState());
        EnumActionResult r = ForgeHooks.onPlaceItemIntoWorld(s, p, w, pos.down(), EnumFacing.UP, .5f, 1f, .5f, EnumHand.MAIN_HAND);
        TileEntity te = w.getTileEntity(pos);
        return te instanceof IBigStore ? (IBigStore) te : null;
    }

    void breaking() {
        clear(O); clear(O.up(3)); clear(O.east(3));
        for (int kind = 0; kind < 3; kind++) {
            for (String way : new String[] {"harvest", "destroyBlock", "explosion", "setAir", "drop+air", "air+drop", "creative"}) {
                BlockPos pos = O;
                IBigStore st = kind == 0 ? iron(pos, IronChestType.CRYSTAL) : kind == 1 ? iron(pos, IronChestType.OBSIDIAN) : big(pos, Tier.CHAOTIC);
                if (kind == 1 && way.equals("explosion")) continue; // blast proof
                String n = (kind == 0 ? "crystal " : kind == 1 ? "obsidian " : "chaotic ") + way;
                upgrades(st, 4); fill(st, 1);
                if (way.equals("setAir")) { if (kind == 2) ((TileBigChest) st).setCustomName("Мой"); else ((cpw.mods.ironchest.common.tileentity.chest.TileEntityIronChest) st).setCustomName("Мой"); }
                Map<String, Long> before = count(st);
                IBlockState state = w.getBlockState(pos);
                Container c = open(st);
                if (way.equals("harvest") || way.equals("creative")) {
                    p.interactionManager.setGameType(way.equals("creative") ? GameType.CREATIVE : GameType.SURVIVAL);
                    p.setHeldItem(EnumHand.MAIN_HAND, way.equals("creative") ? ItemStack.EMPTY : new ItemStack(Items.DIAMOND_PICKAXE));
                    try { p.interactionManager.tryHarvestBlock(pos); } catch (NullPointerException noConnection) { /* the fake player gets a packet at the end */ }
                    p.interactionManager.setGameType(GameType.SURVIVAL);
                } else if (way.equals("destroyBlock")) w.destroyBlock(pos, true);
                else if (way.equals("explosion")) w.createExplosion(null, pos.getX() + .5, pos.getY() + 1.6, pos.getZ() + .5, 6, true);
                else if (way.equals("setAir")) w.setBlockToAir(pos);
                else if (way.equals("drop+air")) { state.getBlock().dropBlockAsItem(w, pos, state, 0); w.setBlockToAir(pos); }
                else { w.setBlockToAir(pos); state.getBlock().dropBlockAsItem(w, pos, state, 0); }
                t(n + " gone", w.isAirBlock(pos));
                ItemStack curs = p.inventory.getItemStack();
                c.slotClick(3, 0, ClickType.PICKUP, p);
                t(n + " open window dead", p.inventory.getItemStack().isEmpty());
                p.openContainer = p.inventoryContainer;
                ItemStack s = single(n, pos);
                if (s.isEmpty()) continue;
                t(n + " small tag", s.getTagCompound().toString().length() < 300);
                if (way.equals("harvest")) {
                    cancelPlace = true;
                    IBigStore none = place(s, pos);
                    cancelPlace = false;
                    t(n + " cancelled placing", none == null && s.getCount() == 1 && drops(pos).isEmpty(), none, s, drops(pos).size());
                }
                ItemStack clone = s.copy();
                IBigStore back = place(s, pos);
                t(n + " contents back", back != null && before.equals(count(back)) && s.isEmpty(), back == null ? "null" : diff(before, count(back)));
                if (way.equals("setAir")) t(n + " name", back.hasCustomName() && back.getName().equals("Мой"));
                if (way.equals("destroyBlock")) {
                    IBigStore twice = place(clone, pos.east(3));
                    t(n + " copy is empty", twice != null && count(twice).isEmpty(), twice);
                    clear(pos.east(3));
                }
            }
        }
        for (EntityItem i : drops(O)) i.setDead();
        IBigStore st = iron(O, IronChestType.GOLD); fill(st, 1);
        Map<String, Long> before = count(st);
        w.destroyBlock(O, true);
        Map<String, Long> now = new TreeMap<>(); for (EntityItem i : drops(O)) add(now, i.getItem());
        Long self = now.remove("ironchest:iron_chest@1");
        t("gold without upgrades breaks as before", before.equals(now) && self == 1L, diff(before, now), self);
        big(O, Tier.DRACONIUM); w.destroyBlock(O, true);
        t("empty new chest drops itself", drops(O).stream().filter(i -> i.getItem().getItem() == Item.getItemFromBlock(ChestPlus.BLOCK) && !i.getItem().hasTagCompound() && i.getItem().getMetadata() == 1).count() == 1);
        for (EntityItem i : drops(O)) i.setDead();
        st = big(O, Tier.DRACONIUM); st.cpCells().set(3, new ItemStack(Items.APPLE)); w.setBlockToAir(O);
        EntityItem d = drops(O).get(0);
        d.attackEntityFrom(DamageSource.LAVA, 100); d.attackEntityFrom(DamageSource.causeExplosionDamage((Explosion) null), 100); d.setFire(100);
        NBTTagCompound tag = new NBTTagCompound(); d.writeEntityToNBT(tag);
        for (int i = 0; i < 7000; i++) d.onUpdate();
        t("item survives lava, blast, 7000 ticks", !d.isDead && tag.getShort("Age") == -32768, d.isDead, tag.getShort("Age"), d.posX, d.posY, d.posZ, d.getItem());
        d.setDead();
    }

    void recipes() {
        String[][] r = {{"ironchest:iron_chest", "2", "modernbackports:netherite_ingot", "minecraft:diamond"}, {"ironchest:iron_chest", "5", "modernbackports:netherite_ingot", "minecraft:diamond"},
            {"chestplus:big_chest", "0", "draconicevolution:draconium_block", "draconicevolution:wyvern_core"}, {"chestplus:big_chest", "1", "draconicevolution:draconic_block", "draconicevolution:awakened_core"},
            {"chestplus:big_chest", "2", "draconicevolution:chaos_shard", "draconicevolution:chaotic_core"}};
        for (int i = 0; i < r.length; i++) {
            if (item(r[i][2]) == null) { System.out.println("CPCHECK skip recipe " + r[i][2]); continue; }
            int from = Integer.parseInt(r[i][1]);
            IBigStore st = i < 2 ? iron(O, IronChestType.VALUES[from]) : big(O, Tier.of(from));
            upgrades(st, 3); fill(st, 1); Map<String, Long> before = count(st);
            w.setBlockToAir(O); ItemStack chest = single("recipe " + i, O);
            InventoryCrafting g = new InventoryCrafting(new Container() { public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer q) { return true; } }, 3, 3);
            for (int k = 0; k < 9; k++) g.setInventorySlotContents(k, k == 4 ? chest : new ItemStack(item(r[i][k % 2 == 0 ? 2 : 3])));
            IRecipe rec = CraftingManager.findMatchingRecipe(g, w);
            t("recipe found " + i, rec != null);
            if (rec == null) continue;
            ItemStack out = rec.getCraftingResult(g);
            int want = i < 2 ? 0 : i - 1;
            t("recipe result " + i, out.getMetadata() == want && Packing.isPacked(out), out);
            IBigStore back = place(out, O);
            t("recipe contents " + i, back != null && before.equals(count(back)) && back.getSizeInventory() == Tier.of(want).cells);
        }
    }

    void compat() {
        // chest changer
        IBigStore st = iron(O, IronChestType.GOLD); upgrades(st, 4); fill(st, 1); Map<String, Long> before = count(st);
        for (Item it : Item.REGISTRY) {
            if (it.getRegistryName().toString().equals("ironchest:gold_diamond_chest_upgrade")) {
                ItemStack ch = new ItemStack(it); p.setHeldItem(EnumHand.MAIN_HAND, ch);
                it.onItemUseFirst(p, w, O, EnumFacing.UP, 0, 0, 0, EnumHand.MAIN_HAND);
            }
        }
        st = (IBigStore) w.getTileEntity(O);
        t("chest changer gold -> diamond", st.getSizeInventory() == 108 && before.equals(count(st)) && drops(O).isEmpty(), st.getSizeInventory(), diff(before, count(st)), drops(O).size());
        for (int k = 0; k < 2; k++) {
            st = k == 0 ? iron(O, IronChestType.DIAMOND) : big(O, Tier.CHAOTIC);
            for (int i = 0; i < 5; i++) st.cpUpgrades().setInventorySlotContents(i, up(4));
            Container c;
            wipe();
            for (int i = 0; i < 60; i++) { ItemStack s = kinds()[R.nextInt(6)].copy(); s.setCount(1 + R.nextInt(s.getMaxStackSize() * 3)); st.cpCells().set(R.nextInt(st.getSizeInventory()), s); }
            c = open(st); before = countAll(st);
            if (Loader.isModLoaded("chestsort")) {
                int[] ranks = new int[st.getSizeInventory()]; for (int i = 0; i < ranks.length; i++) ranks[i] = Item.getIdFromItem(st.cpCells().get(i).getItem());
                int[] g = chestsort.SortGroups.containerGroup(c, p, 9);
                t("chestsort sees cells", g != null && g.length == ranks.length && g[0] == 0);
                boolean done = chestsort.SortServer.sort(p, 55, chestsort.MsgSort.TARGET_CONTAINER, ranks);
                t("chestsort sorts", done && before.equals(countAll(st)) && !st.cpCells().get(0).isEmpty() && st.cpCells().get(10).isEmpty(), done);
            }
            for (int i = 0; i < 40; i++) { ItemStack s = kinds()[R.nextInt(6)].copy(); s.setCount(9 % s.getMaxStackSize() + 1); st.cpCells().set(20 + i, s); }
            before = countAll(st);
            if (Loader.isModLoaded("inventorysorter")) {
                try {
                    Class<?> cc = Class.forName("cpw.mods.inventorysorter.ContainerContext"), a = Class.forName("cpw.mods.inventorysorter.Action");
                    java.lang.reflect.Constructor<?> n = cc.getConstructor(Slot.class, EntityPlayerMP.class); n.setAccessible(true);
                    java.lang.reflect.Method ex = a.getMethod("execute", cc); ex.setAccessible(true);
                    ex.invoke(a.getEnumConstants()[0], n.newInstance(c.getSlot(30), p));
                    t("middle click sorts", before.equals(countAll(st)) && st.cpCells().get(12).isEmpty(), diff(before, countAll(st)));
                    for (int i = 0; i < 300; i++) ex.invoke(a.getEnumConstants()[1 + R.nextInt(2)], n.newInstance(c.getSlot(R.nextInt(2) == 0 ? R.nextInt(8) : st.getSizeInventory() + R.nextInt(36)), p));
                    t("wheel moves", before.equals(countAll(st)), diff(before, countAll(st)));
                } catch (ReflectiveOperationException x) { t("inventorysorter", false, x, x.getCause()); }
            }
            if (Loader.isModLoaded("quark")) {
                for (int i = 0; i < 200; i++) {
                    if (i % 2 == 0) vazkii.quark.base.handler.DropoffHandler.restock(p, R.nextBoolean()); else vazkii.quark.base.handler.DropoffHandler.dropoff(p, R.nextBoolean(), true);
                    if (!before.equals(countAll(st))) { t("quark buttons", false, i, diff(before, countAll(st))); break; }
                    if (i == 199) t("quark buttons", true);
                }
                wipe(); vazkii.quark.base.handler.DropoffHandler.restock(p, false);
                t("quark extract fills player", !p.inventory.isEmpty());
                wipe();
            }
            p.openContainer = p.inventoryContainer;
            if (Loader.isModLoaded("carryon")) {
                upgrades(st, 4); fill(st, 1); before = count(st);
                ItemStack held = new ItemStack(tschipp.carryon.common.handler.RegistrationHandler.itemTile);
                TileEntity te = (TileEntity) st; IBlockState state = w.getBlockState(O);
                boolean s = tschipp.carryon.common.item.ItemTile.storeTileData(te, w, O, state, held);
                w.removeTileEntity(O); w.setBlockToAir(O);
                t("carry on picks up", s && drops(O).isEmpty() && held.getTagCompound().toString().length() < 600, drops(O).size(), held.getTagCompound().toString().length());
                p.setHeldItem(EnumHand.MAIN_HAND, held);
                held.getItem().onItemUse(p, w, O.down(), EnumHand.MAIN_HAND, EnumFacing.UP, .5f, 1, .5f);
                TileEntity b = w.getTileEntity(O);
                t("carry on puts back", b instanceof IBigStore && before.equals(count((IBigStore) b)), b);
                wipe();
            }
        }
        if (Loader.isModLoaded("carryon")) { // old chest without upgrades
            st = iron(O, IronChestType.IRON); fill(st, 1); before = count(st);
            ItemStack held = new ItemStack(tschipp.carryon.common.handler.RegistrationHandler.itemTile);
            tschipp.carryon.common.item.ItemTile.storeTileData((TileEntity) st, w, O, w.getBlockState(O), held);
            w.removeTileEntity(O); w.setBlockToAir(O); p.setHeldItem(EnumHand.MAIN_HAND, held);
            held.getItem().onItemUse(p, w, O.down(), EnumHand.MAIN_HAND, EnumFacing.UP, .5f, 1, .5f);
            t("carry on, plain chest", before.equals(count((IBigStore) w.getTileEntity(O)))); wipe();
        }
        ItemStack packed = new ItemStack(ChestPlus.BLOCK, 1, 3); packed.setTagInfo("chestplus", new NBTTagCompound());
        ItemStack bp = new ItemStack(item("retro_sophisticated_backpacks:backpack_iron"));
        IItemHandler bh = bp.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
        if (bh == null) System.out.println("CPCHECK note: backpack item has no open handler " + bp);
        else t("backpack refuses packed chest", bh.insertItem(0, packed, true) == packed && bh.insertItem(0, new ItemStack(Items.APPLE), true).isEmpty());
    }

    static final BlockPos H = O.add(-4, 0, -4), H2 = O.add(4, 0, -4);
    Map<String, Long> hopperBefore;

    Map<String, Long> hopperCount() {
        Map<String, Long> m = new TreeMap<>();
        for (BlockPos o : new BlockPos[] {H, H2}) for (int y = -1; y <= 1; y++) {
            IInventory i = (IInventory) w.getTileEntity(o.up(y));
            for (int k = 0; k < i.getSizeInventory(); k++) add(m, i.getStackInSlot(k));
        }
        return m;
    }

    void wipe() { p.inventory.clear(); p.inventory.setItemStack(ItemStack.EMPTY); }

    void hoppersStart() {
        for (BlockPos o : new BlockPos[] {H, H2}) {
            IBigStore st = o == H ? iron(o, IronChestType.CRYSTAL) : big(o, Tier.CHAOTIC);
            upgrades(st, 4);
            st.cpCells().set(0, new ItemStack(Blocks.STONE, 5000));
            w.setBlockState(o.up(), Blocks.HOPPER.getStateFromMeta(0)); w.setBlockState(o.down(), Blocks.HOPPER.getStateFromMeta(0));
            ((TileEntityHopper) w.getTileEntity(o.up())).setInventorySlotContents(0, new ItemStack(Blocks.COBBLESTONE, 64));
        }
        w.setBlockState(H.down(2), Blocks.STONE.getDefaultState());
        hopperBefore = hopperCount();
    }

    void hoppersEnd() {
        t("hoppers: totals", hopperBefore.equals(hopperCount()), diff(hopperBefore, hopperCount()));
        for (BlockPos o : new BlockPos[] {H, H2}) {
            IBigStore st = (IBigStore) w.getTileEntity(o); int in = 0; for (ItemStack s : st.cpCells()) if (s.getItem() == Item.getItemFromBlock(Blocks.COBBLESTONE)) in += s.getCount();
            t("hoppers move both ways", in > 20 && st.cpCells().get(0).getCount() < 4980, in, st.cpCells().get(0).getCount());
        }
    }

    // --- restart ---
    static final BlockPos S = O.add(0, 10, 0);

    File file() { return new File(DimensionManager.getCurrentSaveRootDirectory(), "cpcheck.dat"); }

    void restartPrepare() {
        IBigStore a = iron(S, IronChestType.CRYSTAL); upgrades(a, 4); fill(a, 1);
        IBigStore b = big(S.east(3), Tier.CHAOTIC); upgrades(b, 4); fill(b, 1);
        NBTTagCompound n = new NBTTagCompound(); n.setString("want", count(b).toString()); n.setString("wantA", count(a).toString());
        IBigStore c = big(S.west(3), Tier.CHAOTIC); upgrades(c, 4); fill(c, 1); w.setBlockToAir(S.west(3));
        ItemStack s = single("restart", S.west(3)); n.setTag("item", s.writeToNBT(new NBTTagCompound()));
        IBigStore d = big(S.west(3), Tier.CHAOTIC); upgrades(d, 4); fill(d, 1); w.setBlockToAir(S.west(3));
        place(drops(S.west(3)).get(0).getItem(), S.west(3)); for (EntityItem i : drops(S.west(3))) i.setDead();
        try { CompressedStreamTools.write(n, file()); } catch (Exception x) { throw new RuntimeException(x); }
    }

    void restartVerify() {
        if (!file().exists()) { System.out.println("CPCHECK first run"); return; }
        try {
            NBTTagCompound n = CompressedStreamTools.read(file());
            t("after restart: crystal", n.getString("wantA").equals(count((IBigStore) w.getTileEntity(S)).toString()));
            t("after restart: chaotic", n.getString("want").equals(count((IBigStore) w.getTileEntity(S.east(3))).toString()));
            t("after restart: placed from item", n.getString("want").equals(count((IBigStore) w.getTileEntity(S.west(3))).toString()));
            clear(S.up(4));
            IBigStore b = place(new ItemStack(n.getCompoundTag("item")), S.up(4));
            t("after restart: item placed", n.getString("want").equals(count(b).toString()));
            for (int i = -3; i <= 3; i += 3) clear(S.east(i)); clear(S.up(4));
            File dir = new File(DimensionManager.getCurrentSaveRootDirectory(), "chestplus");
            System.out.println("CPCHECK vault files " + dir.list().length + " used " + new File(dir, "used").list().length);
        } catch (Exception x) { x.printStackTrace(); t("restart", false, x); }
    }
}
