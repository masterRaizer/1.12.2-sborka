package net.minecraft.world;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.Random;

/** Compile-only stub, SRG names of Minecraft 1.12.2. */
public abstract class World {
    public IChunkProvider func_72863_F() { return null; }                                    // getChunkProvider
    public IBlockState func_180495_p(BlockPos p) { return null; }                             // getBlockState
    public boolean func_175623_d(BlockPos p) { return false; }                                // isAirBlock
    public boolean func_180501_a(BlockPos p, IBlockState s, int f) { return false; }          // setBlockState
    public boolean func_175698_g(BlockPos p) { return false; }                                // setBlockToAir
    public boolean func_175678_i(BlockPos p) { return false; }                                // canSeeSky
    public void func_175722_b(BlockPos p, Block b, boolean o) {}                              // notifyNeighborsOfStateChange
    public void func_190524_a(BlockPos p, Block b, BlockPos from) {}                          // neighborChanged
    public void func_189507_a(BlockPos p, IBlockState s, Random r) {}                         // immediateBlockTick
    public void func_175684_a(BlockPos p, Block b, int delay) {}                              // scheduleUpdate
    public boolean func_175707_a(BlockPos from, BlockPos to) { return false; }                // isAreaLoaded
}
