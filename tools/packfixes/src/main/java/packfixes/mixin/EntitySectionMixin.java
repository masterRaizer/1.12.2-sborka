package packfixes.mixin;

import net.minecraft.util.ClassInheritanceMultiMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.ItemCollisions;

import java.util.ArrayList;
import java.util.List;

/** See ItemCollisions. The second list appears when an item first moves in the section. */
@Mixin(value = ClassInheritanceMultiMap.class, remap = false)
public abstract class EntitySectionMixin implements ItemCollisions.Section {

    @Shadow @Final private List<Object> field_181745_e;
    @Unique private List<Object> packfixes$obstacles;

    @Override
    public List<Object> packfixes$obstacles() {
        if (packfixes$obstacles == null) {
            List<Object> list = new ArrayList<>();
            for (Object o : field_181745_e) if (!ItemCollisions.passable(o)) list.add(o);
            packfixes$obstacles = list;
        }
        return packfixes$obstacles;
    }

    @Inject(method = "add", at = @At("RETURN"))
    private void packfixes$added(Object entity, CallbackInfoReturnable<Boolean> cir) {
        if (packfixes$obstacles != null && !ItemCollisions.passable(entity)) packfixes$obstacles.add(entity);
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void packfixes$removed(Object entity, CallbackInfoReturnable<Boolean> cir) {
        if (packfixes$obstacles != null && !ItemCollisions.passable(entity)) packfixes$obstacles.remove(entity);
    }
}
