package chestplus.client;

import chestplus.ChestPlus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/** Item count in the lower right corner of a cell in small letters. */
public final class SmallCount {
    private SmallCount() {}

    public static void draw(FontRenderer font, int count, int x, int y) {
        String text = ChestPlus.shortCount(count);
        int pixels = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        // Whole screen pixels per letter pixel, so that the letters stay sharp.
        float scale = pixels == 1 ? 1F : (float) (pixels * 2 / 3) / pixels;
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 17 - font.getStringWidth(text) * scale, y + 17 - 8 * scale, 0F);
        GlStateManager.scale(scale, scale, 1F);
        font.drawStringWithShadow(text, 0F, 0F, 0xFFFFFF);
        GlStateManager.popMatrix();
        GlStateManager.enableLighting();
        GlStateManager.enableDepth();
        GlStateManager.enableBlend();
    }
}
