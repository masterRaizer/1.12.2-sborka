package laglog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;

/** What the players did in the last seconds. Only the server thread touches it; the log gets finished texts. */
final class Activity {

    /** Counters are cleared after this many ticks, so a drop shows what happened just before it. */
    private static final int WINDOW = 40;
    private static final Map<UUID, Activity> PLAYERS = new HashMap<>();
    static int chunksLoaded, chunksMade;
    private static int ticks;

    int dig, place, craft;
    String window;
    boolean changedDimension, joined;
    private double x, z;

    static Activity of(EntityPlayerMP player) {
        return PLAYERS.computeIfAbsent(player.getUniqueID(), id -> new Activity());
    }

    static void forget(UUID id) {
        PLAYERS.remove(id);
    }

    /** Once per tick, after the drop (if any) was described. */
    static void next(MinecraftServer server) {
        if (++ticks < WINDOW) return;
        ticks = 0;
        chunksLoaded = chunksMade = 0;
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            Activity a = of(player);
            a.dig = a.place = a.craft = 0;
            a.changedDimension = a.joined = false;
            a.x = player.posX;
            a.z = player.posZ;
        }
    }

    static List<Player> describe(MinecraftServer server) {
        List<Player> list = new ArrayList<>();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            Activity a = of(player);
            List<String> acts = new ArrayList<>();
            if (a.joined) acts.add("вошёл на сервер");
            if (a.changedDimension) acts.add("сменил измерение");
            if (a.dig > 0) acts.add("копает (" + a.dig + " бл., " + tool(player) + ")");
            if (a.place > 0) acts.add("ставит блоки (" + a.place + ")");
            if (a.craft > 0) acts.add("крафтит (" + a.craft + ")");
            if (a.window != null) acts.add("открыто окно " + a.window);
            double moved = Math.hypot(player.posX - a.x, player.posZ - a.z);
            if (moved > 1.5) acts.add("идёт (" + Math.round(moved) + " бл.)");
            if (acts.isEmpty()) acts.add("стоит");
            list.add(new Player(player.getName(), String.join(", ", acts), player.dimension,
                    (int) Math.floor(player.posX) >> 4, (int) Math.floor(player.posZ) >> 4));
        }
        return list;
    }

    private static String tool(EntityPlayerMP player) {
        ItemStack held = player.getHeldItemMainhand();
        return held.isEmpty() ? "рука" : String.valueOf(Item.REGISTRY.getNameForObject(held.getItem()));
    }

    static final class Player {
        final String name, act;
        final int dim, chunkX, chunkZ;

        Player(String name, String act, int dim, int chunkX, int chunkZ) {
            this.name = name;
            this.act = act;
            this.dim = dim;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }
    }
}
