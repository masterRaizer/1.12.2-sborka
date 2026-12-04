package packfixes.mixin;

import net.minecraft.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.PerfFixes;

/**
 * RadEnchants EnchantmentRE.getName() builds "enchantment.radenchants:<name>" with String.format on every call, and
 * RadEnchants calls it for every enchanted item of every living entity on every tick (client and server).
 * The text is the same every time, so it is built once per name.
 */
@Mixin(targets = "com.vanyabaou.radenchants.Enchantments.EnchantmentRE", remap = false)
public abstract class RadEnchantsNameMixin extends Enchantment {

    @Unique
    private String packfixes$nameKey;
    @Unique
    private String packfixes$nameText;

    protected RadEnchantsNameMixin() {
        super(null, null, null);
    }

    @Inject(method = "func_77320_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void packfixes$cachedName(CallbackInfoReturnable<String> cir) {
        if (!PerfFixes.radEnchantsNameCache) return;
        String n = this.name;
        if (packfixes$nameText == null || n != packfixes$nameKey) {
            packfixes$nameKey = n;
            packfixes$nameText = "enchantment.radenchants:" + n;
            PerfFixes.working("radEnchantsNameCache"); // == String.format("enchantment.%s:%s", "radenchants", n)
        }
        cir.setReturnValue(packfixes$nameText);
    }
}
