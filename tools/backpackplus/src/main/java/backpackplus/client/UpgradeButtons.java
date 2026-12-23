package backpackplus.client;

import backpackplus.BigMatrixHandler;
import backpackplus.SupplyUpgradeWrapper;
import backpackplus.UpgradeSync;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.layout.Row;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.BasicExpandedTabWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.CraftingUpgradeWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.ExpandedUpgradeTabWidget;
import java.util.function.Supplier;
import net.minecraft.client.resources.I18n;

public final class UpgradeButtons {
    private UpgradeButtons() {}

    /** Same three-button block as in the pickup upgrade. */
    public static void supply(BasicExpandedTabWidget<?> tab, Row row) {
        row.height(38);
        row.width(64);
        tab.height(4 * 30 + 40);
        button(tab, 8, 28, 30, UpgradeSync.THINGS, UpgradeSync.THINGS_CLEAR, "things",
            () -> supplyOf(tab).itemCount() == 0 ? I18n.format("backpackplus.gui.things") : I18n.format("backpackplus.gui.things.n", supplyOf(tab).itemCount()));
        button(tab, 40, 28, 32, UpgradeSync.BLOCKS, UpgradeSync.BLOCKS_OFF, "blocks",
            () -> I18n.format("backpackplus.gui.blocks") + (supplyOf(tab).blocks ? "+" : ""));
        button(tab, 8, 48, 64, UpgradeSync.HAND, UpgradeSync.HAND, "hand",
            () -> I18n.format(supplyOf(tab).hand ? "backpackplus.gui.hand.on" : "backpackplus.gui.hand.off"));
    }

    private static SupplyUpgradeWrapper supplyOf(BasicExpandedTabWidget<?> tab) {
        return (SupplyUpgradeWrapper) (Object) tab.getWrapper();
    }

    public static void bigCrafting(CraftingUpgradeWidget tab) {
        java.util.function.Predicate<ButtonWidget<?>> big = b -> ((CraftingUpgradeWrapper) tab.getWrapper()).getCraftMatrix() instanceof BigMatrixHandler;
        button(tab, 30, 28, 18, UpgradeSync.FILL, UpgradeSync.FILL, "fill", () -> "+").setEnabledIf(big::test);
        button(tab, 50, 28, 18, UpgradeSync.EMPTY, UpgradeSync.EMPTY, "empty", () -> "-").setEnabledIf(big::test);
    }

    private static ButtonWidget<?> button(ExpandedUpgradeTabWidget<?> tab, int x, int y, int width, int left, int right, String name, Supplier<String> text) {
        ButtonWidget<?> button = new ButtonWidget<>();
        button.name("bp_" + name).pos(x, y).size(width, left >= UpgradeSync.FILL ? 16 : 18);
        button.overlay(IKey.dynamic(text));
        button.addTooltipLine(IKey.lang("backpackplus.gui." + name + ".tip"));
        button.onMousePressed(mouse -> {
            if (mouse != 0 && mouse != 1) {
                return false;
            }
            int slot = slotOf(tab);
            if (slot >= 0) {
                ((BackpackPanel) tab.getPanel()).getUpgradeSlotSyncHandlers()[slot].syncToServer(mouse == 0 ? left : right);
                Interactable.playButtonClickSound();
            }
            return true;
        });
        tab.child(button);
        return button;
    }

    private static int slotOf(ExpandedUpgradeTabWidget<?> tab) {
        BackpackPanel panel = (BackpackPanel) tab.getPanel();
        for (int i = 0; i < panel.getTabWidgets().size(); i++) {
            if (panel.getTabWidgets().get(i).getExpandedWidget() == tab) {
                return i;
            }
        }
        return -1;
    }
}
