package packfixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla calls a stack empty once its damage is above 65535. A Tinkers tool with more durability than that vanished
 * from the hand in the middle of digging. It also saves the damage as a short, so the rest is kept beside it.
 */
@Mixin(value = ItemStack.class, remap = false)
public abstract class HighDamageStackMixin {
    private static final String DAMAGE = "PackfixesDamage";

    @Shadow
    private int field_77994_a; // stackSize
    @Shadow
    private int field_77991_e; // itemDamage
    @Shadow
    @Final
    private Item field_151002_e; // item

    @ModifyReturnValue(method = "func_190926_b", at = @At("RETURN"))
    private boolean packfixes$wornIsNotEmpty(boolean empty) {
        return empty && (this.field_77991_e <= 65535 || this.field_77994_a <= 0 || this.field_151002_e == null
            || this.field_151002_e == Items.AIR);
    }

    @Inject(method = "func_77955_b", at = @At("RETURN"))
    private void packfixes$saveDamage(NBTTagCompound nbt, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (this.field_77991_e > Short.MAX_VALUE) {
            nbt.setInteger(DAMAGE, this.field_77991_e);
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/nbt/NBTTagCompound;)V", at = @At("RETURN"))
    private void packfixes$loadDamage(NBTTagCompound nbt, CallbackInfo ci) {
        int damage = nbt.getInteger(DAMAGE);
        // another mod may have changed Damage and left ours alone
        if (damage > Short.MAX_VALUE && (short) damage == nbt.getShort("Damage")) {
            this.field_77991_e = damage;
        }
    }
}
