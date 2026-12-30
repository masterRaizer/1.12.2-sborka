package packfixes.mixin;

import blusunrize.immersiveengineering.api.shader.ShaderCase;
import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.client.models.IESmartObjModel;
import blusunrize.immersiveengineering.client.models.IOBJModelCallback;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.obj.OBJModel;
import net.minecraftforge.client.model.pipeline.IVertexConsumer;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.common.model.TRSRTransformation;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import packfixes.ObjFaceJob;

/**
 * Crash of Java itself (EXCEPTION_ACCESS_VIOLATION, compiled code of IESmartObjModel.addQuadsForGroup, 30.12.2026). The
 * original is one method of 1239 bytes with four nested loops and several locals that are null for an ordinary block. Java
 * replaced it in the middle of a loop with compiled code that read one of these nulls without a check. Here is the same work
 * in small methods: the loops only hold locals that are never null, so there is nothing of that kind to compile wrong.
 */
@Mixin(value = IESmartObjModel.class, remap = false)
public abstract class SmartObjModelMixin extends OBJModel.OBJBakedModel {

    @Shadow ItemStack tempStack;
    @Shadow IBlockState tempState;
    @Shadow Map<String, String> texReplace;

    private SmartObjModelMixin(OBJModel outer) {
        outer.super(outer, null, null, null);
    }

    @Shadow abstract VertexFormat getFormat();

    @Shadow protected abstract void putVertexData(IVertexConsumer builder, OBJModel.Vertex v, OBJModel.Normal faceNormal,
            OBJModel.TextureCoordinate texCoord, TextureAtlasSprite sprite, float[] colour);

    /**
     * @author packfixes
     * @reason see the class comment, the result is the same
     */
    @Overwrite
    public <T> List<Pair<BakedQuad, ShaderCase.ShaderLayer>> addQuadsForGroup(IOBJModelCallback<T> callback, T callbackObject,
            String groupName, ShaderCase sCase, ItemStack shader) {
        ObjFaceJob job = new ObjFaceJob(callback, callbackObject, groupName, sCase, shader);
        List<OBJModel.Face> faces = packfixes$faces(job);
        List<Pair<BakedQuad, ShaderCase.ShaderLayer>> quads = new ArrayList<>(faces.size());
        int passes = sCase == null ? 1 : sCase.getLayers().length;
        for (int pass = 0; pass < passes; pass++) {
            if (packfixes$startPass(job, pass)) packfixes$addFaces(job, faces, quads);
        }
        return quads;
    }

    private List<OBJModel.Face> packfixes$faces(ObjFaceJob job) {
        OBJModel.Group group = this.getModel().getMatLib().getGroups().get(job.group);
        List<OBJModel.Face> faces = new ArrayList<>();
        Optional<TRSRTransformation> transform = Optional.empty();
        boolean visible = true;
        if (this.getState() instanceof OBJModel.OBJState) {
            OBJModel.OBJState state = (OBJModel.OBJState) this.getState();
            if (state.parent != null) transform = state.parent.apply(Optional.empty());
            if (job.callback != null) transform = job.callback.applyTransformations(job.callbackObject, job.group, transform);
            visible = state.getGroupsWithVisibility(true).contains(job.group);
        } else {
            transform = this.getState().apply(Optional.empty());
            if (job.callback != null) transform = job.callback.applyTransformations(job.callbackObject, job.group, transform);
        }
        if (visible) faces.addAll(group.applyTransform(transform));
        return faces;
    }

    /** False if the group is not drawn in this pass. */
    private boolean packfixes$startPass(ObjFaceJob job, int pass) {
        ShaderCase shaderCase = job.shaderCase;
        job.pass = pass;
        job.layer = shaderCase == null ? null : shaderCase.getLayers()[pass];
        if (job.callback != null && !job.callback.shouldRenderGroup(job.callbackObject, job.group)) return false;
        if (shaderCase != null && !shaderCase.renderModelPartForPass(job.shader, this.tempStack, job.group, pass)) return false;
        int argb = -1;
        if (shaderCase != null) argb = shaderCase.getARGBColourModifier(job.shader, this.tempStack, job.group, pass);
        else if (job.callback != null) argb = job.callback.getRenderColour(job.callbackObject, job.group);
        job.colour = new float[]{(argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >> 24 & 255) / 255f};
        return true;
    }

