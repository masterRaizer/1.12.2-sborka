package packfixes.mixin;

import com.brandon3055.draconicevolution.DEFeatures;
import com.brandon3055.draconicevolution.handlers.DEEventHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.NonNullList;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.PerfFixes;

/**
 * Draconic Evolution changes the dig speed only for its draconic helmet (under water) and chestplate (in the air), but
 * copies all armor and baubles of the player, with their NBT, on every speed check: once per block of an area tool.
 * Without those two pieces the handler can not change anything, so it is skipped.
 */
@Mixin(value = DEEventHandler.class, remap = false)
public abstract class DraconicBreakSpeedMixin {

    @Inject(method = "getBreakSpeed", at = @At("HEAD"), cancellable = true)
    private void packfixes$onlyWithDraconicArmor(PlayerEvent.BreakSpeed event, CallbackInfo ci) {
        EntityPlayer player = event.getEntityPlayer();
        if (!PerfFixes.draconicBreakSpeed || player == null) return;
        NonNullList<ItemStack> armor = player.inventory.armorInventory;
        if (armor.size() < 4) return;
        Item helmet = armor.get(3).getItem();
        Item chest = armor.get(2).getItem();
        if (helmet != DEFeatures.draconicHelm && chest != DEFeatures.draconicChest) {
            PerfFixes.working("draconicBreakSpeed");
            ci.cancel();
        }
    }
}
