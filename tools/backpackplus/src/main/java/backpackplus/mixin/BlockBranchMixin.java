package backpackplus.mixin;

import backpackplus.TreeDrops;
import com.ferreusveritas.dynamictrees.blocks.BlockBranch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockBranch.class, remap = false)
public abstract class BlockBranchMixin {
    @Inject(method = "futureBreak", at = @At("HEAD"))
    private void bp$begin(IBlockState state, World world, BlockPos pos, EntityLivingBase entity, CallbackInfo ci) {
        if (!world.isRemote) {
            TreeDrops.begin(entity);
        }
    }

    @Inject(method = "futureBreak", at = @At("RETURN"))
    private void bp$end(IBlockState state, World world, BlockPos pos, EntityLivingBase entity, CallbackInfo ci) {
        if (!world.isRemote) {
            TreeDrops.end();
        }
    }
}
