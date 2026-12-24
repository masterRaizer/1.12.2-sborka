package backpackplus.client;

import backpackplus.PanelState;
import backpackplus.auto.AutoCraftWrapper;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.upgrade.ExpandedUpgradeTabWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

/** The tab of the autocrafter: a frame with two text fields, the rest is drawn by {@link AutoWidget}. */
public final class AutoTab extends ExpandedUpgradeTabWidget<AutoCraftWrapper> {
    private static final int TOP = 28;

    private AutoTab(int slot, AutoCraftWrapper wrapper, ItemStack stack, int width, int height) {
        super(slot, wrapper, (height + 29) / 30, stack, wrapper.getSettingsLangKey(), width);
        this.name("bp_auto_tab").height(height);
        AutoWidget body = new AutoWidget(slot, width - 12, height - TOP - 6);
        body.name("bp_auto").pos(5, TOP).size(width - 12, height - TOP - 6);
        this.child(body);
        TextFieldWidget search = new TextFieldWidget();
        search.name("bp_auto_search").pos(5, TOP).size(width - 12, 12);
        search.value(new StringValue.Dynamic(() -> body.query, body::search));
        search.autoUpdateOnChange(true).setMaxLength(64).hintText(I18n.format("backpackplus.auto.search"));
        search.setEnabledIf(field -> body.choosing());
        this.child(search);
        TextFieldWidget count = new TextFieldWidget();
        count.name("bp_auto_count").pos(5 + AutoWidget.COUNT_X, TOP + AutoWidget.COUNT_Y).size(AutoWidget.COUNT_WIDTH, 12);
        count.value(new StringValue.Dynamic(() -> String.valueOf(body.count), body::count));
        count.autoUpdateOnChange(true).setMaxLength(5);
        count.setNumbers(1, backpackplus.auto.Net.MAX_COUNT);
        count.setEnabledIf(field -> !body.choosing());
        this.child(count);
    }

    /** As big as the free space beside and below the window allows. */
    public static AutoTab create(int slot, AutoCraftWrapper wrapper, ItemStack stack, int columns, int rows) {
        ScaledResolution screen = new ScaledResolution(Minecraft.getMinecraft());
        int panelWidth = 14 + columns * 18 + (rows >= PanelState.MAX_ROWS ? PanelState.BAR : 0);
        int panelHeight = 112 + rows * 18;
        int width = Math.max(108, Math.min(154, (screen.getScaledWidth() - panelWidth) / 2 - 2));
        int height = Math.max(150, Math.min(240, (screen.getScaledHeight() + panelHeight) / 2 - 36));
        return new AutoTab(slot, wrapper, stack, width, height);
    }
}
