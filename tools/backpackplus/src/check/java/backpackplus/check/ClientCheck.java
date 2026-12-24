package backpackplus.check;

import backpackplus.*;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import java.io.File;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.*;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.*;

@Mod(modid = "backpackplus_clientcheck", name = "ccheck", version = "1", dependencies = "after:backpackplus", acceptableRemoteVersions = "*")
public class ClientCheck {
    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        MinecraftForge.EVENT_BUS.register(this);
        if (e.getSide().isClient()) MinecraftForge.EVENT_BUS.register(new Driver());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        EntityPlayer p = e.player;
        if (ServerCheck.wrap(p.inventory.getStackInSlot(0)) != null) return;
        p.inventory.clear();
        ItemStack bag = ServerCheck.own("backpack_chaotic");
        BackpackWrapper b = ServerCheck.wrap(bag);
        List<Item> all = new ArrayList<>();
        for (Item i : ForgeRegistries.ITEMS.getValuesCollection()) if (i != Items.AIR && ServerCheck.wrap(new ItemStack(i)) == null && i.getCreativeTab() != null) all.add(i);
        for (int i = 0; i < 280; i++) {
            ItemStack s = new ItemStack(all.get(i * 3 % all.size()));
            s.setCount(s.getMaxStackSize());
            ServerCheck.put(b, i, s);
        }
        for (int i = 100; i < 140; i++) ServerCheck.put(b, i, new ItemStack(Items.IRON_INGOT, 64));
        ServerCheck.put(b, 270, new ItemStack(Items.DIAMOND_SWORD));
        String[] ups = {"crafting_upgrade", "pickup_upgrade", "feeding_upgrade", "deposit_upgrade", "restock_upgrade", "advanced_pickup_upgrade", "advanced_feeding_upgrade"};
        ServerCheck.up(b, 0, ServerCheck.own("big_crafting_upgrade"));
        ServerCheck.up(b, 1, ServerCheck.own("supply_upgrade"));
        for (int i = 2; i < 25; i++) ServerCheck.up(b, i, ServerCheck.base(ups[i % ups.length]));
        if (System.getenv("BPAUTO") != null) {
            for (int i = 0; i < 60; i++) ServerCheck.put(b, i, i < 5 ? new ItemStack(Blocks.IRON_ORE, 64) : i < 8 ? new ItemStack(Items.COAL, 64) : i < 14 ? new ItemStack(Blocks.LOG, 64) : ItemStack.EMPTY);
            ServerCheck.up(b, 2, ServerCheck.own("autocraft_upgrade"));
        }
        p.inventory.setInventorySlotContents(0, bag);
        ItemStack small = ServerCheck.base("backpack_leather");
        ServerCheck.up(ServerCheck.wrap(small), 0, ServerCheck.base("crafting_upgrade"));
        if (System.getenv("BPAUTO") != null) ServerCheck.up(ServerCheck.wrap(small), 0, ServerCheck.own("autocraft_upgrade"));
        p.inventory.setInventorySlotContents(1, small);
        p.inventory.setInventorySlotContents(2, ServerCheck.base("backpack_obsidian"));
        p.inventory.setInventorySlotContents(3, ServerCheck.own("backpack_draconic"));
        p.inventory.setInventorySlotContents(4, ServerCheck.own("backpack_awakened"));
        p.inventory.setInventorySlotContents(5, ServerCheck.own("backpack_chaotic"));
        p.inventory.setInventorySlotContents(6, ServerCheck.own("big_crafting_upgrade"));
        p.inventory.setInventorySlotContents(7, ServerCheck.own("supply_upgrade"));
        String[] placed = {"retro_sophisticated_backpacks:backpack_obsidian", "backpackplus:backpack_draconic", "backpackplus:backpack_awakened", "backpackplus:backpack_chaotic"};
        for (int i = 0; i < 4; i++) p.world.setBlockState(new net.minecraft.util.math.BlockPos(p).add(i * 2 - 3, 0, 3),
            net.minecraft.block.Block.getBlockFromName(placed[i]).getDefaultState());
        p.setGameType(net.minecraft.world.GameType.SURVIVAL);
    }

    @SideOnly(Side.CLIENT)
    public static class Driver {
        private final Minecraft mc = Minecraft.getMinecraft();
        private final Deque<Object[]> steps = new ArrayDeque<>();
        private int wait;
        private String held = "";

        interface Body { void run() throws Exception; }

        private void at(int delay, Body b) { this.steps.add(new Object[] {delay, b}); }

        Driver() {
            at(100, () -> { this.mc.player.rotationPitch = 25; this.mc.player.rotationYaw = 0; });
            at(20, () -> shot("0-мир"));
            if (System.getenv("BPAUTO") != null) {
                this.auto();
                return;
            }
            open(0);
            at(5, () -> { shot("1-окно"); dump(); });
            at(2, () -> { wheel("backpack_scroll", 5, 12); });
            at(2, () -> { scrolled("сразу"); listeners(); });
            at(60, () -> { scrolled("через 3 с"); dump(); shot("2-прокрутка"); });
            at(2, () -> wheel("backpack_scroll", 4, 12));
            at(60, () -> scrolled("обратно"));
            at(2, () -> { click("backpack_search", 1); });
            at(20, () -> type("diamond sword"));
            at(30, () -> shot("3-поиск-англ"));
            at(2, () -> { clear(); });
            at(40, () -> type("@minecraft iron"));
            at(30, () -> shot("4-поиск-мод"));
            at(2, () -> { clear(); });
            at(40, () -> type("eeee"));
            at(20, () -> { shot("5-поиск-e"); log("окно открыто при вводе e: " + (this.mc.currentScreen != null)); clear(); });
            at(40, () -> tab(1));
            at(20, () -> { shot("6-верстак"); dumpTabs(); });
            at(5, () -> slotClick("backpack", 100, 0, "PICKUP"));
            at(5, () -> slotClick("crafting_matrix_0", 0, 1, "PICKUP"));
            at(5, () -> slotClick("backpack", 101, 0, "PICKUP_REST"));
            at(15, () -> click("bp_fill", 1));
            at(25, () -> { state(0); shot("6b-плюс"); });
            at(2, () -> slotClick("crafting_result_0", 0, 0, "QUICK_MOVE"));
            at(25, () -> { state(0); shot("6c-крафт"); });
            at(2, () -> click("bp_empty", 1));
            at(25, () -> { state(0); shot("6d-минус"); });
            at(2, () -> this.jei(new ItemStack(Blocks.IRON_BLOCK)));
            at(30, () -> { shot("6e-jei"); transfer(); });
            at(60, () -> { state(0); shot("6f-jei-перенос"); });
            at(2, () -> slotClick("crafting_result_0", 0, 0, "PICKUP"));
            at(20, () -> { state(0); log("на курсоре " + this.mc.player.inventory.getItemStack()); });
            at(2, () -> slotClick("crafting_result_0", 0, 0, "PICKUP"));
            at(20, () -> { state(0); log("на курсоре " + this.mc.player.inventory.getItemStack()); });
            at(2, () -> slotClick("backpack", 285, 0, "PICKUP"));
            at(20, () -> key("Escape"));
            at(20, () -> { log("перезаход"); this.mc.world.sendQuittingDisconnectingPacket(); this.mc.loadWorld(null); this.mc.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu()); });
            at(-40, () -> this.mc.displayGuiScreen(new net.minecraft.client.multiplayer.GuiConnecting(new net.minecraft.client.gui.GuiMainMenu(), this.mc, "localhost", 25599)));
            at(100, () -> log("вошёл снова"));
            open(0);
            at(20, () -> { state(0); shot("6g-после-входа"); });
            at(2, () -> tab(1));
            at(20, () -> tab(2));
            at(20, () -> shot("7-снабжение"));
            at(2, () -> click("bp_things", 1));
            at(15, () -> { state(1); click("bp_blocks", 1); });
            at(15, () -> { state(1); click("bp_hand", 1); });
            at(20, () -> { state(1); shot("8-снабжение-нажато"); });
            at(2, () -> tab(2));
            at(25, () -> { hoverTab(3); xdo("click", "--repeat", "8", "--delay", "40", "5"); });
            at(20, () -> { shot("9-вкладки"); dumpTabs(); });
            at(2, () -> key("Escape"));
            open(1);
            at(5, () -> shot("10-кожаный"));
            at(2, () -> key("Escape"));
            open(2);
            at(5, () -> shot("11-обсидиан"));
            at(2, () -> key("Escape"));
            at(20, () -> { log("готово"); this.mc.shutdown(); });
        }

        private void auto() {
            int w = System.getenv("BPWAIT") == null ? 1 : Integer.parseInt(System.getenv("BPWAIT"));
            open(0);
            at(5, () -> tab(3));
            at(60 * w, () -> { shot("a1-вкладка"); autoState(); });
            if (System.getenv("BPLIST") != null) {
                at(5, () -> { orders(); this.asked = 0; this.wait(0); });
                if (System.getenv("BPBOTH") == null) {
                    at(20, () -> { log("готово"); this.mc.shutdown(); });
                    return;
                }
            }
            at(2, () -> click("bp_auto_search", 1));
            at(20, () -> type("hopper"));
            at(60 * w, () -> { shot("a2-поиск"); });
            at(2, () -> autoClick(9, 24, 1));
            at(60 * w, () -> { shot("a3-воронка"); autoState(); });
            at(2, () -> click("bp_auto_count", 1));
            at(20, () -> xdo("key", "--delay", "30", "End", "BackSpace", "BackSpace"));
            at(20, () -> type("12"));
            at(60 * w, () -> { shot("a4-12"); autoState(); });
            at(2, () -> autoClick(20, -9, 1));
            at(60 * w, () -> { shot("a5-скрафтил"); autoState(); bagCount(Item.getItemFromBlock(Blocks.HOPPER)); bagCount(Item.getItemFromBlock(Blocks.IRON_ORE)); });
            at(2, () -> autoClick(6, 8, 1));
            at(20, () -> { click("bp_auto_search", 1); });
            at(20, () -> xdo("key", "--repeat", "12", "--delay", "20", "BackSpace"));
            at(40, () -> type(System.getenv("BPITEM") == null ? "beacon" : System.getenv("BPITEM")));
            at(60 * w, () -> autoClick(9, 24, 1));
            at(60 * w, () -> { shot("a6-маяк"); autoState(); });
            at(2, () -> autoClick(-46, -9, 1));
            at(60 * w, () -> { shot("a7-цель"); autoState(); });
            at(2, () -> key("Escape"));
            at(60 * w, () -> { shot("a8-на-экране"); log("цель на экране: " + (backpackplus.auto.AutoClient.goal != null)); });
            at(20, () -> { log("перезаход"); this.mc.world.sendQuittingDisconnectingPacket(); this.mc.loadWorld(null); this.mc.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu()); });
            at(-40, () -> this.mc.displayGuiScreen(new net.minecraft.client.multiplayer.GuiConnecting(new net.minecraft.client.gui.GuiMainMenu(), this.mc, "localhost", 25599)));
            at(100, () -> log("вошёл снова"));
            at(100 * w, () -> { shot("a9-после-входа"); log("цель на экране: " + (backpackplus.auto.AutoClient.goal != null)); });
            open(0);
            at(60 * w, () -> { shot("b1-окно-с-целью"); autoState(); });
            at(2, () -> autoClick(-46, -9, 1));
            at(60 * w, () -> { shot("b2-цель-убрана"); autoState(); });
            at(2, () -> key("Escape"));
            at(60 * w, () -> log("цель на экране: " + (backpackplus.auto.AutoClient.goal != null)));
            open(1);
            at(5, () -> tab(1));
            at(60 * w, () -> { shot("b3-кожаный"); });
            at(2, () -> key("Escape"));
            at(20, () -> { log("готово"); this.mc.shutdown(); });
        }

        private final java.util.List<ItemStack> orders = new java.util.ArrayList<>();
        private int asked, version;
        private long since;

        private void orders() {
            for (String one : System.getenv("BPLIST").split(",")) {
                if (one.startsWith("random:")) {
                    java.util.List<ItemStack> all = new java.util.ArrayList<>();
                    net.minecraft.item.crafting.CraftingManager.REGISTRY.forEach(r -> { if (!r.getRecipeOutput().isEmpty() && !r.isDynamic()) all.add(r.getRecipeOutput()); });
                    java.util.Collections.shuffle(all, new java.util.Random(7));
                    for (ItemStack st : all.subList(0, Integer.parseInt(one.substring(7)))) { ItemStack c = st.copy(); c.setCount(1); this.orders.add(c); }
                } else {
                    String[] id = one.split("@");
                    this.orders.add(new ItemStack(Item.getByNameOrId(id[0]), 1, id.length > 1 ? Integer.parseInt(id[1]) : 0));
                }
            }
        }

        /** Asks for the orders one after another and writes down what the goal would name. */
        private void wait(int ticks) {
            backpackplus.auto.Net.Reply v = backpackplus.auto.AutoClient.view;
            if (this.asked > 0) {
                ItemStack now = this.orders.get(this.asked - 1);
                if (ticks < 110 && (backpackplus.auto.AutoClient.version == this.version || !backpackplus.auto.Net.same(v.target, now) || v.state == 1)) {
                    this.steps.addFirst(new Object[] {1, (Body) () -> this.wait(ticks + 1)});
                    return;
                }
                if (ticks >= 110) log("НЕТ ОТВЕТА " + now.getTagCompound() + " пришло " + v.target + v.target.getTagCompound() + " состояние " + v.state + " новое " + (backpackplus.auto.AutoClient.version != this.version));
                StringBuilder b = new StringBuilder("ЗАКАЗ " + now.getItem().getRegistryName() + "@" + now.getMetadata() + " мс " + (System.nanoTime() - this.since) / 1000000 + " тиков " + ticks + (v.rough ? " неполный" : "") + " добыть:");
                for (backpackplus.auto.Net.Line l : v.missing) b.append(" ").append(l.have).append("/").append(l.have + l.count).append(" ").append(name(l.stack)).append(backpackplus.client.MachineProbe.of(l.stack).isEmpty() ? "" : "!М").append(";");
                b.append(" машины:");
                for (backpackplus.auto.Net.Line l : v.steps) if (l.kind == 2) b.append(" ").append(l.count).append(" ").append(name(l.stack)).append(";");
                log(b.toString());
            }
            if (this.asked < this.orders.size()) {
                this.version = backpackplus.auto.AutoClient.version;
                this.since = System.nanoTime();
                backpackplus.auto.Net.ask(v.slot, 0, this.orders.get(this.asked++), 1, -1);
                this.steps.addFirst(new Object[] {1, (Body) () -> this.wait(0)});
            }
        }

        private static String name(ItemStack s) {
            net.minecraftforge.fluids.Fluid f = backpackplus.auto.Net.fluidOf(s);
            return f != null ? "жидкость " + f.getName() : s.getItem().getRegistryName() + "@" + s.getMetadata() + "(" + s.getDisplayName() + ")";
        }

        private void bagCount(Item item) {
            BackpackWrapper b = panel().getBackpackWrapper$Retro_Sophisticated_Backpacks();
            log("в рюкзаке " + item.getRegistryName() + ": " + ServerCheck.count(b, item));
        }

        private void autoState() {
            backpackplus.auto.Net.Reply v = backpackplus.auto.AutoClient.view;
            log("ответ: состояние " + v.state + " итог " + v.result + " предмет " + v.target + " x" + v.count + " рецепт " + v.recipe + "/" + v.recipes + " хватает " + v.enough + " цель " + v.goal + " добыть " + v.missing.size() + " шагов " + v.steps.size() + " топливо " + v.fuel.size());
        }

        /** Negative numbers count from the right and the bottom edge. */
        private void autoClick(int x, int y, int button) throws Exception {
            Area a = find("bp_auto").getArea();
            int k = new ScaledResolution(this.mc).getScaleFactor();
            log("клик в автокрафтере " + x + "," + y + " " + a);
            xdo("mousemove", "" + (a.x + (x < 0 ? a.width + x : x)) * k, "" + (a.y + (y < 0 ? a.height + y : y)) * k);
            pending(() -> xdo("click", "" + button));
        }

        private void open(int slot) {
            at(20, () -> this.mc.player.inventory.currentItem = slot);
            at(10, () -> this.mc.playerController.processRightClick(this.mc.player, this.mc.world, EnumHand.MAIN_HAND));
            at(40, () -> log("экран " + this.mc.currentScreen));
        }

        static void log(String s) { System.out.println("BPCHECK " + s); }

        private void shot(String name) {
            ScreenShotHelper.saveScreenshot(this.mc.gameDir, name + ".png", this.mc.displayWidth, this.mc.displayHeight, this.mc.getFramebuffer());
        }

        private IWidget find(String name) {
            if (ModularScreen.getCurrent() == null) throw new IllegalStateException("нет окна");
            ModularScreen s = ModularScreen.getCurrent();
            IWidget[] out = new IWidget[1];
            WidgetTree.foreachChildBFS(s.getMainPanel(), w -> {
                if (name.equals(w.getName()) && w.isEnabled() && out[0] == null) out[0] = w;
                return true;
            }, true);
            if (out[0] == null) throw new IllegalStateException("нет виджета " + name);
            return out[0];
        }

        private void move(IWidget w) throws Exception {
            Area a = w.getArea();
            int k = new ScaledResolution(this.mc).getScaleFactor();
            xdo("mousemove", "" + (a.x + a.width / 2) * k, "" + (a.y + a.height / 2) * k);
            Thread.sleep(60);
        }

        private void click(String name, int button) throws Exception {
            IWidget w = find(name);
            log("клик " + name + " " + w.getArea());
            move(w);
            pending(() -> xdo("click", "" + button));
        }

        private void pending(Body b) {
            Object[] first = {14, b};
            this.steps.addFirst(first);
        }

        private void state(int slot) {
            com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper<?> u = Bags.upgrade(panel().getBackpackWrapper$Retro_Sophisticated_Backpacks().getUpgradeItemStackHandler().getStackInSlot(slot));
            log("улучшение " + slot + " вкладка " + u.isTabOpened() + (u instanceof com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper ? " сетка " + ((com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper) u).getCraftMatrix().getInventory() : "") + (u instanceof SupplyUpgradeWrapper ? " вещи " + ((SupplyUpgradeWrapper) u).itemCount() + " блоки " + ((SupplyUpgradeWrapper) u).blocks + " рука " + ((SupplyUpgradeWrapper) u).hand : ""));
        }

        /** A click on a slot sent exactly as the game does it. */
        private void slotClick(String key, int id, int button, String type) {
            com.cleanroommc.modularui.screen.ModularContainer c = (com.cleanroommc.modularui.screen.ModularContainer) this.mc.player.openContainer;
            com.cleanroommc.modularui.widgets.slot.ModularSlot slot = ((com.cleanroommc.modularui.value.sync.ItemSlotSH) c.getSyncManager().findSyncHandlerNullable(key, id)).getSlot();
            net.minecraft.inventory.ClickType t = type.startsWith("PICKUP") ? net.minecraft.inventory.ClickType.PICKUP : net.minecraft.inventory.ClickType.valueOf(type);
            if (type.equals("PICKUP_REST")) {
                slot = ((com.cleanroommc.modularui.value.sync.ItemSlotSH) c.getSyncManager().findSyncHandlerNullable(key, 100)).getSlot();
            }
            this.mc.playerController.windowClick(c.windowId, slot.slotNumber, button, t, this.mc.player);
            log("слот " + key + " " + id + " → " + slot.getStack() + ", курсор " + this.mc.player.inventory.getItemStack());
        }

        private void jei(ItemStack out) {
            mezz.jei.runtime.JeiRuntime rt = mezz.jei.Internal.getRuntime();
            rt.getRecipesGui().show(rt.getRecipeRegistry().createFocus(mezz.jei.api.recipe.IFocus.Mode.OUTPUT, out));
        }

        /** Shift + «+» of the first recipe that allows it. */
        private void transfer() throws Exception {
            java.lang.reflect.Field list = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(net.minecraft.client.gui.GuiScreen.class, "buttonList", "field_146292_n");
            for (Object b : (List<?>) list.get(this.mc.currentScreen)) {
                net.minecraft.client.gui.GuiButton t = (net.minecraft.client.gui.GuiButton) b;
                if (t instanceof mezz.jei.gui.recipes.RecipeTransferButton) log("кнопка переноса " + t.x + "," + t.y + " " + t.enabled + " " + t.visible);
                if (!(t instanceof mezz.jei.gui.recipes.RecipeTransferButton) || !t.enabled || !t.visible) continue;
                int k = new ScaledResolution(this.mc).getScaleFactor();
                xdo("mousemove", "" + (t.x + 6) * k, "" + (t.y + 6) * k);
                pending(() -> xdo("keydown", "Shift_L", "sleep", "0.4", "click", "1", "sleep", "0.4", "keyup", "Shift_L"));
                return;
            }
            log("FAIL нет активной кнопки переноса, экран " + this.mc.currentScreen);
        }

        private void clear() throws Exception {
            click("backpack_search", 1);
            this.steps.addFirst(new Object[] {3, (Body) () -> { xdo("key", "--delay", "20", "End"); xdo("key", "--repeat", "40", "--delay", "15", "BackSpace"); }});
            // the click is queued last, so it must run first
            Object[] keys = this.steps.removeFirst(), press = this.steps.removeFirst();
            this.steps.addFirst(keys);
            this.steps.addFirst(press);
        }

        private void scrolled(String when) {
            log("прокрутка " + when + ": " + ((PanelState.Holder) (Object) panel()).bp$state().scroll.getScrollArea().getScrollY().getScroll()
                + ", в инвентаре " + this.mc.player.inventory.mainInventory.stream().mapToInt(ItemStack::getCount).sum() + ", кадров/с " + net.minecraft.client.Minecraft.getDebugFPS());
        }

        private void listeners() {
            for (net.minecraftforge.fml.common.eventhandler.IEventListener l : new net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre(this.mc.currentScreen).getListenerList().getListeners(0)) log("слушатель " + l);
        }

        private void wheel(String name, int button, int times) throws Exception {
            move(find(name));
            pending(() -> xdo("click", "--repeat", "" + times, "--delay", "30", "" + button));
        }

        private com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel panel() {
            return (com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel) ModularScreen.getCurrent().getMainPanel();
        }

        private void hoverTab(int order) throws Exception {
            Area a = panel().getTabWidgets().get(order - 1).getArea();
            int k = new ScaledResolution(this.mc).getScaleFactor();
            xdo("mousemove", "" + (a.x + 12) * k, "" + (a.y + 13) * k);
        }

        private void tab(int order) throws Exception {
            hoverTab(order);
            pending(() -> xdo("click", "1"));
        }

        private void dumpTabs() {
            StringBuilder sb = new StringBuilder("вкладки:");
            for (com.cleanroommc.modularui.widget.Widget<?> t : panel().getTabWidgets()) sb.append(' ').append(t.isEnabled() ? t.getArea().y + "" : "-");
            PanelState st = ((PanelState.Holder) (Object) panel()).bp$state();
            log(sb + " сдвиг " + st.tabOffset + "/" + st.tabMax + " видно " + st.tabRows);
        }

        private void dump() {
            log("панель " + panel().getArea() + " экран " + new ScaledResolution(this.mc).getScaledWidth() + "x" + new ScaledResolution(this.mc).getScaledHeight());
            for (String n : new String[] {"backpack_scroll", "backpack_inventory", "backpack_search", "upgrade_inventory"}) log(n + " " + find(n).getArea());
            dumpTabs();
        }

        private void type(String s) throws Exception { xdo("type", "--delay", "40", s); }

        private void key(String k) throws Exception { xdo("key", k); }

        private static void xdo(String... args) throws Exception {
            List<String> cmd = new ArrayList<>();
            cmd.add("xdotool");
            cmd.addAll(Arrays.asList(args));
            new ProcessBuilder(cmd).inheritIO().start();
        }

        @SubscribeEvent
        public void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END || this.steps.isEmpty()) return;
            int delay = (int) this.steps.peek()[0];
            // a negative delay runs outside the world
            if (this.mc.player == null && delay >= 0 || this.wait++ < Math.abs(delay)) return;
            this.wait = 0;
            Object[] s = this.steps.remove();
            try {
                String held = this.mc.player == null ? "" : String.valueOf(this.mc.player.inventory.getItemStack());
                if (!held.equals(this.held)) log("НА КУРСОРЕ " + held + " экран " + ModularScreen.getCurrent());
                this.held = held;
                ((Body) s[1]).run();
            } catch (Throwable t) {
                log("FAIL " + t);
                t.printStackTrace(System.out);
            }
        }
    }
}
