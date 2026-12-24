package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import packfixes.ItemCollisions;

import java.util.List;

/** See ItemCollisions. */
@Mixin(value = World.class, remap = false)
public abstract class ItemCollisionsMixin {

    @WrapOperation(method = "func_184144_a", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_72839_b(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"))
    private List<Entity> packfixes$obstacles(World world, Entity mover, AxisAlignedBB box, Operation<List<Entity>> original) {
        if (!ItemCollisions.enabled || world.isRemote || !ItemCollisions.passable(mover)) return original.call(world, mover, box);
        return ItemCollisions.obstacles(world, mover, box);
    }
}
