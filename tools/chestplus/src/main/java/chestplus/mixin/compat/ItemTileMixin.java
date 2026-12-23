package chestplus.mixin.compat;

import chestplus.IBigStore;
import chestplus.Packing;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tschipp.carryon.common.item.ItemTile;

/** The carried item keeps only an id: thousands of stacks in it would not fit into a packet. */
@Mixin(value = ItemTile.class, remap = false)
public abstract class ItemTileMixin {
    @Inject(method = "storeTileData", at = @At("RETURN"))
    private static void cp$slim(TileEntity tile, World world, BlockPos pos, IBlockState state, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && tile instanceof IBigStore && !world.isRemote) {
            Packing.slimTag((IBigStore) tile, stack.getTagCompound().getCompoundTag(ItemTile.TILE_DATA_KEY));
        }
    }
}
