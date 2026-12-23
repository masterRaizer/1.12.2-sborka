package backpackplus.check;

import backpackplus.*;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.Capabilities;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.*;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.PlayerInventoryGuiFactory;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.*;
import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.entities.EntityFallingTree;
import com.ferreusveritas.dynamictrees.trees.Species;
import com.ferreusveritas.dynamictrees.util.SafeChunkBounds;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.block.BlockLog;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.*;
import net.minecraft.item.crafting.*;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import nl.requios.effortlessbuilding.helper.InventoryHelper;

@Mod(modid = "backpackplus_check", name = "check", version = "1", dependencies = "after:backpackplus", acceptableRemoteVersions = "*")
public class ServerCheck {
    private final Deque<Object[]> steps = new ArrayDeque<>();
    private int wait, pass, fail;
    private MinecraftServer server;
    private WorldServer world;
    private EntityPlayerMP p;

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        if (System.getProperty("bp.client") != null) return;
        this.server = FMLCommonHandler.instance().getMinecraftServerInstance();
        this.world = this.server.getWorld(0);
        this.p = new EntityPlayerMP(this.server, this.world, new GameProfile(UUID.nameUUIDFromBytes("chk".getBytes()), "chk"), new PlayerInteractionManager(this.world));
        NetworkManager nm = new NetworkManager(EnumPacketDirection.SERVERBOUND) {
            @Override public void sendPacket(Packet<?> packet) {}
        };
        new EmbeddedChannel(nm);
        this.p.connection = new NetHandlerPlayServer(this.server, nm, this.p);
        this.p.interactionManager.setGameType(net.minecraft.world.GameType.SURVIVAL);
        this.p.setPosition(0.5, 5, 0.5);
        if (System.getProperty("bp.only") != null) {
            step("автокрафтер", () -> backpackplus.auto.AutoCheck.run(this.p, this::ok));
            step("итог", () -> {
                System.out.println("BPCHECK pass=" + this.pass + " fail=" + this.fail);
                this.server.initiateShutdown();
            });
            MinecraftForge.EVENT_BUS.register(this);
            return;
        }
        step("уровни и места", this::tiers);
        step("крафт уровней", this::crafting);
        step("288 слотов NBT", this::bigNbt);
        step("старый рюкзак", this::oldBag);
        step("окно и верстак", this::gui);
        step("верстак: повторный вход", this::gui2);
        for (int mode = 0; mode < 3; mode++) {
            int m = mode;
            step("перенос из JEI " + m, () -> this.jei(m));
        }
        step("сортировка", this::sorting);
        step("сортировка обычная", this::vanillaGrid);
        step("дерево", () -> this.tree(0));
        step("дерево, полный рюкзак", () -> this.tree(1));
        step("дерево, сбор выключен", () -> this.tree(2));
        step("дерево, Удача 4", () -> this.tree(3));
        for (int mode = 0; mode < 3; mode++) {
            int m = mode;
            step("DT " + m, () -> this.dynamicTree(m));
            step(200, "DT итог " + m, () -> this.dynamicResult(m));
        }
        step("снабжение", this::supply);
        step("Effortless", this::effortless);
        step("автокрафтер", () -> backpackplus.auto.AutoCheck.run(this.p, this::ok));
        step("итог", () -> {
            System.out.println("BPCHECK pass=" + this.pass + " fail=" + this.fail);
            this.server.initiateShutdown();
        });
        MinecraftForge.EVENT_BUS.register(this);
    }

    interface Body { void run() throws Exception; }

    private void step(String name, Body b) { step(2, name, b); }

    private void step(int delay, String name, Body b) { this.steps.add(new Object[] {delay, name, b}); }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        this.world.resetUpdateEntityTick();
        if (e.phase != TickEvent.Phase.END || this.steps.isEmpty() || this.wait++ < (int) this.steps.peek()[0]) return;
        this.wait = 0;
        Object[] s = this.steps.remove();
        try {
            ((Body) s[2]).run();
        } catch (Throwable t) {
            this.fail++;
            System.out.println("BPCHECK FAIL " + s[1] + ": " + t);
            t.printStackTrace(System.out);
        }
    }

    void ok(String name, Object got, Object want) {
        boolean good = Objects.equals(String.valueOf(got), String.valueOf(want));
        if (good) this.pass++; else this.fail++;
        System.out.println("BPCHECK " + (good ? "ok   " : "FAIL ") + name + ": " + got + (good ? "" : " ожидалось " + want));
    }

    static Item item(String id) {
        Item i = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (i == null || i == Items.AIR) throw new IllegalStateException("нет " + id);
        return i;
    }

    static ItemStack base(String name) { return new ItemStack(item("retro_sophisticated_backpacks:" + name)); }

    static ItemStack own(String name) { return new ItemStack(item("backpackplus:" + name)); }

    static BackpackWrapper wrap(ItemStack s) { return s.getCapability(Capabilities.BACKPACK_CAPABILITY, null); }

    static void put(BackpackWrapper b, int slot, ItemStack s) { b.getBackpackItemStackHandler().setStackInSlot(slot, s); }

    static void up(BackpackWrapper b, int slot, ItemStack s) { b.getUpgradeItemStackHandler().setStackInSlot(slot, s); }

    static ItemStack reload(ItemStack s) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        CompressedStreamTools.writeCompressed(s.writeToNBT(new NBTTagCompound()), out);
        return new ItemStack(CompressedStreamTools.readCompressed(new java.io.ByteArrayInputStream(out.toByteArray())));
    }

    static long count(BackpackWrapper b, Item i) {
        long n = 0;
        for (int s = 0; s < b.getSlots(); s++) if (b.getStackInSlot(s).getItem() == i) n += b.getStackInSlot(s).getCount();
        return n;
    }

    private long invCount(Item i) {
        long n = 0;
        for (ItemStack s : this.p.inventory.mainInventory) if (s.getItem() == i) n += s.getCount();
        return n;
    }

    private long ground(Item i) {
        long n = 0;
        for (net.minecraft.entity.Entity e : this.world.loadedEntityList) if (!e.isDead && e instanceof EntityItem && ((EntityItem) e).getItem().getItem() == i) n += ((EntityItem) e).getItem().getCount();
        return n;
    }

    private void clearWorld() {
        for (net.minecraft.entity.Entity e : new ArrayList<>(this.world.loadedEntityList)) if (e instanceof EntityItem) e.setDead();
    }

    private void tiers() {
        String[] names = {"retro_sophisticated_backpacks:backpack_leather", "retro_sophisticated_backpacks:backpack_iron", "retro_sophisticated_backpacks:backpack_gold",
            "retro_sophisticated_backpacks:backpack_diamond", "retro_sophisticated_backpacks:backpack_obsidian", "backpackplus:backpack_draconic", "backpackplus:backpack_awakened", "backpackplus:backpack_chaotic"};
        String[] want = {"27/14", "54/15", "81/16", "108/18", "120/20", "168/22", "216/24", "288/25"};
        for (int i = 0; i < names.length; i++) {
            BackpackWrapper b = wrap(new ItemStack(item(names[i])));
            ok(names[i], b.getSlots() + "/" + b.getUpgradeItemStackHandler().getSlots(), want[i]);
        }
    }

    private static InventoryCrafting grid(ItemStack... in) {
        InventoryCrafting g = new InventoryCrafting(new Container() {
            @Override public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer x) { return true; }
        }, 3, 3);
        for (int i = 0; i < 9; i++) g.setInventorySlotContents(i, in[i]);
        return g;
    }

    private ItemStack craft(ItemStack... in) {
        InventoryCrafting g = grid(in);
        IRecipe r = CraftingManager.findMatchingRecipe(g, this.world);
        return r == null ? ItemStack.EMPTY : r.getCraftingResult(g);
    }

    private void crafting() throws Exception {
        String d = "draconicevolution:";
        ItemStack bag = base("backpack_obsidian");
        BackpackWrapper b = wrap(bag);
        for (int i = 0; i < b.getSlots(); i++) {
            ItemStack s = new ItemStack(Blocks.STONE, 1 + i % 64, i % 7);
            s.setTagInfo("n", new NBTTagInt(i));
            put(b, i, s);
        }
        for (int i = 0; i < 20; i++) up(b, i, base(i == 0 ? "pickup_upgrade" : i == 1 ? "crafting_upgrade" : "feeding_upgrade"));
        b.setMainColor(0x123456);
        b.setAccentColor(0x654321);
        b.setMemoryStack(5, true);
        b.setSlotLocked(7, true);
        bag.setStackDisplayName("Мой");
        String[][] tiers = {{"backpackplus:backpack_draconic", "draconium_block", "wyvern_core"}, {"backpackplus:backpack_awakened", "draconic_block", "awakened_core"}, {"backpackplus:backpack_chaotic", "chaos_shard", "chaotic_core"}};
        for (String[] t : tiers) {
            ItemStack u = new ItemStack(item(d + t[1])), n = new ItemStack(item(d + t[2]));
            ItemStack out = craft(u, n, u, n, reload(bag), n, u, n, u);
            ok("крафт " + t[0], out.getItem().getRegistryName(), t[0]);
            BackpackWrapper o = wrap(out);
            int same = 0, ups = 0;
            for (int i = 0; i < 120; i++) if (ItemStack.areItemStacksEqual(b.getStackInSlot(i), o.getStackInSlot(i))) same++;
            for (int i = 0; i < 20; i++) if (!o.getUpgradeItemStackHandler().getStackInSlot(i).isEmpty()) ups++;
            ok("  содержимое/улучшения/размер", same + "/" + ups + "/" + o.getSlots() + "/" + o.getUpgradeItemStackHandler().getSlots(),
                "120/20/" + (t[0].contains("draconic") ? "168/22" : t[0].contains("awak") ? "216/24" : "288/25"));
            ok("  цвета, память, замок, имя", Integer.toHexString(o.getMainColor()) + Integer.toHexString(o.getAccentColor()) + o.isSlotMemorized(5) + o.isSlotLocked(7) + "", "123456654321truetrue");
            bag = out;
        }
        ItemStack g = new ItemStack(Items.DIAMOND), c = new ItemStack(Blocks.CHEST), i = new ItemStack(Items.IRON_INGOT), au = new ItemStack(Items.GOLD_INGOT);
        ok("крафт верстака", craft(g, c, g, c, base("crafting_upgrade"), c, g, c, g).getItem().getRegistryName(), "backpackplus:big_crafting_upgrade");
        ok("крафт снабжения", craft(i, new ItemStack(Blocks.HOPPER), i, au, base("upgrade_base"), au, i, c, i).getItem().getRegistryName(), "backpackplus:supply_upgrade");
    }

    private ItemStack chaotic;

    private void bigNbt() throws Exception {
        this.chaotic = own("backpack_chaotic");
        BackpackWrapper b = wrap(this.chaotic);
        List<Item> all = new ArrayList<>(ForgeRegistries.ITEMS.getValuesCollection());
        for (int i = 0; i < 288; i++) {
            ItemStack s = new ItemStack(all.get((i * 7 + 1) % all.size()), 1);
            if (s.isEmpty() || wrap(s) != null) s = new ItemStack(Blocks.STONE);
            s.setCount(s.getMaxStackSize());
            put(b, i, s);
        }
        up(b, 0, own("big_crafting_upgrade"));
        for (int i = 1; i < 25; i++) up(b, i, base(i % 2 == 0 ? "advanced_pickup_upgrade" : "advanced_feeding_upgrade"));
        ItemStack back = reload(this.chaotic);
        BackpackWrapper r = wrap(back);
        int same = 0, ups = 0;
        for (int i = 0; i < 288; i++) if (ItemStack.areItemStacksEqual(b.getStackInSlot(i), r.getStackInSlot(i))) same++;
        for (int i = 0; i < 25; i++) if (!r.getUpgradeItemStackHandler().getStackInSlot(i).isEmpty()) ups++;
        ok("288 слотов + 25 улучшений после сохранения", same + "/" + ups, "288/25");
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        buf.writeItemStack(this.chaotic);
        System.out.println("BPCHECK info размер в пакете, байт: " + buf.writerIndex());
        ok("пакет меньше 2 МБ", buf.writerIndex() < 2000000, true);
        ItemStack net = buf.readItemStack();
        ok("пакет читается, слот 287", ItemStack.areItemStacksEqual(wrap(net).getStackInSlot(287), b.getStackInSlot(287)), true);
    }

    private void oldBag() {
        ItemStack s = base("backpack_obsidian");
        put(wrap(s), 119, new ItemStack(Items.DIAMOND, 3));
        NBTTagCompound nbt = s.writeToNBT(new NBTTagCompound());
        ok("в данных есть размер", nbt.toString().contains("UpgradeSlotsSize:20"), true);
        try {
            NBTTagCompound old = JsonToNBT.getTagFromJson(nbt.toString().replace("UpgradeSlotsSize:20", "UpgradeSlotsSize:10"));
            BackpackWrapper b = wrap(new ItemStack(old));
            ok("рюкзак со старыми 10 местами", b.getUpgradeItemStackHandler().getSlots() + "/" + b.getSlots() + "/" + b.getStackInSlot(119).getCount(), "20/120/3");
        } catch (NBTException e) {
            throw new IllegalStateException(e);
        }
    }

    private Container open(ItemStack bag) {
        this.p.inventory.clear();
        this.p.inventory.currentItem = 0;
        this.p.setHeldItem(EnumHand.MAIN_HAND, bag);
        PlayerInventoryGuiFactory.INSTANCE.open(this.p, EnumHand.MAIN_HAND);
        for (int i = 0; i < 2; i++) this.openTab(i);
        return this.p.openContainer;
    }

    /** The changed upgrade goes to the client, which asks to recompute the recipe. */
    private void answer() {
        this.p.openContainer.detectAndSendChanges();
        for (int i = 0; i < 2; i++) this.openTab(i);
    }

    /** The client tells the server which crafting tab is open. */
    private void openTab(int i) {
        Object sh = ((com.cleanroommc.modularui.screen.ModularContainer) this.p.openContainer).getSyncManager().findSyncHandlerNullable("crafting_delegation_" + i, 0);
            ((com.cleanroommc.retrosophisticatedbackpacks.sync.DelegatedCraftingStackHandlerSH) sh).readOnServer(1, new PacketBuffer(Unpooled.buffer()));
    }

    private static List<Slot> slots(Container c, Class<?> type) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : c.inventorySlots) if (type.isInstance(s)) out.add(s);
        return out;
    }

    private void click(Slot s, int button, ClickType type) {
        this.p.openContainer.slotClick(s.slotNumber, button, type, this.p);
        this.answer();
    }

    private void cursor(ItemStack s) { this.p.inventory.setItemStack(s); }

    private void gui() {
        ItemStack bag = own("backpack_chaotic");
        BackpackWrapper b = wrap(bag);
        up(b, 0, own("big_crafting_upgrade"));
        up(b, 1, base("crafting_upgrade"));
        for (int i = 0; i < 170; i++) put(b, i, new ItemStack(Items.IRON_INGOT, 64));
        for (int i = 170; i < 200; i++) put(b, i, new ItemStack(Blocks.PLANKS, 64));
        Container c = open(bag);
        ok("окно открылось", c.getClass().getSimpleName(), "BackpackContainer");
        ok("слоты рюкзака/улучшений", slots(c, ModularBackpackSlot.class).size() + "/" + slots(c, ModularUpgradeSlot.class).size(), "288/25");
        List<Slot> g = new ArrayList<>();
        for (Slot s : slots(c, BigSlot.class)) if (((BigSlot) s).upgradeSlot == 0) g.add(s);
        ok("слоты сетки", g.size(), 9);
        BigMatrixHandler m = ((BigSlot) g.get(0)).matrix();
        // набор кликами
        for (int i = 0; i < 9; i++) {
            cursor(new ItemStack(Items.IRON_INGOT, 1));
            click(g.get(i), 0, ClickType.PICKUP);
        }
        ok("рецепт найден", m.getStackInSlot(9).toString(), "1xtile.blockIron@0");
        BackpackWrapper live = ((BigCrafting.ContainerAccess) c).bp$bag();
        BigCrafting.fill(this.p, live, ((BigCrafting.ContainerAccess) c).bp$crafting(0), m);
        ok("после «+» в слоте", m.getStackInSlot(0).getCount(), (170 * 64 + 9) / 9);
        ok("железо не потеряно", count(live, Items.IRON_INGOT) + sum(m), 170 * 64 + 9);
        cursor(new ItemStack(Items.IRON_INGOT, 64));
        for (int i = 0; i < 150; i++) {
            cursor(new ItemStack(Items.IRON_INGOT, 64));
            click(g.get(0), 0, ClickType.PICKUP);
        }
        ok("предел 10 000", m.getStackInSlot(0).getCount(), 10000);
        ok("остаток на курсоре", this.p.inventory.getItemStack().getCount() > 0, true);
        cursor(ItemStack.EMPTY);
        click(g.get(0), 0, ClickType.PICKUP);
        ok("берётся не больше стака", this.p.inventory.getItemStack().getCount() + "/" + m.getStackInSlot(0).getCount(), "64/9936");
        click(g.get(0), 0, ClickType.PICKUP_ALL);
        ok("двойной клик не даёт больше стака", this.p.inventory.getItemStack().getCount() <= 64, true);
        cursor(new ItemStack(Items.DIAMOND, 5));
        click(g.get(0), 0, ClickType.PICKUP);
        ok("чужой предмет не вытесняет", m.getStackInSlot(0).getItem() == Items.IRON_INGOT && this.p.inventory.getItemStack().getItem() == Items.DIAMOND, true);
        cursor(ItemStack.EMPTY);
        int before = m.getStackInSlot(0).getCount();
        click(g.get(0), 3, ClickType.SWAP);
        click(g.get(0), 1, ClickType.THROW);
        ok("цифра и Ctrl+Q не трогают", m.getStackInSlot(0).getCount(), before);
        Slot upgrade = slots(c, ModularUpgradeSlot.class).get(0);
        ok("полное улучшение не вынуть", upgrade.canTakeStack(this.p), false);
        // массовый крафт
        long iron = sum(m), blocks = 0;
        Slot result = null;
        for (Slot s : slots(c, IndexedModularCraftingSlot.class)) if (((IndexedModularCraftingSlot) s).getUpgradeSlotIndex() == 0) result = s;
        int crafts = Integer.MAX_VALUE;
        for (int i = 0; i < 9; i++) crafts = Math.min(crafts, m.getStackInSlot(i).getCount());
        Item block = Item.getItemFromBlock(Blocks.IRON_BLOCK);
        click(result, 0, ClickType.QUICK_MOVE);
        blocks = count(live, block) + invCount(block);
        ok("Shift: блоков", blocks, crafts);
        ok("Shift: железа ушло", iron - sum(m), 9L * crafts);
        ok("на землю не выпало", ground(block), 0);
        BigCrafting.empty(this.p, live, ((BigCrafting.ContainerAccess) c).bp$crafting(0), m);
        System.out.println("BPCHECK info после «-» в сетке: " + sum(m));
        for (int i = 0; i < 9; i++) m.setStackInSlot(i, new ItemStack(Items.IRON_INGOT, 10000));
        c.detectAndSendChanges();
        this.saved = this.p.getHeldItemMainhand();
        this.p.closeContainer();
    }

    private ItemStack saved;

    private static long sum(BigMatrixHandler m) {
        long n = 0;
        for (int i = 0; i < 9; i++) n += m.getStackInSlot(i).getCount();
        return n;
    }

    private void gui2() throws Exception {
        ItemStack bag = reload(this.saved);
        BigMatrixHandler m = (BigMatrixHandler) ((CraftingUpgradeWrapper) Bags.upgrade(wrap(bag).getUpgradeItemStackHandler().getStackInSlot(0))).getCraftMatrix();
        ok("10 000 x9 после перезахода", sum(m), 90000);
        BackpackWrapper b = wrap(bag);
        long blocks = count(b, Item.getItemFromBlock(Blocks.IRON_BLOCK));
        // мало места: крафт должен остановиться
        for (int i = 0; i < 288; i++) if (i != 100) put(b, i, new ItemStack(Items.DIAMOND_SWORD));
        put(b, 100, ItemStack.EMPTY);
        Container c = open(bag);
        for (int i = 1; i < 36; i++) this.p.inventory.mainInventory.set(i, new ItemStack(Items.DIAMOND_SWORD));
        Slot result = slots(c, IndexedModularCraftingSlot.class).get(0);
        for (Slot s : slots(c, IndexedModularCraftingSlot.class)) if (((IndexedModularCraftingSlot) s).getUpgradeSlotIndex() == 0) result = s;
        m = ((BigSlot) slots(c, BigSlot.class).stream().filter(s -> ((BigSlot) s).upgradeSlot == 0).findFirst().get()).matrix();
        this.answer();
        click(result, 0, ClickType.QUICK_MOVE);
        BackpackWrapper dbg = ((BigCrafting.ContainerAccess) c).bp$bag();
        System.out.println("BPCHECK info результат " + m.getStackInSlot(9) + " слот100 " + dbg.getStackInSlot(100) + " место " + Bags.capacity(dbg, new ItemStack(Blocks.IRON_BLOCK), 999) + " сетка " + ((BigCrafting.ContainerAccess) c).bp$crafting(0).getStackInSlot(0) + " слот " + result.getStack() + " " + result.canTakeStack(this.p));
        ok("мало места: скрафчено 64, остаток цел", count(((BigCrafting.ContainerAccess) c).bp$bag(), Item.getItemFromBlock(Blocks.IRON_BLOCK)) + "/" + sum(m), "64/" + (90000 - 576));
        // рецепт с возвратом тары: торт
        for (int i = 0; i < 9; i++) m.setStackInSlot(i, ItemStack.EMPTY);
        BackpackWrapper live = ((BigCrafting.ContainerAccess) c).bp$bag();
        for (int i = 0; i < 288; i++) put(live, i, ItemStack.EMPTY);
        ItemStack[] cake = {new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.SUGAR, 500), new ItemStack(Items.EGG, 500), new ItemStack(Items.SUGAR, 500), new ItemStack(Items.WHEAT, 500), new ItemStack(Items.WHEAT, 500), new ItemStack(Items.WHEAT, 500)};
        for (int i = 0; i < 9; i++) m.setStackInSlot(i, cake[i]);
        this.answer();
        click(result, 0, ClickType.QUICK_MOVE);
        long buckets = count(live, Items.BUCKET);
        for (int i = 0; i < 9; i++) if (m.getStackInSlot(i).getItem() == Items.BUCKET) buckets += m.getStackInSlot(i).getCount();
        ok("торт: 1 торт, 3 ведра", count(live, Items.CAKE) + invCount(Items.CAKE) + "/" + buckets + "/" + m.getStackInSlot(3).getCount(), "1/3/499");
        this.p.closeContainer();
    }

    /** JEI «+» while the grid holds an oversized stack: nothing is lost, doubled or thrown on the ground. */
    private void jei(int mode) {
        {
            clearWorld();
            ItemStack bag = own("backpack_chaotic");
            up(wrap(bag), 0, own("big_crafting_upgrade"));
            Container c = open(bag);
            BackpackWrapper b = ((BigCrafting.ContainerAccess) c).bp$bag();
            List<Integer> grid = new ArrayList<>(), inv = new ArrayList<>();
            for (Slot s : slots(c, BigSlot.class)) if (((BigSlot) s).upgradeSlot == 0) grid.add(s.slotNumber);
            for (Slot s : c.inventorySlots) if (s instanceof ModularBackpackSlot || s.inventory == this.p.inventory) inv.add(s.slotNumber);
            BigMatrixHandler m = ((BigSlot) c.getSlot(grid.get(0))).matrix();
            m.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2077));
            if (mode < 2) {
                put(b, 5, new ItemStack(Items.IRON_INGOT, 64));
            } else {
                for (int i = 0; i < 288; i++) put(b, i, new ItemStack(Items.DIAMOND_SWORD));
                for (int i = 1; i < 36; i++) this.p.inventory.mainInventory.set(i, new ItemStack(Items.DIAMOND_SWORD));
                this.p.inventory.mainInventory.set(20, new ItemStack(Items.IRON_INGOT, 60));
            }
            this.answer();
            long had = sum(m) + count(b, Items.IRON_INGOT) + invCount(Items.IRON_INGOT);
            Map<Integer, Integer> map = new HashMap<>();
            for (int i = 0; i < 9; i++) map.put(i, grid.get(0));
            mezz.jei.transfer.BasicRecipeTransferHandlerServer.setItems(this.p, map, grid, inv, mode != 1, true);
            String n = "JEI " + (mode == 0 ? "Shift: " : mode == 1 ? "обычный: " : "нет места: ");
            ok(n + "железа всего", sum(m) + count(b, Items.IRON_INGOT) + invCount(Items.IRON_INGOT), had);
            ok(n + "на земле", ground(Items.IRON_INGOT), 0);
            ok(n + "в слотах сетки", m.getStackInSlot(0).getCount() + "/" + m.getStackInSlot(8).getCount(), mode == 0 ? "237/237" : mode == 1 ? "1/1" : "2073/0");
            this.p.closeContainer();
        }
    }

    private void sorting() {
        ItemStack bag = own("backpack_chaotic");
        BackpackWrapper b = wrap(bag);
        for (int i = 0; i < 288; i += 2) put(b, i, new ItemStack(i % 4 == 0 ? Items.APPLE : Items.STICK, 10));
        ItemStack client = bag.copy();
        com.cleanroommc.retrosophisticatedbackpacks.backpack.BackpackInventoryHelper.INSTANCE.sortInventory(wrap(client));
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        SortSync.write(wrap(client), buf);
        ok("пакет сортировки < 32 КБ", buf.writerIndex() < 32767, true);
        SortSync.read(b, buf);
        ok("сортировка: предметы целы", count(b, Items.APPLE) + "/" + count(b, Items.STICK), "720/720");
        int same = 0;
        for (int i = 0; i < 288; i++) if (ItemStack.areItemStacksEqual(b.getStackInSlot(i), wrap(client).getStackInSlot(i))) same++;
        ok("порядок как у клиента", same, 288);
        // поддельный пакет
        PacketBuffer fake = new PacketBuffer(Unpooled.buffer());
        ItemStack cheat = client.copy();
        put(wrap(cheat), 200, new ItemStack(Items.DIAMOND, 64));
        SortSync.write(wrap(cheat), fake);
        SortSync.read(b, fake);
        ok("поддельный пакет не создаёт алмазы", count(b, Items.DIAMOND) + "/" + count(b, Items.APPLE), "0/720");
    }

    private void vanillaGrid() {
        ItemStack bag = base("backpack_leather");
        up(wrap(bag), 0, base("crafting_upgrade"));
        Container c = open(bag);
        Slot g = slots(c, BigSlot.class).get(0);
        cursor(new ItemStack(Blocks.LOG, 64));
        click(g, 0, ClickType.PICKUP);
        cursor(new ItemStack(Blocks.LOG, 64));
        click(g, 0, ClickType.PICKUP);
        ok("обычный верстак: предел 64", g.getStack().getCount(), 64);
        cursor(ItemStack.EMPTY);
        Slot result = null;
        for (Slot s : slots(c, IndexedModularCraftingSlot.class)) if (((IndexedModularCraftingSlot) s).getUpgradeSlotIndex() == 0) result = s;
        click(result, 0, ClickType.QUICK_MOVE);
        Item planks = Item.getItemFromBlock(Blocks.PLANKS);
        System.out.println("BPCHECK info обычный верстак Shift: досок " + (invCount(planks) + count(((BigCrafting.ContainerAccess) c).bp$bag(), planks)) + ", брёвен " + g.getStack().getCount());
        ok("обычный верстак: сохранение", 4 * (64 - g.getStack().getCount()), invCount(planks) + count(((BigCrafting.ContainerAccess) c).bp$bag(), planks));
        this.p.closeContainer();
    }

    /** mode 0 = place for everything, 1 = one free place for one stack of 5, 2 = «Сбор» off. */
    private BackpackWrapper pickupBag(int mode, Item wood, int meta) {
        ItemStack bag = base("backpack_iron");
        BackpackWrapper b = wrap(bag);
        ItemStack pick = base("pickup_upgrade");
        NBTTagCompound tag = pick.writeToNBT(new NBTTagCompound());
        up(b, 0, pick);
        UpgradeWrapper<?> w = Bags.upgrade(b.getUpgradeItemStackHandler().getStackInSlot(0));
        NBTTagCompound nbt = ((PickupUpgradeWrapper) w).serializeNBT();
        nbt.getCompoundTag("PackAutoPickupRules").setBoolean("Instant", mode != 2);
        NBTTagList items = new NBTTagList();
        for (String id : new String[] {"minecraft:log", "minecraft:log2", "minecraft:sapling", "minecraft:stick", "minecraft:apple"}) for (int i = 0; i < 6; i++) items.appendTag(new NBTTagString(id + "@" + i));
        nbt.getCompoundTag("PackAutoPickupRules").setTag("Items", items);
        ((PickupUpgradeWrapper) w).deserializeNBT(nbt);
        if (mode == 1) {
            for (int i = 0; i < b.getSlots(); i++) put(b, i, new ItemStack(Items.DIAMOND_SWORD));
            put(b, 0, new ItemStack(wood, 59, meta));
        }
        this.p.inventory.clear();
        this.p.inventory.setInventorySlotContents(9, bag);
        this.p.inventory.currentItem = 0;
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
        return wrap(this.p.inventory.getStackInSlot(9));
    }

    /** A Tinkers hatchet with Fortune 4, built through reflection: Tinkers is only in the full pack. */
    private static ItemStack luckyAxe() throws Exception {
        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        if (Loader.isModLoaded("tconstruct")) {
            Object tool = Class.forName("slimeknights.tconstruct.tools.harvest.TinkerHarvestTools").getField("hatchet").get(null);
            Object iron = Class.forName("slimeknights.tconstruct.tools.TinkerMaterials").getField("iron").get(null);
            axe = (ItemStack) tool.getClass().getMethod("buildItem", List.class).invoke(tool, Arrays.asList(iron, iron, iron));
        }
        axe.addEnchantment(Enchantments.FORTUNE, 4);
        return axe;
    }

    private void tree(int mode) throws Exception {
        clearWorld();
        Item log = Item.getItemFromBlock(Blocks.LOG);
        BlockPos base = new BlockPos(8 + 10 * mode, 4, 8);
        for (int y = 0; y < 8; y++) this.world.setBlockState(base.up(y), Blocks.LOG.getDefaultState(), 2);
        for (BlockPos q : BlockPos.getAllInBox(base.add(-1, 8, -1), base.add(1, 8, 1))) this.world.setBlockState(q, Blocks.LEAVES.getDefaultState().withProperty(net.minecraft.block.BlockLeaves.DECAYABLE, true).withProperty(net.minecraft.block.BlockLeaves.CHECK_DECAY, false), 2);
        BackpackWrapper b = pickupBag(mode, log, 0);
        this.world.getWorldInfo().setWorldTotalTime(1000);
        if (mode == 3) this.p.setHeldItem(EnumHand.MAIN_HAND, luckyAxe());
        long had = count(b, log);
        MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(this.p, base, EnumFacing.NORTH, new Vec3d(0, 0, 0)));
        this.p.interactionManager.tryHarvestBlock(base);
        long bag = count(b, log) - had, floor = ground(log);
        System.out.println("BPCHECK info дерево " + mode + ": в рюкзаке " + bag + ", на земле " + floor);
        if (mode == 3) {
            // packfixes 0.7.0 adds a quarter of the logs per level; the bonus must land in the backpack too
            ok("дерево, Удача 4: в рюкзаке", bag, Loader.isModLoaded("tconstruct") ? 16 : 8);
            ok("дерево, Удача 4: на земле", floor, 0);
            return;
        }
        ok("дерево " + mode + ": всего 8", bag + floor, 8);
        ok("дерево " + mode + ": в рюкзаке", bag, mode == 0 ? 8 : mode == 1 ? 5 : 0);
        ok("дерево " + mode + ": срублено", this.world.isAirBlock(base.up(7)), true);
    }

    private BackpackWrapper dtBag;
    private long dtHad, dtBagNow;

    private void dynamicTree(int mode) {
        clearWorld();
        BlockPos root = new BlockPos(this.world.getSpawnPoint().getX() - 40 + 40 * mode, 3, this.world.getSpawnPoint().getZ());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) this.world.getChunk((root.getX() >> 4) + x, (root.getZ() >> 4) + z);
        Species oak = TreeRegistry.findSpeciesSloppy("oak");
        boolean made = oak.generate(this.world, root, Biomes.FOREST, new Random(5), 8, SafeChunkBounds.ANY);
        ok("DT " + mode + ": дерево выросло", made, true);
        BlockPos cut = root.up();
        Item log = Item.getItemFromBlock(Blocks.LOG);
        this.dtBag = pickupBag(mode, log, 0);
        this.dtHad = count(this.dtBag, log);
        this.p.setPosition(cut.getX() + 2, cut.getY(), cut.getZ());
        this.p.setSneaking(true);
        MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(this.p, cut, EnumFacing.NORTH, new Vec3d(0, 0, 0)));
        this.p.interactionManager.tryHarvestBlock(cut);
        this.dtBagNow = count(this.dtBag, log) - this.dtHad;
    }

    private long dtTotal = -1;

    private void dynamicResult(int mode) {
        Item log = Item.getItemFromBlock(Blocks.LOG);
        long falling = 0;
        for (net.minecraft.entity.Entity e : this.world.loadedEntityList) if (e instanceof EntityFallingTree && !e.isDead) {
            falling++;
            System.out.println("BPCHECK info   падает " + e.getPosition() + " тиков " + e.ticksExisted + " несёт " + ((EntityFallingTree) e).getPayload());
        }
        long bag = count(this.dtBag, log) - this.dtHad, floor = ground(log) + invCount(log);
        System.out.println("BPCHECK info DT " + mode + ": сразу " + this.dtBagNow + ", потом " + bag + ", на земле и в инвентаре " + floor + ", ещё падает " + falling
            + ", саженцы в рюкзаке " + count(this.dtBag, item("dynamictrees:oakseed")));
        if (mode == 0) {
            this.dtTotal = bag + floor;
            ok("DT 0: брёвна в рюкзаке, на земле нет", bag > 0 && floor == 0, true);
        } else {
            ok("DT " + mode + ": всего столько же", bag + floor, this.dtTotal);
            ok("DT " + mode + ": в рюкзаке", bag, mode == 1 ? Math.min(5, this.dtTotal) : 0);
        }
    }

    private void postTick() { FMLCommonHandler.instance().onPlayerPostTick(this.p); }

    private BackpackWrapper supplyBag(boolean hand, boolean blocks) {
        ItemStack bag = base("backpack_iron");
        up(wrap(bag), 0, own("supply_upgrade"));
        SupplyUpgradeWrapper w = (SupplyUpgradeWrapper) Bags.upgrade(wrap(bag).getUpgradeItemStackHandler().getStackInSlot(0));
        w.hand = hand;
        w.blocks = blocks;
        this.p.inventory.clear();
        this.p.inventory.setInventorySlotContents(20, bag);
        this.p.inventory.currentItem = 0;
        return wrap(this.p.inventory.getStackInSlot(20));
    }

    private void supply() {
        Item stone = Item.getItemFromBlock(Blocks.STONE);
        BackpackWrapper b = supplyBag(true, true);
        put(b, 3, new ItemStack(Blocks.STONE, 40));
        put(b, 4, new ItemStack(Blocks.STONE, 40));
        put(b, 5, new ItemStack(Blocks.STONE, 7, 1));
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Blocks.STONE, 1));
        postTick();
        this.p.getHeldItemMainhand().shrink(1);
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        postTick();
        ok("блок кончился: рука/рюкзак", this.p.getHeldItemMainhand().getCount() + "/" + count(b, stone), "64/23");
        this.p.inventory.setInventorySlotContents(15, new ItemStack(Blocks.STONE, 9));
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Blocks.STONE, 1));
        postTick();
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        postTick();
        ok("сначала инвентарь", this.p.getHeldItemMainhand().getCount() + "/" + count(b, stone), "9/23");
        // убрал руками в другой слот: подавать нельзя
        ItemStack moved = this.p.getHeldItemMainhand();
        postTick();
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        this.p.inventory.setInventorySlotContents(16, moved);
        postTick();
        ok("переложил сам: рука пустая", this.p.getHeldItemMainhand().isEmpty(), true);
        // инструмент
        SupplyUpgradeWrapper w = Bags.supplies(b).get(0);
        put(b, 10, new ItemStack(Items.IRON_PICKAXE));
        w.remember(new ItemStack(Items.IRON_PICKAXE));
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE, 1, 249));
        postTick();
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        for (int i = 0; i < 5; i++) postTick();
        ok("сломанная кирка заменена", this.p.getHeldItemMainhand().getItem() == Items.IRON_PICKAXE && b.getStackInSlot(10).isEmpty(), true);
        // не в списке
        put(b, 11, new ItemStack(Items.APPLE, 5));
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.APPLE));
        postTick();
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        for (int i = 0; i < 4; i++) postTick();
        ok("не в списке: не подаётся", this.p.getHeldItemMainhand().isEmpty(), true);
        // выключено
        b = supplyBag(false, true);
        put(b, 3, new ItemStack(Blocks.STONE, 40));
        this.p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Blocks.STONE));
        postTick();
        this.p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        for (int i = 0; i < 4; i++) postTick();
        ok("«В руку ВЫКЛ»: не подаётся", this.p.getHeldItemMainhand().isEmpty(), true);
    }

    private void effortless() throws Exception {
        BackpackWrapper b = supplyBag(true, true);
        put(b, 3, new ItemStack(Blocks.STONE, 40));
        put(b, 9, new ItemStack(Blocks.STONE, 2));
        this.p.inventory.setInventorySlotContents(0, new ItemStack(Blocks.STONE, 10));
        ok("EB: счёт блоков", InventoryHelper.findTotalBlocksInInventory(this.p, Blocks.STONE), 52);
        this.p.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        for (int i = 0; i < 41; i++) InventoryHelper.findItemStackInInventory(this.p, Blocks.STONE).shrink(1);
        ok("EB: расход из рюкзака", InventoryHelper.findTotalBlocksInInventory(this.p, Blocks.STONE), 1);
        BackpackWrapper r = wrap(reload(this.p.inventory.getStackInSlot(20)));
        ok("EB: сохранилось", count(r, Item.getItemFromBlock(Blocks.STONE)), 1);
    }
}
