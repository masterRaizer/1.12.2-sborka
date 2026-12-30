package packfixes.mixin;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.LogFixes;
import packfixes.ModelSkipped;

import java.util.Set;

/**
 * VintageFix loads item models on demand and looks for "tools/hammer.tcon#inventory" first as it is and then as
 * "item/tools/hammer.tcon". The first file never exists, and Tinkers writes "Could not load multimodel" before the second,
 * successful try. Go straight to the second one; if that fails too, everything is reported as before.
 */
@Mixin(targets = "org.embeddedt.vintagefix.dynamicresources.model.DynamicModelProvider", remap = false)
public abstract class TinkersModelPathMixin {

    @Shadow
    private IModel loadModel(ResourceLocation location, Set<ResourceLocation> loadStack) throws ModelLoaderRegistry.LoaderException {
        throw new AssertionError();
    }

    @Redirect(method = "loadModelFromBlockstateOrInventory", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lorg/embeddedt/vintagefix/dynamicresources/model/DynamicModelProvider;loadModel("
                    + "Lnet/minecraft/util/ResourceLocation;Ljava/util/Set;)Lnet/minecraftforge/client/model/IModel;"))
    private IModel packfixes$itemModelFirst(@Coerce Object self, ResourceLocation location, Set<ResourceLocation> loadStack)
            throws ModelLoaderRegistry.LoaderException {
        if (LogFixes.tinkersModelPath && location instanceof ModelResourceLocation) {
            String path = location.getPath();
            if ((path.endsWith(".tcon") || path.endsWith(".tmat") || path.endsWith(".conarm"))
                    && !path.startsWith("models/")) throw new ModelSkipped(location.toString());
        }
        return loadModel(location, loadStack);
    }
}
