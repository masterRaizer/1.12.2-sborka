package packfixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Packets carry the damage as a short too, so a tool worn beyond 32767 looked new on the client, and a click in the
 * creative inventory sent that back and repaired it. The full number travels in the tag and is taken out on arrival.
 */
@Mixin(value = PacketBuffer.class, remap = false)
public abstract class HighDamagePacketMixin {

    private static final String DAMAGE = "PackfixesDamage";

    @ModifyExpressionValue(method = "func_150788_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/item/Item;getNBTShareTag(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/nbt/NBTTagCompound;"))
    private NBTTagCompound packfixes$sendDamage(NBTTagCompound tag, ItemStack stack) {
        int damage = stack.getItemDamage();
        if (damage <= Short.MAX_VALUE) return tag;
        NBTTagCompound full = tag == null ? new NBTTagCompound() : tag.copy();
        full.setInteger(DAMAGE, damage);
        return full;
    }

    @Inject(method = "func_150791_c", at = @At("RETURN"))
    private void packfixes$receiveDamage(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack stack = cir.getReturnValue();
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(DAMAGE)) return;
        int damage = tag.getInteger(DAMAGE);
        tag.removeTag(DAMAGE);
        if (tag.isEmpty()) stack.setTagCompound(null);
        if (damage > Short.MAX_VALUE) stack.setItemDamage(damage);
    }
}
