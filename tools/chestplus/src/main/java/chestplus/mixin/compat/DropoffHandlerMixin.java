package chestplus.mixin.compat;

import chestplus.BigLogic;
import chestplus.IBigContainer;
import chestplus.Restock;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.quark.base.handler.DropoffHandler;
import vazkii.quark.management.feature.FavoriteItems;

/** Buttons beside the chest. The original takes only 64 out of a cell but gives the player all of it. */
@Mixin(value = DropoffHandler.class, remap = false)
public abstract class DropoffHandlerMixin {
    @Unique
    private static BigLogic cp$logic(EntityPlayer player) {
        return !player.isSpectator() && player.openContainer instanceof IBigContainer ? ((IBigContainer) player.openContainer).cpLogic() : null;
    }

    @Inject(method = "restock", at = @At("HEAD"), cancellable = true)
    private static void cp$restock(EntityPlayer player, boolean filtered, CallbackInfo ci) {
        BigLogic logic = cp$logic(player);
        if (logic != null) {
            Restock.toPlayer(logic, player, filtered);
            ci.cancel();
        }
    }

    @Inject(method = "dropoff", at = @At("HEAD"), cancellable = true)
    private static void cp$dropoff(EntityPlayer player, boolean smart, boolean useContainer, CallbackInfo ci) {
        BigLogic logic = useContainer ? cp$logic(player) : null;
        if (logic != null) {
            Restock.toChest(logic, player, smart, FavoriteItems::isItemFavorited);
            ci.cancel();
        }
    }
}
