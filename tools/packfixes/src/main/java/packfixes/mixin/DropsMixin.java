package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import packfixes.GroundItems;

/** See GroundItems.merge. */
@Mixin(value = Block.class, remap = false)
public abstract class DropsMixin {

    @WrapOperation(method = "func_180635_a", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;func_72838_d(Lnet/minecraft/entity/Entity;)Z"))
    private static boolean packfixes$fall(World world, Entity entity, Operation<Boolean> spawn) {
        if (!(entity instanceof EntityItem)) return spawn.call(world, entity);
        if (GroundItems.merge(world, (EntityItem) entity)) return true;
        boolean spawned = spawn.call(world, entity);
        if (spawned) GroundItems.spawned((EntityItem) entity);
        return spawned;
    }
}
