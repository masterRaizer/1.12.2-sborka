package pfcheck;

import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.*;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.*;
import org.apache.logging.log4j.*;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.filter.AbstractFilter;

import java.util.*;

/** Test only, never shipped: who over-fills containers, per-table stack counts, world generation. */
@Mod(modid = "pfcheck", name = "pfcheck", version = "1", acceptableRemoteVersions = "*", dependencies = "after:*")
public class LogCheck {
    static final Logger LOG = LogManager.getLogger("PFCHECK");
    static final Map<String, Integer> STACKS = new LinkedHashMap<>();
    static volatile int overfills;
    static volatile boolean quiet;

    @Mod.EventHandler
    public void pre(FMLPreInitializationEvent e) {
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        ctx.getConfiguration().getRootLogger().addFilter(new AbstractFilter() {
            @Override
            public Result filter(LogEvent ev) {
                if (ev.getMessage().getFormattedMessage().startsWith("Tried to over-fill")) {
                    overfills++;
                    if (!quiet) {
                        StringBuilder b = new StringBuilder();
                        int n = 0;
                        for (StackTraceElement s : new Throwable().getStackTrace()) {
                            String c = s.getClassName();
                            if (c.startsWith("org.apache") || c.startsWith("java.") || c.startsWith("pfcheck")) continue;
                            b.append("\n    ").append(c).append('.').append(s.getMethodName()).append(':').append(s.getLineNumber());
                            if (++n > 16) break;
                        }
                        synchronized (STACKS) { STACKS.merge(b.toString(), 1, Integer::sum); }
                    }
                }
                return Result.NEUTRAL;
            }
        });
        ctx.updateLoggers();
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        try { run(); } catch (Throwable t) { LOG.error("check failed", t); }
        if (Boolean.getBoolean("pf.stop")) FMLCommonHandler.instance().getMinecraftServerInstance().initiateShutdown();
    }

