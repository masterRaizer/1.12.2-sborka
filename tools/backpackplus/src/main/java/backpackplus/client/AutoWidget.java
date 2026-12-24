package backpackplus.client;

import backpackplus.auto.AutoClient;
import backpackplus.auto.Net;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

/** Body of the autocrafter tab: the list of items to choose from, or the chosen item with its plan. */
final class AutoWidget extends Widget<AutoWidget> implements Interactable {
    static final int COUNT_X = 14, COUNT_Y = 20, COUNT_WIDTH = 40;
    private static final int TEXT = 0xFF404040, GOOD = 0xFF1E7A1E, BAD = 0xFFB02020, HINT = 0xFF6A6A6A;
    private static final int CELL = 18, ROW = 20, ASK_DELAY = 5;

    /** Something under the mouse; the last drawn frame decides. */
    private static final class Hit {
        final int x, y, w, h;
        final IntConsumer press;
        final Consumer<RichTooltip> tip;

        Hit(int x, int y, int w, int h, IntConsumer press, Consumer<RichTooltip> tip) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.press = press;
            this.tip = tip;
        }
    }

    /** A line of the plan: a heading or an item. */
    private static final class Row {
        final String text;
        final int color;
        final Net.Line line;

        Row(String text, int color, Net.Line line) {
            this.text = text;
            this.color = color;
            this.line = line;
        }
    }

    String query = "";
    int count = 1;
    private final int slot, width, height;
    private final CraftList list = new CraftList();
    private ItemStack picked = ItemStack.EMPTY;
    private int choice = -1, scroll, maxScroll, askIn, seen = -1;
    private boolean opened, waiting, leftGoal;
    private List<Hit> hits = new ArrayList<>();
    private List<Row> rows = new ArrayList<>();

    AutoWidget(int slot, int width, int height) {
        this.slot = slot;
        this.width = width;
        this.height = height;
        this.list.search("");
        this.tooltipAutoUpdate(true);
        this.tooltipDynamic(tip -> {
            Hit hit = this.under();
            if (hit != null && hit.tip != null) {
                hit.tip.accept(tip);
            }
        });
    }

    boolean choosing() {
        return this.picked.isEmpty();
    }

    void search(String text) {
        this.query = text == null ? "" : text;
        this.list.search(this.query);
        this.scroll = 0;
    }

    void count(String text) {
        try {
            this.setCount(Integer.parseInt(text.trim()));
        } catch (NumberFormatException e) {
            // half-typed
        }
    }

    private void setCount(int value) {
        int now = Math.max(1, Math.min(Net.MAX_COUNT, value));
        if (now != this.count) {
            this.count = now;
            this.waiting = true;
            this.askIn = ASK_DELAY;
        }
    }

    private void pick(ItemStack stack) {
        this.picked = stack;
        this.count = 1;
        this.choice = -1;
        this.scroll = 0;
        this.ask(Net.VIEW);
    }

    private void ask(int action) {
        this.waiting = action != Net.HUD;
        this.askIn = 0;
        Net.ask(this.slot, action, this.picked, this.count, this.choice);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!this.opened) {
            this.opened = true;
            this.seen = AutoClient.version;
            Net.ask(this.slot, Net.VIEW, ItemStack.EMPTY, 1, -1);
        }
        if (this.choosing()) {
            this.list.work();
        }
        if (this.askIn > 0 && --this.askIn == 0) {
            this.ask(Net.VIEW);
        }
        if (this.seen != AutoClient.version) {
            this.seen = AutoClient.version;
            Net.Reply reply = AutoClient.view;
            if (reply.slot != this.slot) {
                return;
            }
            if (this.choosing() && reply.goal && !this.leftGoal) {
                this.picked = reply.target;
                this.count = reply.count;
                this.choice = -1;
            }
            if (this.isMine(reply)) {
                this.waiting = this.askIn > 0;
                this.rows = rows(reply);
            }
        }
    }

    private boolean isMine(Net.Reply reply) {
        return reply.slot == this.slot && reply.count == this.count && Net.same(reply.target, this.picked);
    }

    private static List<Row> rows(Net.Reply reply) {
        List<Row> out = new ArrayList<>();
        section(out, reply.missing, "backpackplus.auto.missing", BAD);
        section(out, reply.steps, "backpackplus.auto.steps", TEXT);
        section(out, reply.fuel, "backpackplus.auto.fuel", TEXT);
        return out;
    }

    private static void section(List<Row> out, List<Net.Line> lines, String title, int color) {
        if (!lines.isEmpty()) {
            out.add(new Row(I18n.format(title), color, null));
            for (Net.Line line : lines) {
                out.add(new Row(null, TEXT, line));
            }
        }
    }

    // ---- input

    private Hit under() {
        int x = this.getContext().getAbsMouseX() - this.getArea().x, y = this.getContext().getAbsMouseY() - this.getArea().y;
        for (Hit hit : this.hits) {
            if (x >= hit.x && x < hit.x + hit.w && y >= hit.y && y < hit.y + hit.h) {
                return hit;
            }
        }
        return null;
    }

    @Override
    public Result onMousePressed(int button) {
        Hit hit = this.under();
        if (hit != null && hit.press != null && (button == 0 || button == 1)) {
            Interactable.playButtonClickSound();
            hit.press.accept(button);
        }
        return Result.SUCCESS;
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll + (direction.isUp() ? -1 : 1)));
        return true;
    }

    // ---- drawing

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        List<Hit> now = new ArrayList<>();
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        if (this.choosing()) {
            this.drawList(font, now);
        } else {
            this.drawPlan(font, now);
        }
        this.hits = now;
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
    }

    private static void frame(int x, int y, int w, int h, int fill) {
        Gui.drawRect(x, y, x + w, y + h, 0xFF373737);
        Gui.drawRect(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        Gui.drawRect(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static void item(ItemStack stack, int x, int y) {
        GlStateManager.color(1, 1, 1, 1);
        GuiDraw.drawItem(stack, x, y, 16, 16, 100);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
    }

    static String name(ItemStack stack) {
        Fluid fluid = Net.fluidOf(stack);
        return fluid == null ? stack.getDisplayName() : fluid.getLocalizedName(new FluidStack(fluid, Fluid.BUCKET_VOLUME));
    }

    /** An item or a fluid of a list. */
    static void line(ItemStack stack, int x, int y) {
        Fluid fluid = Net.fluidOf(stack);
        if (fluid == null) {
            item(stack, x, y);
        } else {
            GlStateManager.color(1, 1, 1, 1);
            GuiDraw.drawFluidTexture(new FluidStack(fluid, Fluid.BUCKET_VOLUME), x, y, 16, 16, 0);
        }
    }

    private static String amount(Net.Line line) {
        return Net.fluidOf(line.stack) == null ? "× " + line.count : buckets(line.count) + " " + I18n.format("backpackplus.auto.buckets");
    }

    /** How many are there and how many are needed. */
    static String progress(Net.Line line) {
        long need = line.have + line.count;
        return Net.fluidOf(line.stack) == null ? line.have + " / " + need : buckets(line.have) + " / " + buckets(need) + " " + I18n.format("backpackplus.auto.buckets");
    }

    private static String buckets(long amount) {
        return new DecimalFormat("0.##").format(amount / 1000.0);
    }

    private boolean over(int x, int y, int w, int h) {
        int mx = this.getContext().getAbsMouseX() - this.getArea().x, my = this.getContext().getAbsMouseY() - this.getArea().y;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void button(FontRenderer font, List<Hit> out, int x, int y, int w, String text, boolean active, String tip, IntConsumer press) {
        boolean hover = active && this.over(x, y, w, 14);
        Gui.drawRect(x, y, x + w, y + 14, 0xFF000000);
        Gui.drawRect(x + 1, y + 1, x + w - 1, y + 13, active ? hover ? 0xFF7C8CC8 : 0xFF6E6E6E : 0xFF4A4A4A);
        String shown = trim(font, text, w - 2);
        font.drawStringWithShadow(shown, x + (w - font.getStringWidth(shown)) / 2F, y + 3, active ? 0xFFFFFF : 0xA0A0A0);
        out.add(new Hit(x, y, w, 14, active ? press : null, t -> t.addLine(IKey.str(I18n.format(tip)))));
    }

    static String trim(FontRenderer font, String text, int width) {
        return font.getStringWidth(text) <= width ? text : font.trimStringToWidth(text, Math.max(1, width - font.getStringWidth("…"))) + "…";
    }

    private void bar(int x, int y, int h, int visible, int total) {
        this.maxScroll = Math.max(0, total - visible);
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll));
        if (this.maxScroll > 0) {
            int size = Math.max(8, h * visible / total);
            int at = (h - size) * this.scroll / this.maxScroll;
            Gui.drawRect(x, y, x + 4, y + h, 0xFF8B8B8B);
            Gui.drawRect(x, y + at, x + 4, y + at + size, 0xFFE0E0E0);
        }
    }

    private void drawList(FontRenderer font, List<Hit> out) {
        List<ItemStack> found = this.list.shown();
        int columns = (this.width - 5) / CELL, top = 15, lines = (this.height - top) / CELL;
        this.bar(columns * CELL + 1, top, lines * CELL, lines, (found.size() + columns - 1) / columns);
        for (int i = 0; i < lines * columns; i++) {
            int x = i % columns * CELL, y = top + i / columns * CELL, index = this.scroll * columns + i;
            boolean there = index < found.size();
            if (!there && !found.isEmpty()) {
                continue;
            }
            if (there) {
                ItemStack stack = found.get(index);
                frame(x, y, CELL, CELL, this.over(x, y, CELL, CELL) ? 0xFFC6D0F0 : 0xFF8B8B8B);
                item(stack, x + 1, y + 1);
                out.add(new Hit(x, y, CELL, CELL, button -> this.pick(stack), tip -> tip.addFromItem(stack)));
            }
        }
        if (found.isEmpty()) {
            font.drawSplitString(I18n.format(this.list.busy() ? "backpackplus.auto.searching" : "backpackplus.auto.nothing"), 2, top + 4, this.width - 4, HINT);
        }
    }

    private void drawPlan(FontRenderer font, List<Hit> out) {
        Net.Reply reply = AutoClient.view;
        boolean mine = this.isMine(reply), planned = mine && reply.state == Net.PLAN;
        ItemStack target = this.picked;
        int w = this.width;
        // the item, a click goes back to the list
        this.button(font, out, 0, 1, 12, "◂", true, "backpackplus.auto.back.tip", button -> {
            this.picked = ItemStack.EMPTY;
            this.leftGoal = true;
            this.scroll = 0;
            this.askIn = 0;
            Net.ask(this.slot, Net.VIEW, ItemStack.EMPTY, 1, -1);
        });
        item(target, 14, 0);
        font.drawString(trim(font, target.getDisplayName(), w - 34), 33, 4, TEXT);
        out.add(new Hit(14, 0, w - 14, 17, null, tip -> tip.addFromItem(target)));
        // amount; the field itself is a separate widget
        int step = Interactable.hasShiftDown() ? 64 : 1;
        this.button(font, out, 0, COUNT_Y - 1, 12, "-", this.count > 1, "backpackplus.auto.count.tip", button -> this.setCount(this.count - step));
        this.button(font, out, COUNT_X + COUNT_WIDTH + 2, COUNT_Y - 1, 12, "+", this.count < Net.MAX_COUNT, "backpackplus.auto.count.tip",
            button -> this.setCount(this.count == 1 && step > 1 ? step : this.count + step));
        int y = COUNT_Y + 16;
        if (planned && reply.recipes > 0) {
            int x = 0;
            if (reply.recipes > 1) {
                int total = reply.recipes, at = reply.recipe;
                this.button(font, out, 0, y + 1, 10, "◂", true, "backpackplus.auto.recipe.tip", button -> this.recipe(button, at + total - 1, total));
                String text = at + 1 + "/" + total;
                font.drawString(text, 12, y + 4, TEXT);
                x = 14 + font.getStringWidth(text);
                this.button(font, out, x, y + 1, 10, "▸", true, "backpackplus.auto.recipe.tip", button -> this.recipe(button, at + 1, total));
                x += 12;
            }
            for (Net.Line part : reply.parts) {
                if (x + 16 > w) {
                    break;
                }
                item(part.stack, x, y);
                if (part.count > 1) {
                    GlStateManager.disableDepth();
                    String n = String.valueOf(part.count);
                    font.drawStringWithShadow(n, x + 17 - font.getStringWidth(n), y + 9, 0xFFFFFF);
                }
                out.add(new Hit(x, y, 16, 16, null, tip -> tip.addFromItem(part.stack)));
                x += 17;
            }
        }
        y += 18;
        String status;
        int color = HINT;
        if (mine && reply.state == Net.READING) {
            status = I18n.format("backpackplus.auto.reading", reply.percent);
        } else if (!mine || this.waiting) {
            status = I18n.format("backpackplus.auto.counting");
        } else if (reply.state == Net.FAILED || reply.recipes == 0) {
            status = I18n.format("backpackplus.auto.failed");
            color = BAD;
        } else if (reply.result != Net.NO_RESULT) {
            status = I18n.format("backpackplus.auto.result." + reply.result);
            color = reply.result == Net.DONE ? GOOD : BAD;
        } else {
            status = I18n.format(reply.enough ? "backpackplus.auto.enough" : reply.missing.isEmpty() ? "backpackplus.auto.machines" : reply.rough ? "backpackplus.auto.rough" : "backpackplus.auto.short");
            color = reply.enough ? GOOD : BAD;
        }
        font.drawString(trim(font, status, w), 0, y, color);
        String full = status;
        out.add(new Hit(0, y, w, 9, null, tip -> tip.addLine(IKey.str(full))));
        y += 11;
        int bottom = this.height - 16;
        if (planned) {
            this.drawRows(font, out, y, bottom - 2);
        }
        boolean goal = mine && reply.goal, ready = planned && !this.waiting;
        int goalWidth = Math.min(44, (w - 26) / 2), craftWidth = w - 26 - goalWidth;
        this.button(font, out, 0, bottom, craftWidth, I18n.format("backpackplus.auto.craft"), ready && reply.enough, "backpackplus.auto.craft.tip",
            button -> this.ask(Net.CRAFT));
        this.button(font, out, craftWidth + 2, bottom, goalWidth, I18n.format(goal ? "backpackplus.auto.goal.off" : "backpackplus.auto.goal"), ready,
            goal ? "backpackplus.auto.goal.off.tip" : "backpackplus.auto.goal.tip", button -> this.toggleGoal(goal));
        boolean hud = AutoClient.view.hud;
        this.button(font, out, w - 22, bottom, 22, I18n.format(hud ? "backpackplus.auto.hud.on" : "backpackplus.auto.hud.off"), true,
            hud ? "backpackplus.auto.hud.on.tip" : "backpackplus.auto.hud.off.tip", button -> this.ask(Net.HUD));
    }

    private void toggleGoal(boolean goal) {
        if (goal) {
            this.ask(Net.CLEAR);
            // the item stays chosen
            this.ask(Net.VIEW);
        } else {
            this.ask(Net.GOAL);
        }
    }

    /** Right click returns to the automatic choice. */
    private void recipe(int button, int next, int total) {
        this.choice = button == 1 ? -1 : next % total;
        this.scroll = 0;
        this.ask(Net.VIEW);
    }

    private void drawRows(FontRenderer font, List<Hit> out, int top, int bottom) {
        int visible = Math.max(1, (bottom - top) / ROW), w = this.width - 5;
        this.bar(this.width - 4, top, bottom - top, visible, this.rows.size());
        int y = top;
        for (int i = this.scroll; i < this.rows.size() && y + ROW <= bottom; i++) {
            Row row = this.rows.get(i);
            if (row.line == null) {
                font.drawString(trim(font, row.text, w), 0, y + 8, row.color);
                y += ROW;
                continue;
            }
            Net.Line line = row.line;
            boolean missing = i <= AutoClient.view.missing.size() && !AutoClient.view.missing.isEmpty();
            String machine = missing || line.kind == Net.MACHINE ? MachineHint.of(line.stack) : "";
            Gui.drawRect(0, y, w, y + ROW - 1, 0x30000000);
            line(line.stack, 1, y + 1);
            font.drawString(trim(font, name(line.stack), w - 20), 19, y + 1, TEXT);
            String note = missing ? progress(line) : line.kind == Net.TABLE ? amount(line) : amount(line) + ", "
                + (machine.isEmpty() ? I18n.format(line.kind == Net.MACHINE ? "backpackplus.auto.machine" : "backpackplus.auto.smelt") : machine);
            font.drawString(trim(font, note, w - 20), 19, y + 10, missing ? BAD : HINT);
            out.add(new Hit(0, y, w, ROW - 1, null, tip -> {
                if (Net.fluidOf(line.stack) == null) {
                    tip.addFromItem(line.stack);
                } else {
                    tip.addLine(IKey.str(name(line.stack)));
                }
                if (!machine.isEmpty()) {
                    tip.addLine(IKey.str(I18n.format("backpackplus.auto.machine.tip", machine)));
                }
            }));
            y += ROW;
        }
    }
}
