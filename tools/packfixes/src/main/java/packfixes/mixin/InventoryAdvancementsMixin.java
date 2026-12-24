package packfixes.mixin;

import java.util.Iterator;
import java.util.Set;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.entity.player.InventoryPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.AdvancementCheck;

/** Skips the inventory walk for advancements that ask for an item the player does not carry. See AdvancementCheck. */
@Mixin(targets = "net.minecraft.advancements.critereon.InventoryChangeTrigger$Listeners", remap = false)
public abstract class InventoryAdvancementsMixin {

    @Unique private AdvancementCheck packfixes$check;

    @Redirect(method = "func_192486_a", at = @At(value = "INVOKE", ordinal = 0, target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"))
    private Iterator<?> packfixes$candidates(Set<?> listeners, InventoryPlayer inventory) {
        if (!AdvancementCheck.usable()) {
            packfixes$check = null;
            return listeners.iterator();
        }
        if (packfixes$check == null) packfixes$check = new AdvancementCheck();
        return packfixes$check.candidates(listeners, inventory);
    }

    @Redirect(method = "func_192486_a", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/critereon/InventoryChangeTrigger$Instance;func_192265_a(Lnet/minecraft/entity/player/InventoryPlayer;)Z"))
    private boolean packfixes$test(InventoryChangeTrigger.Instance criterion, InventoryPlayer inventory) {
        return !(packfixes$check != null && packfixes$check.hopeless(criterion)) && criterion.test(inventory);
    }

    @Inject(method = "func_192486_a", at = @At("RETURN"))
    private void packfixes$end(InventoryPlayer inventory, CallbackInfo ci) {
        if (packfixes$check != null) packfixes$check.end();
    }

    @Inject(method = {"func_192489_a", "func_192487_b"}, at = @At("RETURN"))
    private void packfixes$listenersChanged(ICriterionTrigger.Listener<InventoryChangeTrigger.Instance> listener, CallbackInfo ci) {
        if (packfixes$check != null) packfixes$check.listenersChanged();
    }
}
