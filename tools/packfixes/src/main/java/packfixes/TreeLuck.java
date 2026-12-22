package packfixes;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Luck (lapis) on a Tinkers axe gives more logs: +percent of the felled logs per level.
 * <ul>
 * <li>Trees felled by TreeChopper: it drops every log itself and never looks at the tool, so the extra logs are
 * added inside TreeHandler.DestroyTree (TreeChopperLuckMixin).</li>
 * <li>Logs harvested by the player (sneaking, or the lumber axe's own felling): HarvestDropsEvent.</li>
 * <li>Dynamic Trees already count 25% per Fortune level when they fell the tree themselves. TreeChopper used to
 * break their branches first, which dropped no logs at all; it now leaves them alone.</li>
 * </ul>
 * Only logs that belong to a tree with living leaves count, otherwise placing and chopping a log would multiply it.
 */
public class TreeLuck {

    /** Longest search for leaves from one log: enough for any normal tree, small enough for log houses. */
    private static final int MAX_SEARCH = 512;

    public static boolean dynamicTreesFellThemselves;
    public static boolean enabled;
    public static int percentPerLevel = 25;
    public static int maxLevel = 20;

    /** True for a branch of Dynamic Trees. By name, so packfixes does not need Dynamic Trees installed. */
    public static boolean isDynamicBranch(Block block) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if ("com.ferreusveritas.dynamictrees.blocks.BlockBranch".equals(c.getName())) return true;
        }
        return false;
    }

    public static boolean isTinkersTool(ItemStack stack) {
        return !stack.isEmpty() && String.valueOf(stack.getItem().getRegistryName()).startsWith("tconstruct:");
    }

    /** Luck level that counts for logs: 0 for anything but a Tinkers tool. */
    public static int luckLevel(ItemStack stack) {
        if (!enabled || !isTinkersTool(stack)) return 0;
        return Math.min(EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, stack), maxLevel);
    }

    private static float bonus(int level) {
        return level * percentPerLevel / 100f;
    }

    /** Called by TreeChopper's felling before it removes the logs. */
    public static void dropExtraLogs(World world, EntityPlayer player, Map<BlockPos, IBlockState> logs) {
        if (world.isRemote || player.capabilities.isCreativeMode) return;
        float bonus = bonus(luckLevel(player.getHeldItemMainhand()));
        if (bonus <= 0 || logs.isEmpty() || !hasLivingLeaves(world, logs.keySet())) return;

        // the fractions of all logs add up; what is left over is the chance for one more log
        float due = world.rand.nextFloat();
        for (Map.Entry<BlockPos, IBlockState> log : logs.entrySet()) {
            due += bonus;
            int count = (int) due;
            if (count == 0) continue;
            due -= count;
            ItemStack extra = logItem(world, log.getKey(), log.getValue());
            if (extra.isEmpty()) continue;
            extra.setCount(Math.min(count, extra.getMaxStackSize()));
            Block.spawnAsEntity(world, log.getKey(), extra);
        }
    }

    /** What the log itself drops, without side products such as resin. */
    private static ItemStack logItem(World world, BlockPos pos, IBlockState state) {
        NonNullList<ItemStack> drops = NonNullList.create();
        state.getBlock().getDrops(drops, world, pos, state, 0);
        for (ItemStack drop : drops) {
            if (isLogItem(world, pos, state, drop)) return drop.copy();
        }
        return ItemStack.EMPTY;
    }

    private static boolean isLogItem(World world, BlockPos pos, IBlockState state, ItemStack drop) {
        Block block = Block.getBlockFromItem(drop.getItem());
        return block == state.getBlock() || block.isWood(world, pos);
    }

    @SubscribeEvent
    public void onHarvest(BlockEvent.HarvestDropsEvent event) {
        EntityPlayer player = event.getHarvester();
        World world = event.getWorld();
        if (player == null || world.isRemote || event.isSilkTouching()) return;
        IBlockState state = event.getState();
        BlockPos pos = event.getPos();
        if (!state.getBlock().isWood(world, pos) || isDynamicBranch(state.getBlock())) return;
        float bonus = bonus(luckLevel(player.getHeldItemMainhand()));
        if (bonus <= 0 || !hasLivingLeavesAround(world, pos, state.getBlock())) return;

        int count = (int) (bonus + world.rand.nextFloat());
        if (count == 0) return;
        for (ItemStack drop : event.getDrops()) {
            if (!isLogItem(world, pos, state, drop)) continue;
            ItemStack extra = drop.copy();
            extra.setCount(Math.min(count, extra.getMaxStackSize()));
            event.getDrops().add(extra);
            return;
        }
    }

    private static boolean hasLivingLeaves(World world, Set<BlockPos> logs) {
        for (BlockPos log : logs) {
            for (BlockPos near : around(log)) if (isLivingLeaf(world, near)) return true;
        }
        return false;
    }

    /** The harvested log may be far below the leaves: follow the connected logs of the same kind. */
    private static boolean hasLivingLeavesAround(World world, BlockPos start, Block wood) {
        Set<BlockPos> seen = new HashSet<>(Collections.singleton(start));
        Deque<BlockPos> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            for (BlockPos near : around(queue.remove())) {
                if (seen.contains(near) || !world.isBlockLoaded(near)) continue;
                if (isLivingLeaf(world, near)) return true;
                if (seen.size() < MAX_SEARCH && world.getBlockState(near).getBlock() == wood) {
                    seen.add(near);
                    queue.add(near);
                }
            }
        }
        return false;
    }

    private static List<BlockPos> around(BlockPos pos) {
        List<BlockPos> list = new ArrayList<>(26);
        for (int y = 1; y >= -1; y--) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x != 0 || y != 0 || z != 0) list.add(pos.add(x, y, z));
        }
        return list;
    }

    /** Leaves placed by a player are marked decayable=false. */
    private static boolean isLivingLeaf(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) return false;
        IBlockState state = world.getBlockState(pos);
        if (!state.getBlock().isLeaves(state, world, pos)) return false;
        for (Map.Entry<IProperty<?>, Comparable<?>> property : state.getProperties().entrySet()) {
            if ("decayable".equals(property.getKey().getName())) return Boolean.TRUE.equals(property.getValue());
        }
        return true;
    }
}
