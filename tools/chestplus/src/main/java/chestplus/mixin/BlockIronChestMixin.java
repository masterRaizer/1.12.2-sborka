package chestplus.mixin;

import chestplus.Cells;
import chestplus.IBigStore;
import chestplus.Packing;
import cpw.mods.ironchest.common.blocks.chest.BlockIronChest;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockIronChest.class, remap = false)
public abstract class BlockIronChestMixin {
    @Inject(method = "func_180663_b", at = @At("HEAD"))
    private void cp$pack(World world, BlockPos pos, IBlockState state, CallbackInfo ci) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IBigStore) {
            Block self = (Block) (Object) this;
            Packing.onBreak(world, pos, (IBigStore) te, new ItemStack(self, 1, self.damageDropped(state)));
        }
    }

    @Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
    private void cp$drops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune, CallbackInfo ci) {
        if (Packing.noUsualDrop(world, pos, world.getTileEntity(pos))) {
            ci.cancel();
        }
    }

    @Inject(method = "func_180657_a", at = @At("HEAD"), cancellable = true)
    private void cp$harvest(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity te, ItemStack tool, CallbackInfo ci) {
        if (te instanceof IBigStore && ((IBigStore) te).cpPacked()) {
            player.addStat(StatList.getBlockStats((Block) (Object) this));
            player.addExhaustion(0.005F);
            ci.cancel();
        }
    }

    @Inject(method = "func_180633_a", at = @At("TAIL"))
    private void cp$placed(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack, CallbackInfo ci) {
        Packing.onPlaced(world, world.getTileEntity(pos), placer, stack);
    }

    @Inject(method = "func_180641_l", at = @At("HEAD"), cancellable = true)
    private void cp$comparator(IBlockState state, World world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IBigStore && ((IBigStore) te).cpUpgrades().multiplier() > 1) {
            cir.setReturnValue(Cells.comparator((IBigStore) te));
        }
    }
}
