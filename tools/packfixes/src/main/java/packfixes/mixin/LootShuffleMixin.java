package packfixes.mixin;

import net.minecraft.item.ItemStack;
import net.minecraft.world.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.LootFix;
import packfixes.PerfFixes;

import java.util.List;
import java.util.Random;

/** Loot chests no longer lose items ("Tried to over-fill a container"), see {@link LootFix}. */
@Mixin(LootTable.class)
public abstract class LootShuffleMixin {

    @Inject(method = "shuffleItems", at = @At("HEAD"), cancellable = true)
    private void packfixes$shuffle(List<ItemStack> stacks, int freeSlots, Random rand, CallbackInfo ci) {
        if (!LootFix.enabled) return;
        PerfFixes.working("lootNoOverfill");
        LootFix.shuffle(stacks, freeSlots, rand);
        ci.cancel();
    }
}
