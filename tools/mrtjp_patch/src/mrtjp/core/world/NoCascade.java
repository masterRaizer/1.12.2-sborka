package mrtjp.core.world;

import codechicken.lib.util.BlockUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Added to MrTJPCore by tools/mrtjp_patch. The world generators (marble caves, volcanoes, ore clusters) call these
 * instead of World methods. A block in a chunk that is not loaded yet is never read or written, so generation stops at
 * the edge of the loaded area instead of loading (and generating) the neighbour chunk: no cascading worldgen.
 * An unloaded block reads as bedrock: cave flood fill and volcano checks treat it as "not replaceable".
 */
public final class NoCascade {
    private NoCascade() {}

    public static boolean loaded(World w, BlockPos p) {
        return w.func_72863_F().func_186026_b(p.func_177958_n() >> 4, p.func_177952_p() >> 4) != null;
    }

    private static boolean outside(BlockPos p) {
        return p.func_177956_o() < 0 || p.func_177956_o() >= 256;
    }

    /** World.getBlockState */
    public static IBlockState getBlockState(World w, BlockPos p) {
        if (outside(p) || loaded(w, p)) return w.func_180495_p(p);
        return Blocks.field_150357_h.func_176223_P();
    }

    /** World.isAirBlock */
    public static boolean isAirBlock(World w, BlockPos p) {
        return (outside(p) || loaded(w, p)) && w.func_175623_d(p);
    }

    /** True when a block next to p (sideways) is in a chunk that is not loaded: p is on the edge of the loaded area. */
    private static boolean edge(World w, BlockPos p) {
        return !loaded(w, p.func_177982_a(-1, 0, 0)) || !loaded(w, p.func_177982_a(1, 0, 0))
                || !loaded(w, p.func_177982_a(0, 0, -1)) || !loaded(w, p.func_177982_a(0, 0, 1));
    }

    /**
     * World.setBlockState(pos, state, flags). On the edge of the loaded area, neighbour and observer updates (flags 1
     * and 16) would read the unloaded neighbour, so there the block is set with flags 2|16 (client update only).
     */
    public static boolean setBlockState(World w, BlockPos p, IBlockState s, int flags) {
        if (!loaded(w, p)) return false;
        if (edge(w, p)) flags = (flags & ~1) | 16;
        return w.func_180501_a(p, s, flags);
    }

    /** World.setBlockToAir = setBlockState(pos, air, 3), with the same edge rule. */
    public static boolean setBlockToAir(World w, BlockPos p) {
        return setBlockState(w, p, Blocks.field_150350_a.func_176223_P(), 3);
    }

    /** World.canSeeSky */
    public static boolean canSeeSky(World w, BlockPos p) {
        return loaded(w, p) && w.func_175678_i(p);
    }

    /** World.notifyNeighborsOfStateChange: only neighbours in loaded chunks are notified. */
    public static void notifyNeighborsOfStateChange(World w, BlockPos p, Block b, boolean observers) {
        if (loaded(w, p.func_177982_a(-1, 0, 0)) && loaded(w, p.func_177982_a(1, 0, 0))
                && loaded(w, p.func_177982_a(0, 0, -1)) && loaded(w, p.func_177982_a(0, 0, 1))) {
            w.func_175722_b(p, b, observers);
            return;
        }
        int[][] d = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
        for (int[] o : d) {
            BlockPos n = p.func_177982_a(o[0], o[1], o[2]);
            if (loaded(w, n)) w.func_190524_a(n, b, p);
        }
    }

    /** World.neighborChanged */
    public static void neighborChanged(World w, BlockPos p, Block b, BlockPos from) {
        if (loaded(w, p)) w.func_190524_a(p, b, from);
    }

    /**
     * World.immediateBlockTick (volcano lava). Lava flow reads blocks up to 8 away, so tick at once only when that
     * area is loaded; otherwise schedule a normal tick, which the server runs later without loading chunks.
     */
    public static void immediateBlockTick(World w, BlockPos p, IBlockState s, Random r) {
        if (w.func_175707_a(p.func_177982_a(-8, 0, -8), p.func_177982_a(8, 0, 8))) w.func_189507_a(p, s, r);
        else if (loaded(w, p)) w.func_175684_a(p, s.func_177230_c(), 1);
    }

    /** WorldLib.isBlockTouchingAir (receiver is the WorldLib$ module): any of the 6 neighbours is loaded air. */
    public static boolean isBlockTouchingAir(Object worldLib, World w, BlockPos p) {
        return isAirBlock(w, p.func_177982_a(-1, 0, 0)) || isAirBlock(w, p.func_177982_a(1, 0, 0))
                || isAirBlock(w, p.func_177982_a(0, -1, 0)) || isAirBlock(w, p.func_177982_a(0, 1, 0))
                || isAirBlock(w, p.func_177982_a(0, 0, -1)) || isAirBlock(w, p.func_177982_a(0, 0, 1));
    }

    /** CodeChickenLib BlockUtils.fireBlockUpdate */
    public static void fireBlockUpdate(World w, BlockPos p) {
        if (loaded(w, p)) BlockUtils.fireBlockUpdate(w, p);
    }
}
