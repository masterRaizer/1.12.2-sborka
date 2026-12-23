package packfixes.mixin;

import com.ferreusveritas.dynamictrees.blocks.BlockBranch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import packfixes.TreeLuck;

/** Same percent and level limit as for ordinary trees. Tools other than Tinkers keep Dynamic Trees' own rule. */
@Mixin(value = BlockBranch.class, remap = false)
public abstract class DynamicTreesLuckMixin {

    @ModifyVariable(method = "futureBreak", at = @At("STORE"), index = 11)
    private int packfixes$limitLuck(int fortune, IBlockState state, World world, BlockPos pos, EntityLivingBase entity) {
        if (!TreeLuck.enabled || !TreeLuck.isTinkersTool(entity.getHeldItemMainhand())) return fortune;
        return Math.min(fortune, TreeLuck.maxLevel);
    }

    @ModifyConstant(method = "futureBreak", constant = @Constant(floatValue = 0.25F))
    private float packfixes$luckPercent(float perLevel, IBlockState state, World world, BlockPos pos,
                                        EntityLivingBase entity) {
        if (!TreeLuck.enabled || !TreeLuck.isTinkersTool(entity.getHeldItemMainhand())) return perLevel;
        return TreeLuck.percentPerLevel / 100F;
    }
}
