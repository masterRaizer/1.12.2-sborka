package backpackplus.client;

import backpackplus.PanelState;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widget.scroll.ScrollArea;
import com.cleanroommc.modularui.widget.scroll.ScrollData;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

public final class PanelClient {
    private static final int DIM = 0xB4909090;
    private static final int FRAME = 0xFFFFD84A;

    private PanelClient() {}

    public static IWidget searchField(BackpackPanel panel, PanelState state) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        BackpackWrapper bag = panel.getBackpackWrapper$Retro_Sophisticated_Backpacks();
        int left = 8 + font.getStringWidth(bag.getDisplayName().getFormattedText()) + 6;
        TextFieldWidget field = new TextFieldWidget();
        field.name("backpack_search");
        field.value(new StringValue.Dynamic(() -> state.query, text -> search(bag, state, text)));
        field.autoUpdateOnChange(true).setMaxLength(64).hintText(I18n.format("backpackplus.gui.search"));
        // the hint must not cover the text being typed
        field.tooltipAutoUpdate(true).tooltipDynamic(tip -> {
            if (state.query.isEmpty() && !field.isFocused()) {
                tip.addLine(IKey.lang("backpackplus.gui.search.tip"));
            }
        });
        field.left(left).right(net.minecraftforge.fml.common.Loader.isModLoaded("bogosorter") ? 60 : 37).top(4).height(12);
        return field;
    }

    private static void search(BackpackWrapper bag, PanelState state, String text) {
        String query = text == null ? "" : text.trim();
        if (query.equals(state.query)) {
            return;
        }
        state.query = query;
        state.version++;
        if (query.isEmpty() || state.scroll == null) {
            return;
        }
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack stack = bag.getStackInSlot(i);
            if (!stack.isEmpty() && SearchIndex.matches(stack, query)) {
                show(state, i / 12);
                return;
            }
        }
    }

    private static void show(PanelState state, int row) {
        ScrollArea area = state.scroll.getScrollArea();
        ScrollData data = area.getScrollY();
        int top = data.getScroll();
        if (row * 18 < top || (row + 1) * 18 > top + PanelState.MAX_ROWS * 18) {
            data.scrollTo(area, row * 18);
        }
    }

    /** Found items get a frame, the rest are greyed out. */
    public static void mark(boolean match, boolean empty) {
        if (empty) {
            return;
        }
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        if (match) {
            Gui.drawRect(0, 0, 18, 1, FRAME);
            Gui.drawRect(0, 17, 18, 18, FRAME);
            Gui.drawRect(0, 1, 1, 17, FRAME);
            Gui.drawRect(17, 1, 18, 17, FRAME);
        } else {
            Gui.drawRect(1, 1, 17, 17, DIM);
        }
        GlStateManager.enableDepth();
        GlStateManager.color(1, 1, 1, 1);
    }

    public static void tabArrows(BackpackPanel panel, PanelState state) {
        if (state.tabMax <= 0) {
            return;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int x = panel.getArea().width + 9;
        if (state.tabOffset > 0) {
            font.drawStringWithShadow("▲", x, 21, 0xFFFFFF);
        }
        if (state.tabOffset < state.tabMax) {
            font.drawStringWithShadow("▼", x, (state.tabRows + 1) * 30, 0xFFFFFF);
        }
        GlStateManager.color(1, 1, 1, 1);
    }
}
