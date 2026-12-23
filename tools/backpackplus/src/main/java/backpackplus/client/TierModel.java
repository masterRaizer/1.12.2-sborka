package backpackplus.client;

import backpackplus.BackpackPlus;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.common.model.IModelState;

/** The base backpack model with the clips of a new tier. */
public class TierModel implements IModel {
    private final IModel base;
    private final ResourceLocation clips;

    public TierModel(IModel base, String path) {
        this.base = base;
        this.clips = new ResourceLocation(BackpackPlus.ID, "block/" + path.replace("block/", "").replace("item/", "").replace("backpack_", "") + "_clips");
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return this.base.getDependencies();
    }

    @Override
    public Collection<ResourceLocation> getTextures() {
        List<ResourceLocation> out = new ArrayList<>(this.base.getTextures());
        out.add(this.clips);
        return out;
    }

    @Override
    public IBakedModel bake(IModelState state, VertexFormat format, Function<ResourceLocation, TextureAtlasSprite> textures) {
        return this.base.bake(state, format, rl -> textures.apply(rl.getPath().endsWith("obsidian_clips") ? this.clips : rl));
    }
}
