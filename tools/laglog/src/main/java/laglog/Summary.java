package laglog;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.handshake.NetworkDispatcher;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;

/** The short summary for the Black Box client mod. No coordinates and no chat go into it. */
final class Summary {

    private static final String CHANNEL = "packlag", CLIENT_MOD = "blackbox";
    private static final int LIMIT = 4096;
    private static FMLEventChannel channel;

    private Summary() {}

    static void registerChannel() {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
    }

    static String json(Drop drop, double tps) {
        JsonObject o = new JsonObject();
        o.addProperty("v", 1);
        o.addProperty("t", drop.time);
        o.addProperty("ms", drop.ms);
        o.addProperty("kind", drop.kind);
        o.addProperty("tps", Math.round(tps * 10) / 10.0);
        if (drop.players.size() == 1) o.addProperty("dim", drop.players.get(0).dim);
        o.addProperty("cause", cut(drop.cause, 200));
        JsonArray top = new JsonArray();
        for (Map.Entry<String, Integer> e : drop.top) {
            if (top.size() == 5) break;
            JsonObject t = new JsonObject();
            t.addProperty("what", cut(e.getKey(), 120));
            t.addProperty("pct", e.getValue());
            top.add(t);
        }
        o.add("top", top);
        JsonArray players = new JsonArray();
        for (Activity.Player p : drop.players) {
            if (players.size() == 8) break;
            JsonObject t = new JsonObject();
            t.addProperty("name", p.name);
            t.addProperty("act", cut(p.act, 120));
            players.add(t);
        }
        o.add("players", players);
        return o.toString();
    }

    private static String cut(String s, int length) {
        return s.length() <= length ? s : s.substring(0, length);
    }

    /** On the server thread. */
    static void send(MinecraftServer server, List<String> summaries) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (player.connection == null) continue;
            NetworkDispatcher fml = NetworkDispatcher.get(player.connection.getNetworkManager());
            if (fml == null || fml.getModList() == null || !fml.getModList().containsKey(CLIENT_MOD)) continue;
            for (String json : summaries) {
                if (json.length() > LIMIT) continue;
                PacketBuffer data = new PacketBuffer(Unpooled.buffer());
                data.writeString(json);
                channel.sendTo(new FMLProxyPacket(data, CHANNEL), player);
            }
        }
    }
}
