package packfixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.BackpackSync;

/** See BackpackSync. */
@Mixin(value = Container.class, remap = false)
public abstract class BackpackSyncMixin {

    @Unique private ItemStack[] packfixes$seen;
    @Unique private int packfixes$slot;
    @Unique private int packfixes$tick;

    @Inject(method = "func_75142_b", at = @At("HEAD"))
    private void packfixes$start(CallbackInfo ci) {
        packfixes$slot = 0;
        packfixes$tick++;
    }

    @WrapOperation(method = "func_75142_b", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;func_77989_b(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z"))
    private boolean packfixes$compare(ItemStack sent, ItemStack current, Operation<Boolean> compare) {
        int slot = packfixes$slot++;
        if (!((Object) this instanceof ContainerPlayer)) return compare.call(sent, current);
        if (packfixes$seen == null || packfixes$seen.length <= slot) {
            packfixes$seen = packfixes$seen == null ? new ItemStack[Math.max(46, slot + 1)]
                    : java.util.Arrays.copyOf(packfixes$seen, slot + 16);
        }
        if (BackpackSync.later(sent, current, packfixes$seen[slot], slot, packfixes$tick)) return true;
        packfixes$seen[slot] = current;
        return compare.call(sent, current);
    }
}
