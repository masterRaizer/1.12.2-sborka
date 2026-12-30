package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import packfixes.Explosions;

/** See Explosions: ore destroyed by an explosion blows up in one of the next ticks and not inside of that explosion. */
@Mixin(targets = "com.sosnitzka.taiga.blocks.BlockTiberium", remap = false)
public abstract class TiberiumChainMixin {

    @WrapOperation(method = "func_180652_a", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_72885_a(Lnet/minecraft/entity/Entity;DDDFZZ)Lnet/minecraft/world/Explosion;"))
    private Explosion packfixes$later(World world, Entity cause, double x, double y, double z, float size, boolean fire,
                                      boolean smoke, Operation<Explosion> now) {
        return Explosions.later(world, x, y, z, size) ? null : now.call(world, cause, x, y, z, size, fire, smoke);
    }
}
