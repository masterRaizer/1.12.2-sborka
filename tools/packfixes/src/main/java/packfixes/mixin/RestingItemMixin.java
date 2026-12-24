package packfixes.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.GroundItems;
import packfixes.PerfFixes;

/** See GroundItems: an item that lies still only grows older between its full updates. */
@Mixin(value = EntityItem.class, remap = false)
public abstract class RestingItemMixin {

    @Shadow private int field_70292_b;
    @Shadow private int field_145804_b;
    /** The blocks under and around the item after its last full update; null when it was not lying still. */
    @Unique private IBlockState packfixes$under;
    @Unique private IBlockState packfixes$around;

    @Inject(method = "func_70071_h_", at = @At("HEAD"), cancellable = true)
    private void packfixes$rest(CallbackInfo ci) {
        EntityItem self = (EntityItem) (Object) this;
        if (packfixes$under == null || GroundItems.due(self) || !GroundItems.still(self)
                || GroundItems.under(self) != packfixes$under || GroundItems.around(self) != packfixes$around) {
            return;
        }
        if (field_145804_b > 0 && field_145804_b != 32767) field_145804_b--;
        if (field_70292_b != -32768) field_70292_b++;
        PerfFixes.working("restingItems");
        ci.cancel();
    }

    @Inject(method = "func_70071_h_", at = @At("RETURN"))
    private void packfixes$updated(CallbackInfo ci) {
        EntityItem self = (EntityItem) (Object) this;
        if (GroundItems.still(self) && GroundItems.plain(self.getItem())) {
            packfixes$under = GroundItems.under(self);
            packfixes$around = GroundItems.around(self);
        } else {
            packfixes$under = null;
        }
    }

    /** A full stack cannot take or join another one, and a falling one looks for others five times less often. */
    @Inject(method = "func_85054_d", at = @At("HEAD"), cancellable = true)
    private void packfixes$nothingToJoin(CallbackInfo ci) {
        if (!GroundItems.mayJoin((EntityItem) (Object) this)) ci.cancel();
    }
}
