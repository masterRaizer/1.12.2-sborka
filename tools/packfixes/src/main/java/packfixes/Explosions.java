package packfixes;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Tiberium ore blows up its neighbours, and the whole chain used to be computed inside one tick (up to 0.4 s while
 * digging in the Nether, and in a dense vein it ended with a stack overflow that stopped the server). The chain now goes
 * on for as many ticks as it needs. The order stays the same: when a block starts another explosion, the rest of the
 * blocks of the current one wait until that explosion is over. Also one explosion asks the world for each block only once
 * (its 1352 rays cross the same blocks again and again).
 */
public final class Explosions {
    public static volatile boolean gradualChains = true;
    public static volatile boolean blockCache = true;
    private static final long NANOS_PER_TICK = 20_000_000L;
    private static final int CHUNKS_NEEDED = 8;

    /** An explosion that has not started, or (blocks != null) the rest of one that was interrupted by another. */
    private static final class Later {
        final World world;
        final double x, y, z;
        float size;
        Explosion explosion;
        Iterator<BlockPos> blocks;
        float dropChance;
        boolean flaming;

        Later(World world, double x, double y, double z) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** The last one is the next to go on. */
    private static final ArrayDeque<Later> WAITING = new ArrayDeque<>();
    /** What the block that is being blown up has started. */
    private static final ArrayDeque<Later> STARTED = new ArrayDeque<>();
    private static int looping;
    private static Explosion interrupted;

    /** True when the explosion was taken over and goes off after the current block, in this or one of the next ticks. */
    public static boolean later(World world, double x, double y, double z, float size) {
        if (!gradualChains || looping == 0 || !(world instanceof WorldServer)) return false;
        PerfFixes.working("gradualExplosionChains");
        Later later = new Later(world, x, y, z);
        later.size = size;
        STARTED.add(later);
        return true;
    }

    /** The blocks of the explosion; the list ends early when one of them starts another explosion. */
    public static List<BlockPos> untilNext(World world, Explosion explosion, List<BlockPos> blocks, float dropChance,
                                           boolean flaming) {
        if (!gradualChains || !(world instanceof WorldServer)) return blocks;
        Iterator<BlockPos> all = blocks.iterator();
        looping++;
        return new AbstractList<BlockPos>() {
            @Override
            public Iterator<BlockPos> iterator() {
                return new Iterator<BlockPos>() {
                    private boolean over;

                    @Override
                    public boolean hasNext() {
                        if (over) return false;
                        if (STARTED.isEmpty() && all.hasNext()) return true;
                        over = true;
                        looping--;
                        if (!STARTED.isEmpty()) {
                            Vec3d at = explosion.getPosition();
                            Later rest = new Later(world, at.x, at.y, at.z);
                            rest.explosion = explosion;
                            rest.blocks = all;
                            rest.dropChance = dropChance;
                            rest.flaming = flaming;
                            interrupted = explosion;
                            interrupted(rest);
                        }
                        return false;
                    }

                    @Override
                    public BlockPos next() {
                        return all.next();
                    }
                };
            }

            @Override
            public BlockPos get(int index) {
                return blocks.get(index);
            }

            @Override
            public int size() {
                return blocks.size();
            }
        };
    }

    /** The fire of an interrupted explosion comes after its last block. */
    public static List<BlockPos> toBurn(Explosion explosion, List<BlockPos> blocks) {
        if (explosion != interrupted) return blocks;
        interrupted = null;
        return Collections.emptyList();
    }

    private static void interrupted(Later rest) {
        // even when no blocks are left: the fire comes last
        if (!STARTED.isEmpty()) WAITING.addLast(rest);
        while (!STARTED.isEmpty()) WAITING.addLast(STARTED.pollLast());
    }

