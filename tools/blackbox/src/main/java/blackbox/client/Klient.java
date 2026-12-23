package blackbox.client;

import blackbox.core.BB;
import blackbox.core.Prosadki;
import blackbox.core.Storozh;
import blackbox.core.Zapis;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMemoryErrorScreen;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketTimeUpdate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ProgressManager;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Feeds the recorder from game events. Reads only, changes nothing in the game. */
public final class Klient {
    private Klient() {}

    private static final Minecraft mc = Minecraft.getMinecraft();
    private static int ticks;
    private static long vramAt;
    private static String vram = "";

    public static void construct() {
        try {
            Field f = ReflectionHelper.findField(Minecraft.class, "running", "field_71425_J");
            BB.gameRunning = () -> { try { return f.getBoolean(mc); } catch (IllegalAccessException e) { return true; } };
        } catch (RuntimeException e) { BB.line("Поле running не найдено, обычный выход будет определяться хуже: " + e); }
        BB.mainThread = Thread.currentThread();
        BB.phase(Zapis.P_LOAD);
        Storozh.progress = () -> {
            StringBuilder s = new StringBuilder();
            for (Iterator<ProgressManager.ProgressBar> i = ProgressManager.barIterator(); i.hasNext(); ) {
                ProgressManager.ProgressBar b = i.next();
                if (s.length() > 0) s.append(" > ");
                s.append(b.getTitle()).append(' ').append(b.getStep()).append('/').append(b.getSteps()).append(' ').append(b.getMessage());
            }
            return s.toString();
        };
        if (mc.getSession() != null) BB.secret('T', mc.getSession().getToken());
        mods();
    }

    public static void preInit() {
        MinecraftForge.EVENT_BUS.register(Klient.class);
        MinecraftForge.EVENT_BUS.register(Navedenie.class);
        NetworkRegistry.INSTANCE.newEventDrivenChannel("packlag").register(new Packlag());
        video();
    }

    public static void loadComplete() { mods(); }

    private static void mods() {
        StringBuilder m = new StringBuilder(), p = new StringBuilder();
        Map<String, String> own = new HashMap<>();
        for (ModContainer c : Loader.instance().getModList()) {
            File f = c.getSource();
            m.append(c.getName()).append('\t').append(c.getModId()).append('\t').append(c.getVersion()).append('\t').append(f == null || !f.isFile() ? "" : f.getName()).append('\n');
            List<String> pk = c.getOwnedPackages();
            if (pk == null || c.getModId().equals("minecraft") || c.getModId().equals("forge") || c.getModId().equals("FML") || c.getModId().equals("mcp")) continue;
            String label = c.getName() + " (" + c.getModId() + ")" + (f != null && f.isFile() ? ", файл " + f.getName() : "");
            for (String x : pk) own.putIfAbsent(x.replace('/', '.'), label);
        }
        for (Map.Entry<String, String> e : own.entrySet()) p.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        BB.file("mody.tsv", m.toString());
        BB.file("pakety.tsv", p.toString());
        Prosadki.packages = own;
    }

    private static void video() {
        StringBuilder s = new StringBuilder();
        try {
            s.append("Процессор: ").append(OpenGlHelper.getCpu()).append('\n');
            s.append("Видеокарта: ").append(GL11.glGetString(GL11.GL_RENDERER)).append(", ").append(GL11.glGetString(GL11.GL_VENDOR)).append('\n');
            s.append("OpenGL и драйвер: ").append(GL11.glGetString(GL11.GL_VERSION)).append('\n');
            s.append("Адаптер: ").append(Display.getAdapter()).append(", версия ").append(Display.getVersion()).append('\n');
            s.append("Видеопамять: ").append(vram().isEmpty() ? "драйвер не сообщает" : vram()).append('\n');
            s.append("Экран: ").append(Display.getDesktopDisplayMode()).append(", окно ").append(Display.getWidth()).append('x').append(Display.getHeight()).append('\n');
        } catch (Throwable t) { s.append("Не удалось прочитать данные видеокарты: ").append(t).append('\n'); }
        BB.file("video.txt", s.toString());
    }

