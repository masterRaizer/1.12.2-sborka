package chestplus.client;

import chestplus.BigLogic;
import chestplus.BigSlot;
import chestplus.ContainerBigChest;
import chestplus.TileBigChest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.input.Keyboard;

/** 12 columns, as many rows as fit on the screen (up to 9), scrolling and search. */
public class GuiBigChest extends GuiContainer {
    private static final int COLUMNS = ContainerBigChest.COLUMNS, GRID_X = 8, GRID_Y = 18, BAR_X = GRID_X + COLUMNS * 18 + 3;
    private final ContainerBigChest container;
    private final TileBigChest chest;
    private final InventoryPlayer inventory;
    private GuiTextField search;
    private String query = "";
    /** Numbers of the cells that match the search, in order. */
    private final List<Integer> found = new ArrayList<>();
    private int rows = 9, scroll;
    private boolean draggingBar;

    public GuiBigChest(InventoryPlayer inventory, TileBigChest chest) {
        super(new ContainerBigChest(inventory, chest));
        this.container = (ContainerBigChest) this.inventorySlots;
        this.chest = chest;
        this.inventory = inventory;
        this.xSize = BAR_X + 12 + 7;
    }

    @Override
    public void initGui() {
        this.rows = MathHelper.clamp((this.height - 118) / 18, 3, 9);
        this.ySize = GRID_Y + this.rows * 18 + 96;
        super.initGui();
        Keyboard.enableRepeatEvents(true);
        int y = GRID_Y + this.rows * 18 + 14, x = GRID_X + (COLUMNS - 9) * 9;
        int cells = this.chest.getSizeInventory();
        for (int i = 0; i < 36; i++) {
            Slot slot = this.container.inventorySlots.get(cells + i);
            slot.xPos = x + i % 9 * 18;
            slot.yPos = i < 27 ? y + i / 9 * 18 : y + 58;
        }
        int width = 70;
        this.search = new GuiTextField(0, this.fontRenderer, this.guiLeft + GRID_X + COLUMNS * 18 - 24 - width, this.guiTop + 5, width, 11);
        this.search.setMaxStringLength(60);
        this.search.setText(this.query);
        this.filter();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.search.updateCursorCounter();
    }

    /** Which cells match. The list stays as it is while the player takes items out of it. */
    private void filter() {
        this.query = this.search.getText();
        this.found.clear();
        boolean all = this.query.trim().isEmpty();
        for (int i = 0; i < this.chest.getSizeInventory(); i++) {
            ItemStack stack = this.chest.getStackInSlot(i);
            if (all || !stack.isEmpty() && SearchIndex.matches(stack, this.query)) {
                this.found.add(i);
            }
        }
        this.scrollTo(this.scroll);
    }

    /** The server sent new cells: show new matches too. */
    public void contentsChanged() {
        if (!this.query.trim().isEmpty()) {
            this.filter();
        }
    }

    private int maxScroll() {
        return Math.max(0, (this.found.size() + COLUMNS - 1) / COLUMNS - this.rows);
    }

    private void scrollTo(int row) {
        this.scroll = MathHelper.clamp(row, 0, this.maxScroll());
        // Hidden cells stay on the first place, the sort buttons of other mods look at the slot positions.
        for (int i = 0; i < this.chest.getSizeInventory(); i++) {
            BigSlot slot = (BigSlot) this.container.inventorySlots.get(i);
            slot.shown = false;
            slot.xPos = GRID_X;
            slot.yPos = GRID_Y;
        }
        ((BigSlot) this.container.inventorySlots.get(COLUMNS - 1)).xPos = GRID_X + (COLUMNS - 1) * 18;
        for (int k = 0; k < this.rows * COLUMNS && this.scroll * COLUMNS + k < this.found.size(); k++) {
            BigSlot slot = (BigSlot) this.container.inventorySlots.get(this.found.get(this.scroll * COLUMNS + k));
            slot.shown = true;
            slot.xPos = GRID_X + k % COLUMNS * 18;
            slot.yPos = GRID_Y + k / COLUMNS * 18;
        }
    }

    /** @return true when the wheel was over the cells and must not reach other mods */
    boolean wheel(int turn, int mouseX, int mouseY) {
        int x = mouseX - this.guiLeft, y = mouseY - this.guiTop;
        if (x < GRID_X || x >= BAR_X + 12 || y < GRID_Y || y >= GRID_Y + this.rows * 18) {
            return false;
        }
        this.scrollTo(this.scroll - Integer.signum(turn) * (isShiftKeyDown() ? this.rows : 1));
        return true;
    }

