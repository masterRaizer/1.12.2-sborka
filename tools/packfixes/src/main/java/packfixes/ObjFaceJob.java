package packfixes;

import blusunrize.immersiveengineering.api.shader.ShaderCase;
import blusunrize.immersiveengineering.client.models.IOBJModelCallback;
import net.minecraft.item.ItemStack;

/**
 * What one pass over a model group needs. Everything that can be null lives here and not in local variables, see
 * SmartObjModelMixin.
 */
public final class ObjFaceJob {

    public final IOBJModelCallback<Object> callback;
    public final Object callbackObject;
    public final String group;
    public final ShaderCase shaderCase;
    public final ItemStack shader;
    public int pass;
    public ShaderCase.ShaderLayer layer;
    public float[] colour;

    @SuppressWarnings("unchecked")
    public ObjFaceJob(IOBJModelCallback<?> callback, Object callbackObject, String group, ShaderCase shaderCase, ItemStack shader) {
        this.callback = (IOBJModelCallback<Object>) callback;
        this.callbackObject = callbackObject;
        this.group = group;
        this.shaderCase = shaderCase;
        this.shader = shader;
    }
}
