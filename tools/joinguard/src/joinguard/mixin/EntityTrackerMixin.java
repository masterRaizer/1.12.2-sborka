package joinguard.mixin;

import joinguard.SafeEntries;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTracker;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;
import java.util.Set;

/** SRG names: func_72788_a tick, func_180245_a updateVisibility, func_85172_a sendLeashedEntitiesInChunk. */
@Mixin(value = EntityTracker.class, remap = false)
public abstract class EntityTrackerMixin {

    @Shadow @Final private WorldServer field_72795_a;
    @Shadow @Final private Set<?> field_72793_b;

    @Shadow public abstract void func_72785_a(Entity entity, int range, int frequency, boolean velocity);

    @Shadow public abstract void func_72790_b(Entity entity);

    @Redirect(method = {"func_72788_a", "func_180245_a", "func_85172_a"},
            at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"))
    private Iterator<?> joinguard$walkCopy(Set<?> entries) {
        return new SafeEntries<>(entries);
    }

    @Inject(method = "func_72785_a", at = @At("HEAD"), cancellable = true)
    private void joinguard$track(Entity entity, int range, int frequency, boolean velocity, CallbackInfo ci) {
        if (field_72795_a.func_73046_m().func_152345_ab()) {
            SafeEntries.changed(field_72793_b, "added", entity);
            return;
        }
        SafeEntries.report("added from the thread " + Thread.currentThread().getName(), entity);
        ci.cancel();
        field_72795_a.func_73046_m().func_152344_a(() -> {
            if (!entity.field_70128_L) func_72785_a(entity, range, frequency, velocity);
        });
    }

    @Inject(method = "func_72790_b", at = @At("HEAD"), cancellable = true)
    private void joinguard$untrack(Entity entity, CallbackInfo ci) {
        if (field_72795_a.func_73046_m().func_152345_ab()) {
            SafeEntries.changed(field_72793_b, "removed", entity);
            return;
        }
        SafeEntries.report("removed from the thread " + Thread.currentThread().getName(), entity);
        ci.cancel();
        field_72795_a.func_73046_m().func_152344_a(() -> func_72790_b(entity));
    }
}