    /** @return true when the key went into the search field */
    boolean key(char typed, int code) {
        if (!this.search.isFocused() || code == Keyboard.KEY_ESCAPE) {
            return false;
        }
        if (code == Keyboard.KEY_RETURN) {
            this.search.setFocused(false);
        } else if (this.search.textboxKeyTyped(typed, code)) {
            this.scroll = 0;
            this.filter();
        }
        return true;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        this.search.mouseClicked(mouseX, mouseY, button);
        if (button == 1 && this.search.isFocused()) {
            this.search.setText("");
            this.filter();
        }
        int x = mouseX - this.guiLeft, y = mouseY - this.guiTop;
        if (button == 0 && x >= BAR_X && x < BAR_X + 12 && y >= GRID_Y && y < GRID_Y + this.rows * 18) {
            this.draggingBar = true;
            this.dragBar(mouseY);
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    private void dragBar(int mouseY) {
        float part = (mouseY - this.guiTop - GRID_Y - 7.5F) / (this.rows * 18 - 15F);
        this.scrollTo(Math.round(MathHelper.clamp(part, 0F, 1F) * this.maxScroll()));
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long time) {
        if (this.draggingBar) {
            this.dragBar(mouseY);
        } else {
            super.mouseClickMove(mouseX, mouseY, button, time);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        if (this.draggingBar) {
            this.draggingBar = false;
        } else {
            super.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    protected boolean hasClickedOutside(int mouseX, int mouseY, int left, int top) {
        return super.hasClickedOutside(mouseX, mouseY, left, top)
            && !UpgradePanel.isOver(this, mouseX - left, mouseY - top, ContainerBigChest.UPGRADE_ROWS);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        this.renderHoveredToolTip(mouseX, mouseY);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int left = this.guiLeft, top = this.guiTop;
        UpgradePanel.window(left, top, this.xSize, this.ySize);
        Gui.drawRect(left + 3, top + 3, left + this.xSize - 3, top + 4, this.chest.tier().color);
        UpgradePanel.draw(this, left, top, ContainerBigChest.UPGRADE_ROWS);
        for (int i = 0; i < this.rows * COLUMNS; i++) {
            int x = left + GRID_X + i % COLUMNS * 18, y = top + GRID_Y + i / COLUMNS * 18;
            if (this.scroll * COLUMNS + i < this.found.size()) {
                UpgradePanel.slot(x, y);
            }
        }
        for (int i = 0; i < 36; i++) {
            Slot slot = this.container.inventorySlots.get(this.chest.getSizeInventory() + i);
            UpgradePanel.slot(left + slot.xPos, top + slot.yPos);
        }
        int barTop = top + GRID_Y - 1, barHeight = this.rows * 18, max = this.maxScroll();
        Gui.drawRect(left + BAR_X, barTop, left + BAR_X + 12, barTop + barHeight, 0xFF373737);
        Gui.drawRect(left + BAR_X + 1, barTop + 1, left + BAR_X + 12, barTop + barHeight, 0xFFFFFFFF);
        Gui.drawRect(left + BAR_X + 1, barTop + 1, left + BAR_X + 11, barTop + barHeight - 1, 0xFF8B8B8B);
        int knob = barTop + 1 + (max == 0 ? 0 : (barHeight - 17) * this.scroll / max);
        Gui.drawRect(left + BAR_X + 1, knob, left + BAR_X + 11, knob + 15, 0xFF555555);
        Gui.drawRect(left + BAR_X + 1, knob, left + BAR_X + 10, knob + 14, 0xFFFFFFFF);
        Gui.drawRect(left + BAR_X + 2, knob + 1, left + BAR_X + 10, knob + 14, max == 0 ? 0xFFA0A0A0 : 0xFFC6C6C6);
        GlStateManager.color(1F, 1F, 1F, 1F);
        this.search.drawTextBox();
        if (this.search.getText().isEmpty() && !this.search.isFocused()) {
            this.fontRenderer.drawString(I18n.format("chestplus.search"), this.search.x + 3, this.search.y + 2, 0xFF8B8B8B);
        }
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        int room = this.search.x - this.guiLeft - GRID_X - 4;
        this.fontRenderer.drawString(this.fontRenderer.trimStringToWidth(this.chest.getDisplayName().getUnformattedText(), room), GRID_X, 6, 0x404040);
        this.fontRenderer.drawString(this.inventory.getDisplayName().getUnformattedText(), GRID_X + (COLUMNS - 9) * 9,
            GRID_Y + this.rows * 18 + 3, 0x404040);
    }

    BigLogic logic() {
        return this.container.cpLogic();
    }
}
