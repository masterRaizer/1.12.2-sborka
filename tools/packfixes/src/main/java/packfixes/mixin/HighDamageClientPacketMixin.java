package packfixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.common.util.PacketUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Clicks in an inventory go to the server through Forge's own writer, see {@link HighDamagePacketMixin}. */
@Mixin(value = PacketUtil.class, remap = false)
public abstract class HighDamageClientPacketMixin {

    @ModifyExpressionValue(method = "writeItemStackFromClientToServer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;func_77978_p()Lnet/minecraft/nbt/NBTTagCompound;"))
    private static NBTTagCompound packfixes$sendDamage(NBTTagCompound tag, PacketBuffer buffer, ItemStack stack) {
        int damage = stack.getItemDamage();
        if (damage <= Short.MAX_VALUE) return tag;
        NBTTagCompound full = tag == null ? new NBTTagCompound() : tag.copy();
        full.setInteger("PackfixesDamage", damage);
        return full;
    }
}
