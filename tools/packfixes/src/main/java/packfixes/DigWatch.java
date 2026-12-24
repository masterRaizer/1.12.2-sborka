package packfixes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * While a player digs, the tool loses durability and drops arrive every tick, and each of these inventory changes makes
 * the game look through the whole inventory for advancements and quests. During digging that check is done once for a
 * series of changes: at most a second later, and at once when a new kind of item appears, when digging ends, a container
 * is opened, the player dies or leaves. Crafting, casting, trading and everything else without digging is not touched.
 */
public final class DigWatch {
    public static volatile boolean enabled = true;
    /** Digging is over when no block was broken for this many ticks. */
    private static final int DIGGING_TICKS = 20;
    private static final int CHECK_EVERY = 20;
    public static final int ADVANCEMENTS = 0;
    public static final int QUESTS = 1;

    /** The check for FTB Quests; null without that mod. */
    static volatile java.util.function.Consumer<EntityPlayerMP> questCheck;

    private static final Map<EntityPlayerMP, Digger> DIGGERS = new WeakHashMap<>();
    private static int now;
    private static boolean flushing;
    /** Start of the current server tick. */
    static long tickStart;

    private static final class Digger {
        int lastBreak;
        final boolean[] waiting = new boolean[2];
        final int[] lastCheck = {now - CHECK_EVERY, now - CHECK_EVERY};
        /** Kinds of items the inventory held at the last check. */
        final Object[] seen = new Object[2];
    }

    /** True when the check has to wait; it is then done later by this class. */
    public static boolean postpone(EntityPlayer owner, int check) {
        if (!enabled || flushing || !(owner instanceof EntityPlayerMP)) {
            return false;
        }
        EntityPlayerMP player = (EntityPlayerMP) owner;
        Digger digger = DIGGERS.get(player);
        if (digger == null || player.openContainer != player.inventoryContainer) {
            return false;
        }
        Set<Object> kinds = kinds(player);
        @SuppressWarnings("unchecked")
        Set<Object> seen = (Set<Object>) digger.seen[check];
        if (seen == null || !seen.containsAll(kinds) || now - digger.lastCheck[check] >= CHECK_EVERY) {
            digger.seen[check] = kinds;
            digger.lastCheck[check] = now;
            digger.waiting[check] = false;
            return false;
        }
        digger.waiting[check] = true;
        PerfFixes.working("inventoryChecksWhileDigging");
        return true;
    }

    /**
     * What counts as "a new kind of item": item and metadata, and the data of a stack, so that a Tinkers part of another
     * material is new. Not for the held tool, whose data changes with every block, nor for backpacks.
     */
    private static Set<Object> kinds(EntityPlayerMP player) {
        Set<Object> kinds = new HashSet<>();
        ItemStack tool = player.getHeldItemMainhand();
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            Item item = stack.getItem();
            long kind = (long) System.identityHashCode(item) << 32;
            if (!stack.isItemStackDamageable()) {
                kind ^= (long) stack.getMetadata() << 8;
            }
            NBTTagCompound data = stack.getTagCompound();
            if (data != null && stack != tool && !BackpackSync.isBackpack(item)) {
                kind ^= data.hashCode() * 31L;
            }
            kinds.add(kind);
        }
        return kinds;
    }

    private static void check(EntityPlayerMP player, Digger digger, int check) {
        digger.waiting[check] = false;
        digger.lastCheck[check] = now;
        digger.seen[check] = kinds(player);
        flushing = true;
        try {
            if (check == ADVANCEMENTS) {
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.inventory);
            } else if (questCheck != null) {
                questCheck.accept(player);
            }
        } finally {
            flushing = false;
        }
    }

    /** True when a player broke a block near this place in this tick. */
    static boolean diggingNow(World world, BlockPos pos) {
        for (Map.Entry<EntityPlayerMP, Digger> entry : DIGGERS.entrySet()) {
            EntityPlayerMP player = entry.getKey();
            if (entry.getValue().lastBreak == now && player.world == world && player.getDistanceSq(pos) < 32 * 32) {
                return true;
            }
        }
        return false;
    }

    static int now() {
        return now;
    }

    private static void stop(EntityPlayer owner) {
        if (owner instanceof EntityPlayerMP) {
            Digger digger = DIGGERS.remove(owner);
            for (int check = 0; digger != null && check < 2; check++) {
                if (digger.waiting[check]) {
                    check((EntityPlayerMP) owner, digger, check);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void breaking(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof EntityPlayerMP && !(event.getPlayer() instanceof FakePlayer)) {
            DIGGERS.computeIfAbsent((EntityPlayerMP) event.getPlayer(), ignored -> new Digger()).lastBreak = now;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            tickStart = System.nanoTime();
            now++;
            return;
        }
        if (DIGGERS.isEmpty()) {
            GroundItems.forget();
            return;
        }
        for (Map.Entry<EntityPlayerMP, Digger> entry : new ArrayList<>(DIGGERS.entrySet())) {
            EntityPlayerMP player = entry.getKey();
            Digger digger = entry.getValue();
            if (now - digger.lastBreak > DIGGING_TICKS) {
                stop(player);
                continue;
            }
            // one kind of check a tick, so that they do not add up
            for (int check = 0; check < 2; check++) {
                if (digger.waiting[check] && now - digger.lastCheck[check] >= CHECK_EVERY) {
                    check(player, digger, check);
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void opened(PlayerContainerEvent.Open event) {
        stop(event.getEntityPlayer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void died(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) {
            stop((EntityPlayerMP) event.getEntityLiving());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void left(PlayerEvent.PlayerLoggedOutEvent event) {
        stop(event.player);
    }
}
