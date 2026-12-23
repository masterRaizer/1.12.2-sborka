package backpackplus.mixin;

import backpackplus.BackpackPlus;
import backpackplus.client.TierModel;
import com.cleanroommc.retrosophisticatedbackpacks.client.BackpackDynamicModel;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The base loader knows only its own five tiers. */
@Mixin(value = BackpackDynamicModel.Loader.class, remap = false)
public abstract class ModelLoaderMixin {
    @Inject(method = "loadModel", at = @At("HEAD"), cancellable = true)
    private void bp$tiers(ResourceLocation location, CallbackInfoReturnable<IModel> cir) {
        if (location.getNamespace().equals(BackpackPlus.ID)) {
            IModel base = ((BackpackDynamicModel.Loader) (Object) this)
                .loadModel(new ResourceLocation("retro_sophisticated_backpacks", "backpack_obsidian"));
            cir.setReturnValue(new TierModel(base, location.getPath()));
        }
    }
}
