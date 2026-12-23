package chestplus.client;

import chestplus.BigLogic;
import chestplus.IBigContainer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;

/** Upgrade places at the left side of a chest window. */
public final class UpgradePanel {
    private UpgradePanel() {}

    private static int count(GuiContainer gui) {
        BigLogic logic = gui.inventorySlots instanceof IBigContainer ? ((IBigContainer) gui.inventorySlots).cpLogic() : null;
        return logic == null ? 0 : logic.store.cpUpgrades().getSizeInventory();
    }

    /** x, y, width, height relative to the window; null without upgrades */
    public static int[] area(GuiContainer gui, int rows) {
        int n = count(gui);
        if (n == 0) {
            return null;
        }
        int w = BigLogic.upgradeColumns(n, rows) * 18 + 12;
        return new int[] {-w + 1, 1, w, Math.min(n, rows) * 18 + 12};
    }

    public static boolean isOver(GuiContainer gui, int x, int y, int rows) {
        int[] a = area(gui, rows);
        return a != null && x >= a[0] && y >= a[1] && x < a[0] + a[2] && y < a[1] + a[3];
    }

    public static void draw(GuiContainer gui, int left, int top, int rows) {
        int[] a = area(gui, rows);
        if (a == null) {
            return;
        }
        window(left + a[0], top + a[1], a[2], a[3]);
        int n = count(gui);
        for (int i = 0; i < n; i++) {
            int[] at = BigLogic.upgradePos(i, n, rows);
            slot(left + at[0], top + at[1]);
        }
    }

    /** Raised light grey plate. */
    static void window(int x, int y, int w, int h) {
        Gui.drawRect(x + 1, y, x + w - 1, y + h, 0xFF000000);
        Gui.drawRect(x, y + 1, x + w, y + h - 1, 0xFF000000);
        Gui.drawRect(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        Gui.drawRect(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        Gui.drawRect(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    static void slot(int x, int y) {
        Gui.drawRect(x - 1, y - 1, x + 16, y + 16, 0xFF373737);
        Gui.drawRect(x, y, x + 17, y + 17, 0xFFFFFFFF);
        Gui.drawRect(x, y, x + 16, y + 16, 0xFF8B8B8B);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
