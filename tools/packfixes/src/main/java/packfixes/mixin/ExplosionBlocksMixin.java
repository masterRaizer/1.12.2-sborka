package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.Explosions;

/** See Explosions: the rays of one explosion ask for each block once. */
@Mixin(value = Explosion.class, remap = false)
public abstract class ExplosionBlocksMixin {

    @Shadow @Final private World field_77287_j;
    @Shadow @Final private double field_77284_b;
    @Shadow @Final private double field_77285_c;
    @Shadow @Final private double field_77282_d;

    @Inject(method = "func_77278_a", at = @At("HEAD"))
    private void packfixes$begin(CallbackInfo ci) {
        if (Explosions.blockCache && !field_77287_j.isRemote) Explosions.begin(field_77284_b, field_77285_c, field_77282_d);
    }

    @WrapOperation(method = "func_77278_a", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_180495_p(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState packfixes$block(World world, BlockPos pos, Operation<IBlockState> read) {
        int slot = Explosions.blockCache && !world.isRemote ? Explosions.slot(pos) : -1;
        if (slot < 0) return read.call(world, pos);
        IBlockState state = Explosions.known(slot);
        if (state == null) Explosions.learn(slot, state = read.call(world, pos));
        return state;
    }
}