    void run() throws Exception {
        WorldServer w = FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0);
        LOG.info("PF start-up overfills={}", overfills);
        LootTableManager m = w.getLootTableManager();
        int rolls = Integer.getInteger("pf.rolls", 100);
        quiet = true;
        long[] total = new long[8];
        int tables = 0;
        for (ResourceLocation id : new TreeSet<>(LootTableList.getAll())) {
            if (!id.getPath().contains("chest") && !Boolean.getBoolean("pf.all")) continue;
            LootTable t = m.getLootTableFromLocation(id);
            long[] a = new long[8]; // generated, chest off, chest on, overfill off, overfill on, stacks generated, chests with a difference on
            try {
                for (int i = 0; i < rolls; i++) {
                    LootContext c = new LootContext.Builder(w).build();
                    List<ItemStack> l = t.generateLootForPools(new Random(i), c);
                    Map<String, Integer> want = count(l);
                    a[0] += sum(want); a[5] += l.size();
                    // control: the table itself gives another item for the same seed (its mod uses an own random)
                    if (!count(t.generateLootForPools(new Random(i), c)).equals(want)) a[7]++;
                    for (int on = 0; on < 2; on++) {
                        packfixes.LootFix.enabled = on == 1;
                        int before = overfills;
                        InventoryBasic inv = new InventoryBasic("t", false, 27);
                        t.fillInventory(inv, new Random(i), c);
                        List<ItemStack> got = new ArrayList<>();
                        for (int k = 0; k < 27; k++) got.add(inv.getStackInSlot(k));
                        Map<String, Integer> have = count(got);
                        a[1 + on] += sum(have);
                        if (overfills != before) a[3 + on]++;
                        if (on == 1 && !have.equals(want)) a[6]++;
                    }
                }
                tables++;
                for (int k = 0; k < 8; k++) total[k] += a[k];
                LOG.info("PF table {} rolled={} before={} after={} overfillBefore={} overfillAfter={} differAfter={} control={}", id, a[0], a[1], a[2], a[3], a[4], a[6], a[7]);
            } catch (Throwable x) { LOG.info("PF table {} FAILED {}", id, x.toString()); }
            packfixes.LootFix.enabled = true;
        }
        LOG.info("PF LOOT tables={} chests={} rolled={} before={} after={} overfillBefore={} overfillAfter={} differAfter={}", tables, tables * rolls, total[0], total[1], total[2], total[3], total[4], total[6]); LOG.info("PF LOOT control differ={}", total[7]);
        LOG.info("PF ENC {} \u041f\u0440\u043e\u0432\u0435\u0440\u043a\u0430", java.nio.charset.Charset.defaultCharset());
        mixins();
        chat(); foliaath(w); furnace();
        quiet = false;
        int gen = Integer.getInteger("pf.gen", 0);
        int before = overfills;
        long t0 = System.currentTimeMillis();
        for (int x = 0; x < gen; x++) {
            for (int z = 0; z < gen; z++) w.getChunk(300 + x, 100 + z);
            if (x % 10 == 9) { LOG.info("PF gen row {} {} ms overfills {}", x, System.currentTimeMillis() - t0, overfills - before); w.getChunkProvider().queueUnloadAll(); for (int k = 0; k < 40; k++) w.getChunkProvider().tick(); }
        }
        LOG.info("PF gen overfills={}", overfills - before);
        synchronized (STACKS) { STACKS.forEach((k, v) -> LOG.info("PF STACK x{}{}", v, k)); }
        LOG.info("PF END");
    }

    static void mixins() throws Exception {
        for (String n : new String[]{"net.minecraft.advancements.critereon.InventoryChangeTrigger$Listeners", "net.minecraft.world.storage.loot.LootTable",
                "net.minecraft.network.play.server.SPacketChat", "net.minecraft.world.WorldEntitySpawner", "net.minecraft.item.crafting.CraftingManager", "com.bobmowzie.mowziesmobs.server.entity.foliaath.EntityBabyFoliaath"}) {
            StringBuilder b = new StringBuilder();
            for (java.lang.reflect.Method x : Class.forName(n).getDeclaredMethods()) if (x.getName().contains("packfixes$")) b.append(' ').append(x.getName());
            LOG.info("PF MIXIN {} ->{}", n, b);
        }
    }

    /** On a client: the game got through loading with all mixins applied. */
    @Mod.EventHandler
    public void loaded(FMLLoadCompleteEvent e) throws Exception {
        if (!e.getSide().isClient()) return;
        mixins();
        LOG.info("PF CLIENT LOADED");
    }

    static Map<String, Integer> count(List<ItemStack> l) {
        Map<String, Integer> r = new TreeMap<>();
        for (ItemStack s : l) if (!s.isEmpty()) r.merge(s.getItem().getRegistryName() + "@" + s.getMetadata(), s.getCount(), Integer::sum);
        return r;
    }

    static long sum(Map<String, Integer> m) { long r = 0; for (int v : m.values()) r += v; return r; }

    static String send(net.minecraft.util.text.ITextComponent c) {
        try {
            net.minecraft.network.PacketBuffer b = new net.minecraft.network.PacketBuffer(io.netty.buffer.Unpooled.buffer());
            new net.minecraft.network.play.server.SPacketChat(c).writePacketData(b);
            int size = b.readableBytes();
            net.minecraft.network.play.server.SPacketChat p = new net.minecraft.network.play.server.SPacketChat();
            p.readPacketData(b);
            java.lang.reflect.Field f = net.minecraft.network.play.server.SPacketChat.class.getDeclaredFields()[0];
            f.setAccessible(true);
            net.minecraft.util.text.ITextComponent got = (net.minecraft.util.text.ITextComponent) f.get(p);
            String t = got.getUnformattedText();
            return "OK bytes=" + size + " same=" + got.equals(c) + " end=" + t.substring(Math.max(0, t.length() - 80)).replace('\n', '|');
        } catch (Throwable t) { return "FAIL " + t; }
    }

    static void chat() throws Exception {
        for (int n : new int[]{100, 9000, 15000, 33000}) {
            char[] x = new char[n]; Arrays.fill(x, 'x');
            net.minecraft.util.text.ITextComponent c = (net.minecraft.util.text.ITextComponent) Class.forName("crafttweaker.mc1120.commands.SpecialMessagesChat").getMethod("getCopyMessage", String.class, String.class).invoke(null, new String(x), new String(x));
            for (int on = 0; on < 2; on++) {
                packfixes.ChatLimit.enabled = on == 1;
                LOG.info("PF CHAT nbt={} fix={} {}", n, on, send(c));
            }
        }
        LOG.info("PF CHAT cyrillic {}", send(new net.minecraft.util.text.TextComponentString(String.join("", Collections.nCopies(20000, "\u0436")))));
    }

    static class TWorld extends net.minecraft.world.World {
        TWorld(WorldServer w) {
            super(w.getSaveHandler(), w.getWorldInfo(), new net.minecraft.world.WorldProviderSurface(), w.profiler, true);
            provider.setWorld(this);
        }
        @Override protected net.minecraft.world.chunk.IChunkProvider createChunkProvider() { return null; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean e) { return false; }
    }

    static void foliaath(WorldServer w) throws Exception {
        Class<?> c = Class.forName("com.bobmowzie.mowziesmobs.server.entity.foliaath.EntityBabyFoliaath");
        java.lang.reflect.Field f = c.getDeclaredField("meatTypes");
        f.setAccessible(true);
        TWorld cw = new TWorld(w);
        for (int on = 0; on < 2; on++) {
            packfixes.FoliaathFix.enabled = on == 1;
            f.set(null, null);
            try { c.getConstructor(net.minecraft.world.World.class).newInstance(cw); LOG.info("PF FOLIAATH client fix={} OK", on); }
            catch (java.lang.reflect.InvocationTargetException x) { LOG.info("PF FOLIAATH client fix={} FAIL {}", on, x.getCause().toString()); }
        }
        f.set(null, null);
        c.getConstructor(net.minecraft.world.World.class).newInstance(w);
        LOG.info("PF FOLIAATH server food={} client food equal={}", ((Set<?>) f.get(null)).size(), packfixes.FoliaathFix.clientFood().equals(f.get(null)));
    }

    static void furnace() {
        Map<String, List<String>> ids = new TreeMap<>();
        Map<ItemStack, ItemStack> r = net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList();
        LOG.info("PF FURNACE map {} size {}", r.getClass().getName(), r.size());
        for (Map.Entry<ItemStack, ItemStack> e : r.entrySet()) {
            ItemStack k = e.getKey();
            ids.computeIfAbsent(k.getItem().getRegistryName().getPath() + " -> " + e.getValue().getItem().getRegistryName(), x -> new ArrayList<>())
                    .add(k.getItem().getRegistryName() + "@" + k.getMetadata() + (k.hasTagCompound() ? "+nbt" : ""));
        }
        ids.forEach((k, v) -> { if (k.contains("leaf_litter") && v.size() > 1) LOG.info("PF FURNACE {} = {}", k, v); });
    }
}