    private void packfixes$addFaces(ObjFaceJob job, List<OBJModel.Face> faces, List<Pair<BakedQuad, ShaderCase.ShaderLayer>> quads) {
        for (int i = 0; i < faces.size(); i++) packfixes$addFace(job, faces.get(i), quads);
    }

    private void packfixes$addFace(ObjFaceJob job, OBJModel.Face face, List<Pair<BakedQuad, ShaderCase.ShaderLayer>> quads) {
        TextureAtlasSprite sprite = packfixes$sprite(job, face);
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(this.getFormat());
        OBJModel.Normal normal = face.getNormal();
        builder.setQuadOrientation(EnumFacing.getFacingFromVector(normal.x, normal.y, normal.z));
        builder.setTexture(sprite);
        builder.setQuadTint(job.pass);
        OBJModel.TextureCoordinate[] uvs = new OBJModel.TextureCoordinate[4];
        for (int i = 0; i < 4; i++) {
            uvs[i] = packfixes$uv(face.getVertices()[i], i);
            if (job.layer != null && !packfixes$fitLayer(job.layer, uvs[i])) return;
        }
        for (int i = 0; i < 4; i++) this.putVertexData(builder, face.getVertices()[i], normal, uvs[i], sprite, job.colour);
        quads.add(new ImmutablePair<>(builder.build(), job.layer != null && job.layer.isDynamicLayer() ? job.layer : null));
    }

    private static OBJModel.TextureCoordinate packfixes$uv(OBJModel.Vertex vertex, int corner) {
        if (!vertex.hasTextureCoordinate()) return OBJModel.TextureCoordinate.getDefaultUVs()[corner];
        OBJModel.TextureCoordinate uv = vertex.getTextureCoordinate();
        return new OBJModel.TextureCoordinate(uv.u, 1 - uv.v, uv.w);
    }

    /** False if the corner is outside of the part of the texture that the shader layer covers. */
    private static boolean packfixes$fitLayer(ShaderCase.ShaderLayer layer, OBJModel.TextureCoordinate uv) {
        double[] tex = layer.getTextureBounds();
        if (tex != null) {
            if (tex[0] > uv.u || uv.u > tex[2] || tex[1] > uv.v || uv.v > tex[3]) return false;
            double dU = tex[2] - tex[0];
            double dV = tex[3] - tex[1];
            uv.u = (float) ((uv.u - tex[0]) / dU);
            uv.v = (float) ((uv.v - tex[1]) / dV);
        }
        double[] cut = layer.getCutoutBounds();
        if (cut != null) {
            double dU = cut[2] - cut[0];
            double dV = cut[3] - cut[1];
            uv.u = (float) (cut[0] + dU * uv.u);
            uv.v = (float) (cut[1] + dV * uv.v);
        }
        return true;
    }

    private TextureAtlasSprite packfixes$sprite(ObjFaceJob job, OBJModel.Face face) {
        String material = face.getMaterialName();
        OBJModel.MaterialLibrary library = this.getModel().getMatLib();
        if (library.getMaterial(material).isWhite() && !"null".equals(material)) {
            packfixes$whiteVertices(library, face.getVertices());
            return ModelLoader.White.INSTANCE;
        }
        TextureAtlasSprite sprite = null;
        if (job.shaderCase != null) {
            ResourceLocation replacement = job.shaderCase.getReplacementSprite(job.shader, this.tempStack, job.group, job.pass);
            if (replacement != null) sprite = ClientUtils.getSprite(replacement);
        }
        if (sprite == null && job.callback != null) sprite = job.callback.getTextureReplacement(job.callbackObject, material);
        if (sprite == null && this.tempState != null && this.texReplace != null) {
            String replacement = this.texReplace.get(job.group);
            if (replacement != null) sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(replacement);
        }
        if (sprite == null && !"null".equals(material)) {
            sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                    .getAtlasSprite(library.getMaterial(material).getTexture().getTextureLocation().toString());
        }
        return sprite != null ? sprite : Minecraft.getMinecraft().getTextureMapBlocks().getMissingSprite();
    }

    private static void packfixes$whiteVertices(OBJModel.MaterialLibrary library, OBJModel.Vertex[] vertices) {
        for (OBJModel.Vertex vertex : vertices) {
            OBJModel.Material material = library.getMaterial(vertex.getMaterial().getName());
            if (!vertex.getMaterial().equals(material)) vertex.setMaterial(material);
        }
    }
}
