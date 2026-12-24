package backpackplus.client;

import backpackplus.auto.AutoClient;
import backpackplus.auto.Net;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/** The goal of the autocrafter at the right edge of the screen. */
public final class GoalHud {
    private static final int WIDTH = 130, LINES = 8;

    @SubscribeEvent
    public void leave(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(AutoClient::reset);
    }

    @SubscribeEvent
    public void draw(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        Net.Reply goal = AutoClient.goal;
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || goal == null || !goal.hud || goal.state != Net.PLAN
            || mc.gameSettings.showDebugInfo || mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat)) {
            return;
        }
        FontRenderer font = mc.fontRenderer;
        // raw materials first; when all are there, what the machines still have to make
        boolean raw = !goal.missing.isEmpty();
        List<Net.Line> list = raw ? goal.missing : goal.steps.stream().filter(line -> line.kind == Net.MACHINE).collect(Collectors.toList());
        int lines = goal.enough ? 1 : Math.min(LINES, list.size()), more = goal.enough ? 0 : list.size() - lines;
        int height = 20 + (goal.enough ? 11 : lines * 18) + (more > 0 ? 11 : 0);
        int x = event.getResolution().getScaledWidth() - WIDTH - 2, y = Math.max(2, (event.getResolution().getScaledHeight() - height) / 2);
        GlStateManager.pushMatrix();
        Gui.drawRect(x, y, x + WIDTH, y + height, 0x90000000);
        item(mc, goal.target, x + 2, y + 1);
        font.drawStringWithShadow(AutoWidget.trim(font, goal.count + " × " + goal.target.getDisplayName(), WIDTH - 24), x + 21, y + 5, 0xFFD84A);
        y += 20;
        if (goal.enough) {
            font.drawStringWithShadow(I18n.format("backpackplus.auto.enough"), x + 4, y, 0x7CFC7C);
        }
        for (int i = 0; i < lines && !goal.enough; i++, y += 18) {
            Net.Line line = list.get(i);
            if (Net.fluidOf(line.stack) == null) {
                item(mc, line.stack, x + 2, y);
            } else {
                AutoWidget.line(line.stack, x + 2, y);
            }
            String count = raw ? AutoWidget.progress(line) + " " : line.count + " × ";
            String machine = raw ? "" : " ⚙";
            font.drawStringWithShadow(count, x + 21, y + 4, 0xFF9090);
            int at = font.getStringWidth(count);
            font.drawStringWithShadow(AutoWidget.trim(font, AutoWidget.name(line.stack), WIDTH - 24 - at - font.getStringWidth(machine)) + machine, x + 21 + at, y + 4, 0xFFFFFF);
        }
        if (more > 0) {
            font.drawStringWithShadow(I18n.format("backpackplus.auto.more", more), x + 4, y, 0xC0C0C0);
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
        // the overlays drawn next expect the icon sheet
        mc.getTextureManager().bindTexture(Gui.ICONS);
    }

    private static void item(Minecraft mc, ItemStack stack, int x, int y) {
        RenderHelper.enableGUIStandardItemLighting();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
    }
}