    /** The same work as in ExplosionEventHandler.doExplosionB of Environmental Creepers. */
    private static void goOn(Later rest) {
        World world = rest.world;
        looping++;
        try {
            while (STARTED.isEmpty() && rest.blocks.hasNext()) {
                BlockPos pos = rest.blocks.next();
                IBlockState state = world.getBlockState(pos);
                if (state.getMaterial() == Material.AIR) continue;
                Block block = state.getBlock();
                if (block.canDropFromExplosion(rest.explosion)) {
                    block.dropBlockAsItemWithChance(world, pos, state, rest.dropChance, 0);
                }
                block.onBlockExploded(world, pos, rest.explosion);
            }
        } finally {
            looping--;
        }
        if (STARTED.isEmpty() && rest.flaming) {
            for (BlockPos pos : rest.explosion.getAffectedBlockPositions()) {
                if (world.rand.nextInt(3) == 0 && world.isAirBlock(pos) && world.getBlockState(pos.down()).isFullBlock()) {
                    world.setBlockState(pos, Blocks.FIRE.getDefaultState());
                }
            }
        }
        interrupted(rest);
    }

    /**
     * Whom the running chain has already hurt. In one tick such an entity takes only the strongest of the blasts, so it
     * must not be hurt again and again just because the chain takes longer than its half a second of protection.
     */
    private static final Map<EntityLivingBase, Integer> HURT = new IdentityHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void hurt(LivingHurtEvent event) {
        if (gradualChains && event.getSource().isExplosion() && event.getEntityLiving().world instanceof WorldServer) {
            HURT.put(event.getEntityLiving(), 0);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (WAITING.isEmpty()) {
            if (!HURT.isEmpty()) HURT.clear();
            return;
        }
        List<EntityLivingBase> hurt = new ArrayList<>(HURT.keySet());
        int[] protection = new int[hurt.size()];
        for (int i = 0; i < protection.length; i++) {
            EntityLivingBase entity = hurt.get(i);
            protection[i] = entity.hurtResistantTime;
            entity.hurtResistantTime = entity.maxHurtResistantTime;
        }
        try {
            long end = System.nanoTime() + NANOS_PER_TICK;
            do {
                Later next = WAITING.pollLast();
                // the dimension may have been unloaded meanwhile
                if (DimensionManager.getWorld(next.world.provider.getDimension()) != next.world) continue;
                // everybody has gone (/rtp): do not load the chunks again
                if (!next.world.isAreaLoaded(new BlockPos(next.x, next.y, next.z), CHUNKS_NEEDED)) continue;
                if (next.blocks != null) goOn(next);
                else next.world.newExplosion(null, next.x, next.y, next.z, next.size, true, true);
            } while (!WAITING.isEmpty() && System.nanoTime() < end);
        } finally {
            for (int i = 0; i < protection.length; i++) hurt.get(i).hurtResistantTime = protection[i];
        }
    }

    // ---- blocks around the explosion that is being computed ----
    private static final int SIDE = 32;
    private static final IBlockState[] STATES = new IBlockState[SIDE * SIDE * SIDE];
    private static final int[] STAMPS = new int[SIDE * SIDE * SIDE];
    private static int stamp;
    private static int minX, minY, minZ;

    public static void begin(double x, double y, double z) {
        stamp++;
        minX = (int) Math.floor(x) - SIDE / 2;
        minY = (int) Math.floor(y) - SIDE / 2;
        minZ = (int) Math.floor(z) - SIDE / 2;
    }

    /** The index of the block in the cache, or -1 when it is too far away. */
    public static int slot(BlockPos pos) {
        int x = pos.getX() - minX, y = pos.getY() - minY, z = pos.getZ() - minZ;
        return ((x | y | z) & -SIDE) != 0 ? -1 : (x * SIDE + y) * SIDE + z;
    }

    public static IBlockState known(int slot) {
        return STAMPS[slot] == stamp ? STATES[slot] : null;
    }

    public static void learn(int slot, IBlockState state) {
        STATES[slot] = state;
        STAMPS[slot] = stamp;
    }
}
