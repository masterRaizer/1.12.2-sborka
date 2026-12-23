package chestplus.client;

import chestplus.BigLogic;
import chestplus.BigSlot;
import chestplus.IBigContainer;
import chestplus.ItemBigChest;
import chestplus.Packing;
import chestplus.Tier;
import chestplus.UpgradeSlot;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class ClientEvents {
    /** Before the wheel handling of the sorter, which would move items instead. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (e.getGui() instanceof GuiBigChest && Mouse.getEventDWheel() != 0) {
            GuiBigChest gui = (GuiBigChest) e.getGui();
            int x = Mouse.getEventX() * gui.width / gui.mc.displayWidth;
            int y = gui.height - Mouse.getEventY() * gui.height / gui.mc.displayHeight - 1;
            if (gui.wheel(Mouse.getEventDWheel(), x, y)) {
                e.setCanceled(true);
            }
        }
    }

    /** While typing no other mod may take letters as hotkeys. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onKey(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if (e.getGui() instanceof GuiBigChest && (Keyboard.getEventKeyState() || Keyboard.getEventKey() == 0 && Keyboard.getEventCharacter() >= ' ')
            && ((GuiBigChest) e.getGui()).key(Keyboard.getEventCharacter(), Keyboard.getEventKey())) {
            e.setCanceled(true);
        }
    }

    private static BigLogic logic(Object gui) {
        return gui instanceof GuiContainer && ((GuiContainer) gui).inventorySlots instanceof IBigContainer
            ? ((IBigContainer) ((GuiContainer) gui).inventorySlots).cpLogic() : null;
    }

    private static String number(long n) {
        return String.format("%,d", n).replace(',', ' ').replace('\u00a0', ' ');
    }

    /** Hint on an empty upgrade place. */
    @SubscribeEvent
    public void onDrawn(GuiScreenEvent.DrawScreenEvent.Post e) {
        BigLogic logic = logic(e.getGui());
        if (logic == null || !e.getGui().mc.player.inventory.getItemStack().isEmpty()) {
            return;
        }
        Slot slot = ((GuiContainer) e.getGui()).getSlotUnderMouse();
        if (slot instanceof UpgradeSlot && !slot.getHasStack()) {
            e.getGui().drawHoveringText(Arrays.asList(I18n.format("chestplus.upgrade_place"),
                "§7" + I18n.format("chestplus.multiplier", number(logic.store.cpUpgrades().multiplier()))), e.getMouseX(), e.getMouseY());
        }
    }

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        List<String> lines = e.getToolTip();
        if (Packing.isPacked(stack)) {
            NBTTagCompound tag = stack.getTagCompound().getCompoundTag(Packing.KEY);
            lines.add("§6" + I18n.format("chestplus.packed", number(tag.getLong("items")), number(tag.getInteger("cells"))));
            if (tag.getInteger("upgrades") > 0) {
                lines.add("§6" + I18n.format("chestplus.packed_upgrades", tag.getInteger("upgrades"), number(tag.getInteger("mult"))));
            }
        }
        if (stack.getItem() instanceof ItemBigChest) {
            Tier tier = Tier.of(stack.getMetadata());
            lines.add("§7" + I18n.format("chestplus.size", tier.cells, tier.upgrades));
        }
        BigLogic logic = logic(Minecraft.getMinecraft().currentScreen);
        if (logic != null) {
            Slot slot = ((GuiContainer) Minecraft.getMinecraft().currentScreen).getSlotUnderMouse();
            if (slot instanceof BigSlot && slot.getStack() == stack && logic.store.cpUpgrades().multiplier() > 1) {
                lines.add("§7" + I18n.format("chestplus.count", number(stack.getCount()), number(logic.store.cpLimit(stack))));
            } else if (slot instanceof UpgradeSlot && slot.getStack() == stack) {
                lines.add("§7" + I18n.format("chestplus.multiplier", number(logic.store.cpUpgrades().multiplier())));
                if (!slot.canTakeStack(Minecraft.getMinecraft().player)) {
                    lines.add("§c" + I18n.format("chestplus.locked"));
                }
            }
        }
    }
}
