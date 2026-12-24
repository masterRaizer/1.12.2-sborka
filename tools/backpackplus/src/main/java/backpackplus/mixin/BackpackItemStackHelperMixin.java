package backpackplus.mixin;

import com.cleanroommc.retrosophisticatedbackpacks.util.BackpackItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The slot number is stored in one byte, so slots from 256 on would come back as 0, 1, 2... Adds the full number. */
@Mixin(value = BackpackItemStackHelper.class, remap = false)
public abstract class BackpackItemStackHelperMixin {
    @Inject(method = "saveAllSlotsExtended", at = @At("RETURN"))
    private void bp$save(NBTTagCompound nbt, NonNullList<ItemStack> inventory, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (inventory.size() <= 256) {
            return;
        }
        NBTTagList list = nbt.getTagList("Items", 10);
        int entry = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (!inventory.get(slot).isEmpty()) {
                if (slot > 255) {
                    list.getCompoundTagAt(entry).setInteger("BigSlot", slot);
                }
                entry++;
            }
        }
    }

    @Inject(method = "loadAllItemsExtended", at = @At("HEAD"), cancellable = true)
    private void bp$load(NBTTagCompound nbt, NonNullList<ItemStack> inventory, CallbackInfo ci) {
        if (inventory.size() <= 256) {
            return;
        }
        NBTTagList list = nbt.getTagList("Items", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int slot = tag.hasKey("BigSlot") ? tag.getInteger("BigSlot") : tag.getByte("Slot") & 255;
            if (slot >= 0 && slot < inventory.size()) {
                inventory.set(slot, BackpackItemStackHelper.INSTANCE.loadItemStackExtended(tag));
            }
        }
        ci.cancel();
    }
}
