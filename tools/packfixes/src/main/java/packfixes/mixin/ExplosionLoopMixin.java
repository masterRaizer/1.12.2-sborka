package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fi.dy.masa.environmentalcreepers.config.Configs;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import packfixes.Explosions;

import java.util.List;

/** See Explosions: Environmental Creepers blows up the blocks of all explosions in this pack. */
@Mixin(targets = "fi.dy.masa.environmentalcreepers.event.ExplosionEventHandler", remap = false)
public abstract class ExplosionLoopMixin {

    @WrapOperation(method = "doExplosionB", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/Explosion;func_180343_e()Ljava/util/List;"))
    private List<BlockPos> packfixes$blocks(Explosion explosion, Operation<List<BlockPos>> all, World world, Explosion same,
                                            boolean spawnParticles, boolean isCreeper, boolean isSmoking, boolean isFlaming,
                                            float explosionSize) {
        double chance = isCreeper ? Configs.creeperExplosionBlockDropChance : Configs.otherExplosionBlockDropChance;
        return Explosions.untilNext(world, explosion, all.call(explosion), (float) chance, isFlaming);
    }

    @WrapOperation(method = "doExplosionB", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/Explosion;func_180343_e()Ljava/util/List;"))
    private List<BlockPos> packfixes$fire(Explosion explosion, Operation<List<BlockPos>> all) {
        return Explosions.toBurn(explosion, all.call(explosion));
    }
}
