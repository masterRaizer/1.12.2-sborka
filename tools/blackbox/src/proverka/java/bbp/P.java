package bbp;

import mezz.jei.api.*;
import mezz.jei.api.recipe.IFocus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.*;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import java.util.*;

@Mod(modid = "bbp", name = "Проверка", version = "1")
public class P {
    static final String K = System.getProperty("bbp", "clean");
    static Item bad = new Bad().setRegistryName("bbp", "plohoy").setTranslationKey("plohoy");
    static IJeiRuntime jei;
    static int menu, world; static volatile int lagTicks; static List<long[]> hog = new ArrayList<>();

    static class Bad extends Item {
        @Override public void addInformation(ItemStack s, World w, List<String> t, ITooltipFlag f) {
            if (world == 0) return;
            if (K.equals("jeisegv")) segv();
        }
    }
    static void segv() { try { java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); ((sun.misc.Unsafe) f.get(null)).putLong(8L, 1L); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } }

    @Mod.EventHandler public void pre(FMLPreInitializationEvent e) { MinecraftForge.EVENT_BUS.register(this); }
    @Mod.EventHandler public void init(FMLInitializationEvent e) { if (K.equals("load")) throw new IllegalStateException("сломан init"); if (K.equals("loadhalt")) Runtime.getRuntime().halt(3); GameRegistry.addSmelting(Blocks.DIRT, new ItemStack(bad), 0); }
    @SubscribeEvent public void items(RegistryEvent.Register<Item> e) { e.getRegistry().register(bad); }

    @SubscribeEvent public void tip(net.minecraftforge.client.event.RenderTooltipEvent.Pre e) { if (K.equals("jei") && e.getStack().getItem() == bad) throw new IllegalStateException("плохая подсказка"); }
    @SubscribeEvent public void server(TickEvent.ServerTickEvent e) throws Exception {
        if (lagTicks > 0 && e.phase == TickEvent.Phase.START) { lagTicks--; Thread.sleep(300); }
    }
    @SubscribeEvent public void frame(TickEvent.RenderTickEvent e) throws Exception { if (K.equals("lag") && world > 100 && world < 250 && e.phase == TickEvent.Phase.START) Thread.sleep(90); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null && K.equals("oom") && world > 0) { if (++world > 200) mc.shutdown(); return; }
        if (mc.world == null) {
            if (mc.currentScreen instanceof GuiMainMenu && ++menu == 20) mc.launchIntegratedServer("t" + System.currentTimeMillis(), "t", new WorldSettings(1, GameType.CREATIVE, false, false, WorldType.FLAT));
            return;
        }
        if (mc.player == null) return;
        if (mc.currentScreen instanceof GuiIngameMenu) mc.displayGuiScreen(null);
        world++;
        if (K.startsWith("jei") || K.equals("cfm")) {
            Item target = K.equals("cfm") ? Item.getByNameOrId("cfm:freezer") : bad;
            if (world == 80) jei.getRecipesGui().show(jei.getRecipeRegistry().createFocus(IFocus.Mode.OUTPUT, new ItemStack(target)));
            if (world > 90 && world < 300 && mc.currentScreen != null) { // sweep the cursor over the recipe
                int n = world - 90; org.lwjgl.input.Mouse.setCursorPosition(mc.displayWidth / 2 - 180 + (n % 20) * 18, mc.displayHeight - 60 - (n / 20) * 24);
            }
            if (world == 310 && K.equals("cfm")) {
                net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre ev = new net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre(mc.currentScreen, 600, 300, 0);
                for (int r = 0; r < 3; r++) { long t = System.nanoTime(); for (int i = 0; i < 3000; i++) blackbox.client.Navedenie.before(ev); FMLLog.log.info("ZAMER {} ns, экран {}", (System.nanoTime() - t) / 3000, mc.currentScreen); }
            }
            if (world == 320 && K.equals("cfm")) segv();
            if (world == 320) mc.shutdown();
            return;
        }
        if (K.equals("lag")) {
            if (world == 60) Thread.sleep(1500);
            if (world == 270) lagTicks = 25;
            if (world == 420) { EntityPlayerMP p = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                p.connection.sendPacket(new SPacketCustomPayload("packlag", new PacketBuffer(io.netty.buffer.Unpooled.buffer()).writeString("{\"v\":1,\"t\":1,\"ms\":7200,\"kind\":\"tick\",\"tps\":6.1,\"dim\":0,\"cause\":\"Shift-крафт в верстаке\",\"top\":[{\"what\":\"tconstruct\",\"pct\":61}],\"players\":[{\"name\":\"Tester\",\"act\":\"крафтит\"}]}"))); }
            if (world == 700) mc.shutdown();
            return;
        }
        if (world == 160) mc.shutdown();
        if (world != 100) return;
        LogMark.info();
        switch (K) {
            case "segv": segv(); break;
            case "halt": Runtime.getRuntime().halt(1); break;
            case "exc": throw new IllegalStateException("ошибка мода");
            case "exit": System.exit(0); break;
            case "oom": try { while (true) hog.add(new long[4 << 20]); } catch (OutOfMemoryError x) { hog.clear(); throw x; }
            case "hang": synchronized (hog) { hog.wait(); } break;
            case "clean": mc.shutdown();
        }
    }
    static class LogMark { static void info() { FMLLog.log.info("Connecting to play.example.org, 25565; from /203.0.113.4:5555 user C:\\Users\\Test User\\AppData --accessToken FAKEVALUE123 7656119800000000{} ftb 5.4.7.2.jar", 1); } }

    @JEIPlugin public static class J implements IModPlugin { @Override public void onRuntimeAvailable(IJeiRuntime r) { jei = r; } }
}
