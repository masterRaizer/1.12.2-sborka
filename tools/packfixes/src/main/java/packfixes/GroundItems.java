package packfixes;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Thousands of small stacks lie on the ground after digging with a large tool, and every one of them takes as long as a
 * small mob: it falls onto its block again, looks for water, lava and other items. Equal drops of a digging player lie
 * down in full stacks, and an item that lies still is looked at only when something could have changed.
 */
public final class GroundItems {
    public static volatile boolean restingItems = true;
    public static volatile boolean mergeDrops = true;
    private static final int FULL_UPDATE_EVERY = 10;
    /** A stack takes more drops for this long and this far from where it fell. */
    private static final int MERGE_TICKS = 20;
    private static final double MERGE_DISTANCE_SQ = 6 * 6;

    /** Items that do something themselves while lying on the ground are always updated. */
    private static final Map<Item, Boolean> PLAIN = new IdentityHashMap<>();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    /** The last stack that is not full, by item. */
    private static final Map<Item, EntityItem> OPEN = new HashMap<>();
    private static int openSince;

    /** Lies on a block, dry, not burning, and nothing moves it. */
    public static boolean still(EntityItem entity) {
        return restingItems && !entity.world.isRemote && entity.getClass() == EntityItem.class && entity.onGround
                && !entity.noClip && !entity.isInWater() && !entity.isBurning() && !entity.isDead
                && entity.motionX * entity.motionX + entity.motionZ * entity.motionZ <= 1.0E-5
                && entity.motionY <= 0 && entity.motionY > -0.1;
    }

    /** The items that only lie there; the others get their own update from Forge. */
    public static boolean plain(ItemStack stack) {
        Item item = stack.getItem();
        Boolean plain = PLAIN.get(item);
        if (plain == null) {
            try {
                plain = item.getClass().getMethod("onEntityItemUpdate", EntityItem.class).getDeclaringClass() == Item.class;
            } catch (Throwable t) {
                plain = false;
            }
            PLAIN.put(item, plain);
        }
        return plain;
    }

    /** True when this tick needs the full update. */
    public static boolean due(EntityItem entity) {
        int age = entity.ticksExisted;
        return (age + entity.getEntityId()) % FULL_UPDATE_EVERY == 0 || age % 25 == 0;
    }

    /** False when the search for equal items nearby would find nothing to do. */
    public static boolean mayJoin(EntityItem entity) {
        if (!restingItems || entity.getClass() != EntityItem.class) return true;
        ItemStack stack = entity.getItem();
        if (stack.getCount() >= stack.getMaxStackSize()) return false;
        return entity.onGround || entity.ticksExisted % 5 == 0;
    }

    public static IBlockState under(EntityItem entity) {
        return entity.world.getBlockState(POS.setPos(entity.posX, entity.posY - 0.2, entity.posZ));
    }

    public static IBlockState around(EntityItem entity) {
        return entity.world.getBlockState(POS.setPos(entity.posX, entity.posY, entity.posZ));
    }

    /** Adds a new drop to a stack that has just fallen nearby; true when nothing is left to spawn. */
    public static boolean merge(World world, EntityItem dropped) {
        if (!mergeDrops || dropped.getClass() != EntityItem.class
                || !DigWatch.diggingNow(world, new BlockPos(dropped))) {
            return false;
        }
        if (DigWatch.now() - openSince > MERGE_TICKS) {
            OPEN.clear();
            openSince = DigWatch.now();
        }
        ItemStack drop = dropped.getItem();
        int most = Math.min(drop.getMaxStackSize(), 64);
        if (most <= 1) return false;
        EntityItem open = OPEN.get(drop.getItem());
        if (open == null || open.isDead || !open.addedToChunk || open.world != world
                || open.getDistanceSq(dropped) > MERGE_DISTANCE_SQ) {
            return false;
        }
        ItemStack lying = open.getItem();
        int room = most - lying.getCount();
        if (room <= 0 || !ItemStack.areItemsEqual(lying, drop) || !ItemStack.areItemStackTagsEqual(lying, drop)
                || !lying.areCapsCompatible(drop)) {
            return false;
        }
        int moved = Math.min(room, drop.getCount());
        ItemStack more = lying.copy();
        more.grow(moved);
        open.setItem(more);
        PerfFixes.working("mergeDrops");
        if (moved == drop.getCount()) return true;
        ItemStack rest = drop.copy();
        rest.shrink(moved);
        dropped.setItem(rest);
        return false;
    }

    /** Remembers a stack that has fallen, so that the next drops join it. */
    public static void spawned(EntityItem dropped) {
        if (mergeDrops && !dropped.isDead && dropped.getItem().getCount() < dropped.getItem().getMaxStackSize()) {
            OPEN.put(dropped.getItem().getItem(), dropped);
        }
    }

    /** The orb that takes the experience of the next ones. */
    private static EntityXPOrb openOrb;
    private static int openOrbSince;
    public static volatile boolean mergeOrbs = true;

    /** True when the experience of a new orb went to one that has just appeared nearby. */
    public static boolean joinOrb(Entity joining) {
        if (!mergeOrbs || !(joining instanceof EntityXPOrb) || joining.world.isRemote) return false;
        EntityXPOrb orb = (EntityXPOrb) joining;
        if (orb.getClass() != EntityXPOrb.class) {
            // the big orb that Clumps puts in the place of a new one
            if (DigWatch.diggingNow(orb.world, new BlockPos(orb))) {
                openOrb = orb;
                openOrbSince = DigWatch.now();
            }
            return false;
        }
        if (openOrb == null || openOrb.isDead || !openOrb.addedToChunk || openOrb.world != orb.world || orb.xpValue <= 0
                || openOrb.xpValue <= 0 || openOrb.xpValue > 1_000_000 || DigWatch.now() - openOrbSince > MERGE_TICKS
                || openOrb.getDistanceSq(orb) > MERGE_DISTANCE_SQ || !DigWatch.diggingNow(orb.world, new BlockPos(orb))) {
            return false;
        }
        openOrb.xpValue += orb.xpValue;
        PerfFixes.working("mergeOrbs");
        return true;
    }

    /** Nobody digs: keep no entity (and with it no world) in memory. */
    static void forget() {
        if (!OPEN.isEmpty()) OPEN.clear();
        openOrb = null;
    }

    private GroundItems() {}
}
