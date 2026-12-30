package packfixes.mixin;

import com.vanyabaou.radenchants.Utils.ClassHelper;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Stalls;

/**
 * RadEnchants asks twice a second, four times for every item a player carries or wears, whether the class of the item or
 * one of its parents has a name from the config, and walks through all of them for each name. The names of a class never
 * change: collect them once per class.
 */
@Mixin(value = ClassHelper.class, remap = false)
public abstract class RadEnchantsClassNamesMixin {
    @Unique private static final ClassValue<Set<String>> packfixes$names = new ClassValue<Set<String>>() {
        @Override
        protected Set<String> computeValue(Class<?> type) {
            Set<String> names = new HashSet<>();
            names.add(type.getSimpleName());
            if (type.getSuperclass() != null) names.addAll(get(type.getSuperclass()));
            for (Class<?> parent : type.getInterfaces()) names.addAll(get(parent));
            return Collections.unmodifiableSet(names);
        }
    };

    @Inject(method = "hasClassType", at = @At("HEAD"), cancellable = true)
    private static void packfixes$known(String itemClass, Class<?> currentClass, CallbackInfoReturnable<Boolean> cir) {
        if (Stalls.classNames) cir.setReturnValue(packfixes$names.get(currentClass).contains(itemClass));
    }
}
