package backpackplus.client;

import backpackplus.BackpackPlus;
import backpackplus.auto.AutoClient;
import backpackplus.auto.Net;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * What JEI knows about machines. The server has no JEI, so the client tells it how the missing items are made, and the
 * server answers with a list that goes further down, until only raw materials are left.
 */
public final class MachineHint {
    private static final long NANOS = 8_000_000;
    /** A packet to the server may not be longer than 32 KB. */
    private static final int MAX_BYTES = 24_000, MAX_HINTS = 60;

    private static Function<ItemStack, String> source;
    private static Function<ItemStack, Net.Hint> recipes;
    private static final Map<String, String> KNOWN = new HashMap<>();
    private static final Set<String> TOLD = new HashSet<>();
    private static final Deque<ItemStack> TODO = new ArrayDeque<>();
    private static final List<Net.Hint> READY = new ArrayList<>();
    private static int bytes;
    /** The server was told something about the last answer. */
    private static boolean told;

    static void source(Function<ItemStack, String> names, Function<ItemStack, Net.Hint> ways) {
        source = names;
        recipes = ways;
        KNOWN.clear();
    }

    private static String key(ItemStack stack) {
        return stack.getItem().getRegistryName() + "@" + stack.getMetadata() + stack.getTagCompound();
    }

    /** Name of the machine; empty = simply to be found or mined. */
    static String of(ItemStack stack) {
        if (source == null || Net.fluidOf(stack) != null) {
            return "";
        }
        return KNOWN.computeIfAbsent(key(stack), key -> {
            try {
                return source.apply(stack);
            } catch (RuntimeException | LinkageError e) {
                return "";
            }
        });
    }

    /** True when there is something to tell, so a better answer will follow. */
    private static boolean ask(Net.Reply reply) {
        if (recipes == null) {
            return false;
        }
        boolean more = false;
        told = false;
        for (Net.Line line : reply.missing) {
            if (!"minecraft".equals(line.stack.getItem().getRegistryName().getNamespace()) || Net.fluidOf(line.stack) != null) {
                if (TOLD.add(key(line.stack))) {
                    TODO.add(line.stack);
                    more = true;
                }
            }
        }
        return more;
    }

    public MachineHint() {
        AutoClient.expand = MachineHint::ask;
        AutoClient.forget = () -> {
            TOLD.clear();
            TODO.clear();
            READY.clear();
            bytes = 0;
        };
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getMinecraft().player == null) {
            return;
        }
        AutoClient.tick();
        long until = System.nanoTime() + NANOS;
        while (!TODO.isEmpty() && System.nanoTime() < until) {
            ItemStack stack = TODO.poll();
            Net.Hint hint = null;
            try {
                hint = recipes.apply(stack);
            } catch (RuntimeException | LinkageError e) {
                // stays in the list as it is
            }
            if (hint == null) {
                BackpackPlus.LOG.debug("Machines: {} is found in the world", stack);
                continue;
            }
            BackpackPlus.LOG.debug("Machines: {}", hint);
            int size = size(hint);
            while (size > MAX_BYTES) {
                hint.ways.remove(hint.ways.size() - 1);
                size = size(hint);
            }
            if (bytes + size > MAX_BYTES || READY.size() >= MAX_HINTS) {
                send();
            }
            READY.add(hint);
            bytes += size;
        }
        if (TODO.isEmpty()) {
            if (!READY.isEmpty()) {
                send();
            } else if (!told) {
                AutoClient.settled();
            }
        }
    }

    private static int size(Net.Hint hint) {
        ByteBuf buf = Unpooled.buffer();
        try {
            hint.write(buf);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }

    private static void send() {
        told = true;
        Net.tell(READY);
        READY.clear();
        bytes = 0;
    }
}
