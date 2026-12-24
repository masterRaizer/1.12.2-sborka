package packfixes.mixin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.LoaderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Stalls;
import slimeknights.tconstruct.library.TinkerRegistry;
import slimeknights.tconstruct.library.smeltery.MeltingRecipe;

/**
 * The smeltery asks for the melting recipe of an item by walking through all of them, more than once per item. Remember the
 * answer for plain single items (no NBT) once the game is loaded and the recipes no longer change.
 */
@Mixin(value = TinkerRegistry.class, remap = false)
public abstract class TinkersMeltingMixin {
    @Shadow private static List<MeltingRecipe> meltingRegistry;
    @Unique private static final Map<Long, MeltingRecipe> packfixes$known = new HashMap<>();
    @Unique private static int packfixes$size;

    @Unique
    private static boolean packfixes$plain(ItemStack stack) {
        return Stalls.meltingCache && stack != null && !stack.isEmpty() && stack.getCount() == 1 && !stack.hasTagCompound()
                && Loader.instance().hasReachedState(LoaderState.AVAILABLE);
    }

    @Unique
    private static Long packfixes$key(ItemStack stack) {
        return (long) net.minecraft.item.Item.getIdFromItem(stack.getItem()) << 32 | stack.getItemDamage() & 0xFFFFFFFFL;
    }

    @Inject(method = "getMelting", at = @At("HEAD"), cancellable = true)
    private static void packfixes$known(ItemStack stack, CallbackInfoReturnable<MeltingRecipe> cir) {
        if (!packfixes$plain(stack)) return;
        synchronized (packfixes$known) {
            if (packfixes$size != meltingRegistry.size()) {
                packfixes$known.clear();
                packfixes$size = meltingRegistry.size();
            }
            Long key = packfixes$key(stack);
            MeltingRecipe recipe = packfixes$known.get(key);
            if (recipe != null || packfixes$known.containsKey(key)) cir.setReturnValue(recipe);
        }
    }

    @Inject(method = "getMelting", at = @At("RETURN"))
    private static void packfixes$remember(ItemStack stack, CallbackInfoReturnable<MeltingRecipe> cir) {
        if (!packfixes$plain(stack)) return;
        synchronized (packfixes$known) {
            packfixes$known.put(packfixes$key(stack), cir.getReturnValue());
        }
    }
}