    private static String vram() {
        try {
            if (GLContext.getCapabilities().GL_NVX_gpu_memory_info) {
                int free = GL11.glGetInteger(0x9049) / 1024, all = GL11.glGetInteger(0x9048) / 1024;
                return free < 0 || all < free || all > 200000 ? "" : "свободно " + free + " из " + all + " МБ"; // some drivers answer with garbage
            }
            if (GLContext.getCapabilities().GL_ATI_meminfo) { int free = GL11.glGetInteger(0x87FC) / 1024; return free <= 0 || free > 200000 ? "" : "свободно " + free + " МБ"; }
        } catch (Throwable ignored) {}
        return "";
    }

    // ------------------------------------------------------------------ rhythm

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTick(TickEvent.ClientTickEvent e) {
        BB.tick();
        Storozh.beat();
        if (e.phase == TickEvent.Phase.START) { BB.phase(Zapis.P_TICK); return; }
        if (++ticks % 20 == 0) try { second(); } catch (RuntimeException ex) { BB.lineOnce("Чёрный ящик: " + ex); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFrame(TickEvent.RenderTickEvent e) {
        if (ticks == 0) return;
        BB.frame();
        Storozh.beat();
        if (e.phase == TickEvent.Phase.START) BB.phase(Zapis.P_FRAME);
    }

    // after all other mods, so a crash in their handlers is still seen as part of the tick or frame
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void afterTick(TickEvent.ClientTickEvent e) { if (e.phase == TickEvent.Phase.END) BB.phase(Zapis.P_IDLE); }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void afterFrame(TickEvent.RenderTickEvent e) { if (ticks > 0 && e.phase == TickEvent.Phase.END) BB.phase(Zapis.P_IDLE); }

    @SubscribeEvent public static void onWorldDrawn(RenderWorldLastEvent e) { BB.phase(Zapis.P_FRAME); }

    private static void second() {
        if (ticks == 20) { Storozh.loaded(); BB.line("Игра загрузилась, память " + Storozh.memory()); environment(); }
        long now = System.currentTimeMillis();
        if (now - vramAt > 60000) { vramAt = now; vram = vram(); }
        int fps = Minecraft.getDebugFPS(), ping = ping();
        EntityPlayer p = mc.player;
        boolean world = mc.world != null && p != null;
        double tps = Prosadki.tps();
        String perf = "FPS " + fps + ", память " + Storozh.memory() + (vram.isEmpty() ? "" : ", видеопамять " + vram)
                + (world ? ", существ " + mc.world.loadedEntityList.size() + ", механизмов " + mc.world.loadedTileEntityList.size() + ", пинг " + ping + (tps < 0 ? "" : String.format(java.util.Locale.ROOT, ", TPS сервера %.1f", tps)) : "");
        BB.slot(Zapis.S_PERF, perf);
        String at = "";
        if (world) {
            at = "измерение " + p.dimension + ", " + p.getPosition().getX() + " " + p.getPosition().getY() + " " + p.getPosition().getZ();
            BB.slot(Zapis.S_PLAYER, at + ", здоровье " + Math.round(p.getHealth()) + (p.isRiding() ? ", едет на " + p.getRidingEntity().getClass().getName() : ""));
            BB.slot(Zapis.S_HAND, Navedenie.stack(p.getHeldItemMainhand(), false));
            BB.slot(Zapis.S_LOOK, look());
        }
        Prosadki.where = (world ? at : "вне мира") + ", экран: " + (mc.currentScreen == null ? "игра" : mc.currentScreen.getClass().getSimpleName());
        if (ticks % 100 == 0) BB.line("· " + perf + (at.isEmpty() ? "" : " | " + at));
        Prosadki.second(!world || !Display.isVisible() || mc.isGamePaused() || mc.gameSettings.limitFramerate <= BB.cfg.lowFps ? -1 : fps, ping);
    }

    private static void environment() {
        StringBuilder s = new StringBuilder();
        s.append("Ник: ").append(mc.getSession().getUsername()).append('\n');
        s.append("Дальность прорисовки: ").append(mc.gameSettings.renderDistanceChunks).append(", предел FPS ").append(mc.gameSettings.limitFramerate).append(", масштаб интерфейса ").append(mc.gameSettings.guiScale)
                .append(", язык ").append(mc.gameSettings.language).append(", полный экран ").append(mc.isFullScreen() ? "да" : "нет").append('\n');
        s.append("Наборы ресурсов: ").append(mc.gameSettings.resourcePacks).append('\n');
        s.append("OptiFine: ").append(FMLClientHandler.instance().hasOptifine() ? "есть" : "нет").append('\n');
        BB.file("okruzhenie.txt", s.toString());
    }

    private static int ping() {
        if (mc.getConnection() == null || mc.player == null) return -1;
        NetworkPlayerInfo i = mc.getConnection().getPlayerInfo(mc.player.getUniqueID());
        return i == null ? -1 : i.getResponseTime();
    }

    private static String look() {
        RayTraceResult r = mc.objectMouseOver;
        if (r == null) return "";
        if (r.typeOfHit == RayTraceResult.Type.ENTITY && r.entityHit != null) return "существо " + r.entityHit.getClass().getName();
        if (r.typeOfHit == RayTraceResult.Type.BLOCK) return block(r.getBlockPos());
        return "воздух";
    }

    private static String block(BlockPos p) { return mc.world.getBlockState(p) + " на " + p.getX() + " " + p.getY() + " " + p.getZ(); }

    // ------------------------------------------------------------------ screens and actions

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onOpen(GuiOpenEvent e) {
        GuiScreen g = e.getGui();
        String s = g == null ? "игра, окон нет" : g.getClass().getName();
        if (e.isCanceled()) { BB.line("Экран отменён модом: " + s); return; }
        BB.slot(Zapis.S_SCREEN, s);
        BB.slot(Zapis.S_HOVER, "");
        BB.slot(Zapis.S_RECIPE, "");
        Navedenie.reset();
        BB.line("Экран: " + s);
        if (g instanceof GuiMemoryErrorScreen) { BB.oom(); BB.line("Игре не хватило памяти, Minecraft показал экран нехватки памяти"); }
    }

    private static void action(String s) { BB.slot(Zapis.S_ACTION, s); BB.lineOnce(s); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(GuiScreenEvent.MouseInputEvent.Pre e) {
        int wheel = Mouse.getEventDWheel();
        if (Mouse.getEventButtonState()) action("Клик, кнопка мыши " + Mouse.getEventButton() + (Navedenie.last.isEmpty() ? "" : ", по предмету " + Navedenie.last));
        else if (wheel != 0) action("Колесо мыши " + (wheel > 0 ? "вверх" : "вниз"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(GuiScreenEvent.KeyboardInputEvent.Pre e) { // typed text is never recorded, only keys that print nothing
        if (Keyboard.getEventKeyState() && Keyboard.getEventCharacter() < ' ' && Keyboard.getEventKey() != 0) action("Клавиша " + Keyboard.getKeyName(Keyboard.getEventKey()));
    }

    @SubscribeEvent public static void onButton(GuiScreenEvent.ActionPerformedEvent.Pre e) { action("Кнопка «" + e.getButton().displayString + "» (" + e.getButton().id + ")"); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUse(PlayerInteractEvent e) {
        if (!e.getWorld().isRemote || e.getEntityPlayer() != mc.player || e instanceof PlayerInteractEvent.LeftClickEmpty || e instanceof PlayerInteractEvent.RightClickEmpty) return;
        String what = e instanceof PlayerInteractEvent.LeftClickBlock ? "Бьёт блок " : e instanceof PlayerInteractEvent.RightClickBlock ? "Нажал на блок " : e instanceof PlayerInteractEvent.RightClickItem ? "Использует предмет" : "Нажал на существо";
        String t = e instanceof PlayerInteractEvent.EntityInteract ? " " + ((PlayerInteractEvent.EntityInteract) e).getTarget().getClass().getName()
                : e instanceof PlayerInteractEvent.EntityInteractSpecific ? " " + ((PlayerInteractEvent.EntityInteractSpecific) e).getTarget().getClass().getName()
                : e instanceof PlayerInteractEvent.RightClickItem ? "" : block(e.getPos());
        action(what + t + ", в руке " + Navedenie.stack(e.getItemStack(), false));
    }

    @SubscribeEvent public static void onAttack(AttackEntityEvent e) { if (e.getEntityPlayer() == mc.player) action("Бьёт " + e.getTarget().getClass().getName()); }
    @SubscribeEvent public static void onDeath(LivingDeathEvent e) { if (e.getEntity() == mc.player) action("Игрок умер"); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChat(ClientChatEvent e) { // chat text stays out of the journal
        String m = e.getMessage();
        action(m.startsWith("/") ? "Команда " + m.split(" ")[0] : "Написал в чат");
    }

    // ------------------------------------------------------------------ world and network

    @SubscribeEvent public static void onLoad(WorldEvent.Load e) {
        if (!e.getWorld().isRemote) return;
        String s = "измерение " + e.getWorld().provider.getDimension() + " (" + e.getWorld().provider.getClass().getName() + "), " + (mc.isSingleplayer() ? "одиночная игра" : "сервер");
        BB.slot(Zapis.S_WORLD, s);
        BB.line("Вход в мир: " + s);
        Prosadki.worldChanged();
    }

    @SubscribeEvent public static void onUnload(WorldEvent.Unload e) { if (e.getWorld().isRemote) BB.line("Мир выгружен, измерение " + e.getWorld().provider.getDimension()); }

    @SubscribeEvent
    public static void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent e) {
        ServerData d = mc.getCurrentServerData();
        if (d != null) BB.secret('A', d.serverIP);
        BB.line("Соединение установлено, " + (e.isLocal() ? "свой мир" : "сервер"));
        Prosadki.connected();
        try {
            if (e.getManager().channel().pipeline().get("blackbox") == null) e.getManager().channel().pipeline().addBefore("packet_handler", "blackbox", new Chasy());
        } catch (RuntimeException x) { BB.line("Темп сервера измеряться не будет: " + x); }
    }

    @SubscribeEvent public static void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        BB.line("Отключение от сервера" + (e.getManager().getExitMessage() == null ? "" : ": " + e.getManager().getExitMessage().getUnformattedText()));
        Prosadki.disconnected();
    }

    /** Reads the server clock on its way through, before the main thread gets to it. */
    private static final class Chasy extends ChannelInboundHandlerAdapter {
        @Override public void channelRead(ChannelHandlerContext c, Object m) throws Exception {
            Prosadki.packet();
            if (m instanceof SPacketTimeUpdate) Prosadki.clock(((SPacketTimeUpdate) m).getTotalWorldTime());
            super.channelRead(c, m);
        }
    }

    /** Explanations from the server mod, channel "packlag". */
    public static final class Packlag {
        @SubscribeEvent public void onPacket(FMLNetworkEvent.ClientCustomPacketEvent e) {
            String raw = "";
            try {
                raw = new PacketBuffer(e.getPacket().payload().duplicate()).readString(32000);
                JsonObject o = new JsonParser().parse(raw).getAsJsonObject();
                if (o.has("v") && o.get("v").getAsInt() > 1) { Prosadki.fromServer(System.currentTimeMillis(), raw, new ArrayList<>()); return; }
                String kind = text(o, "kind");
                String head = (kind.equals("freeze") ? "замер весь сервер" : kind.equals("gc") ? "сборка мусора на сервере" : kind.equals("tick") ? "долгий такт" : kind)
                        + (o.has("ms") ? " на " + text(o, "ms") + " мс" : "") + (text(o, "tps").isEmpty() ? "" : ", TPS " + text(o, "tps")) + (text(o, "dim").isEmpty() ? "" : ", измерение " + text(o, "dim")) + ". " + text(o, "cause");
                List<String> more = new ArrayList<>();
                if (o.has("top") && o.get("top").isJsonArray()) for (JsonElement x : o.getAsJsonArray("top")) more.add(text(x.getAsJsonObject(), "pct") + "% " + text(x.getAsJsonObject(), "what"));
                if (o.has("players") && o.get("players").isJsonArray()) for (JsonElement x : o.getAsJsonArray("players")) more.add("игрок " + text(x.getAsJsonObject(), "name") + ": " + text(x.getAsJsonObject(), "act"));
                // server and client clocks may differ, so the time of arrival is used
                Prosadki.fromServer(System.currentTimeMillis(), head, more);
            } catch (RuntimeException x) { Prosadki.fromServer(System.currentTimeMillis(), "не разобрано: " + raw, new ArrayList<>()); }
        }

        private static String text(JsonObject o, String k) { return !o.has(k) || o.get(k).isJsonNull() ? "" : o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : o.get(k).toString(); }
    }
}
