package chestplus.client;

import chestplus.ChestPlus;
import chestplus.TileBigChest;
import chestplus.Tier;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.ResourceLocation;

public class BigChestRenderer extends TileEntitySpecialRenderer<TileBigChest> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[Tier.VALUES.length];
    private final ModelChest model = new ModelChest();

    static {
        for (Tier tier : Tier.VALUES) {
            TEXTURES[tier.ordinal()] = new ResourceLocation(ChestPlus.ID, "textures/model/" + tier.name + "_chest.png");
        }
    }

    @Override
    public void render(TileBigChest chest, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        boolean breaking = destroyStage >= 0;
        if (breaking) {
            this.bindTexture(DESTROY_STAGES[destroyStage]);
            GlStateManager.matrixMode(5890);
            GlStateManager.pushMatrix();
            GlStateManager.scale(4F, 4F, 1F);
            GlStateManager.translate(0.0625F, 0.0625F, 0.0625F);
            GlStateManager.matrixMode(5888);
        } else {
            this.bindTexture(TEXTURES[chest.tier().ordinal()]);
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1F, 1F, 1F, 1F);
        // The model is upside down and faces south.
        GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
        GlStateManager.rotate(-chest.facing().getHorizontalAngle(), 0F, 1F, 0F);
        GlStateManager.scale(1F, -1F, -1F);
        GlStateManager.translate(-0.5F, -0.5F, -0.5F);
        float closed = 1 - chest.lid(partialTicks);
        this.model.chestLid.rotateAngleX = -(1 - closed * closed * closed) * (float) Math.PI / 2;
        this.model.renderAll();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        if (breaking) {
            GlStateManager.matrixMode(5890);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
        }
    }
}
