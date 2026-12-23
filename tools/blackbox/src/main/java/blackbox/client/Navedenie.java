package blackbox.client;

import blackbox.core.BB;
import blackbox.core.Zapis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Remembers the item under the cursor BEFORE the game starts drawing its tooltip. */
public final class Navedenie {
    private Navedenie() {}

    /** Extra places to look for an item under the cursor (JEI). */
    public static final List<Supplier<Object>> sources = new ArrayList<>();
    public static Supplier<String> recipe;

    static String last = "";
    private static Object lastObject;
    private static String lastRecipe = "", lastTip = "";
    private static int recipeFails;

    static void reset() { last = ""; lastObject = null; lastRecipe = ""; lastTip = ""; }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void before(GuiScreenEvent.DrawScreenEvent.Pre e) {
        BB.phase(Zapis.P_SCREEN);
        try {
            Object o = null;
            if (e.getGui() instanceof GuiContainer) {
                GuiContainer g = (GuiContainer) e.getGui();
                int x = e.getMouseX() - g.getGuiLeft(), y = e.getMouseY() - g.getGuiTop();
                if (g.inventorySlots != null) for (Slot s : g.inventorySlots.inventorySlots) if (x >= s.xPos - 1 && x < s.xPos + 17 && y >= s.yPos - 1 && y < s.yPos + 17 && s.isEnabled() && s.getHasStack()) { o = s.getStack(); break; }
            }
            for (int i = 0; o == null && i < sources.size(); i++) {
                try { o = sources.get(i).get(); } catch (RuntimeException | LinkageError x) { BB.line("Чёрный ящик больше не спрашивает JEI: " + x); sources.remove(i--); }
            }
            if (o != lastObject && !same(o, lastObject)) {
                String id = describe(o, false);
                BB.slot(Zapis.S_HOVER, id); // first without calling the item, it may be the one that crashes
                String full = describe(o, true);
                last = full;
                BB.slot(Zapis.S_HOVER, full);
                if (!full.isEmpty()) BB.line("Под курсором: " + full);
            }
            lastObject = o instanceof ItemStack ? ((ItemStack) o).copy() : o;
            if (recipe != null) {
                String r = recipe.get();
                if (!r.equals(lastRecipe)) { lastRecipe = r; BB.slot(Zapis.S_RECIPE, r); if (!r.isEmpty()) BB.line("Рецепт под курсором: " + r); }
            }
        } catch (RuntimeException | LinkageError x) {
            if (recipe != null && ++recipeFails > 3) { recipe = null; BB.line("Чёрный ящик больше не читает рецепты: " + x); }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void after(GuiScreenEvent.DrawScreenEvent.Post e) { BB.phase(Zapis.P_FRAME); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTooltip(ItemTooltipEvent e) {
        int p = BB.phase();
        if (p != Zapis.P_SCREEN && p != Zapis.P_TIP_BUILD && p != Zapis.P_TIP_DRAW || !Minecraft.getMinecraft().isCallingFromMinecraftThread()) return; // JEI also builds tooltips for its search index
        BB.phase(Zapis.P_TIP_BUILD);
        if (e.getItemStack() == tipStack) return;
        tipStack = e.getItemStack();
        String s = stack(tipStack, false);
        if (s.equals(lastTip)) return;
        lastTip = s;
        BB.slot(Zapis.S_TIP, s);
        if (!last.startsWith(s)) BB.line("Подсказка предмета: " + s);
    }
    private static ItemStack tipStack;

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDrawTip(RenderTooltipEvent.Pre e) { BB.phase(Zapis.P_TIP_DRAW); }
    @SubscribeEvent public static void onDrawnTip(RenderTooltipEvent.PostText e) { BB.phase(Zapis.P_SCREEN); }

    private static boolean same(Object a, Object b) {
        if (a instanceof ItemStack && b instanceof ItemStack) return ItemStack.areItemStacksEqual((ItemStack) a, (ItemStack) b);
        return a != null && a.equals(b);
    }

    static String describe(Object o, boolean ask) {
        if (o == null) return "";
        if (o instanceof ItemStack) return stack((ItemStack) o, ask);
        if (o instanceof FluidStack) return "жидкость " + ((FluidStack) o).getFluid().getName() + " " + ((FluidStack) o).amount + " мБ" + nbt(((FluidStack) o).tag);
        return cut(o.getClass().getName() + " " + (ask ? String.valueOf(o) : ""), 300);
    }

    /** ask = also call the item for its display name. */
    static String stack(ItemStack s, boolean ask) {
        if (s == null || s.isEmpty()) return "пусто";
        StringBuilder b = new StringBuilder();
        b.append(s.getItem().getRegistryName()).append(':').append(s.getItemDamage()).append(" x").append(s.getCount());
        b.append(" [").append(s.getItem().getClass().getName()).append(']').append(nbt(s.getTagCompound()));
        if (ask) try { b.append(" «").append(s.getDisplayName()).append('»'); } catch (Throwable t) { b.append(" (название не читается: ").append(t).append(')'); }
        return b.toString();
    }

    private static String nbt(NBTTagCompound t) {
        if (t == null) return "";
        StringBuilder b = new StringBuilder(" NBT");
        walk(t, b, 0);
        return cut(b.toString(), 600);
    }

    /** NBTTagCompound.toString on a full backpack takes too long, so this stops after 600 characters. */
    private static void walk(NBTBase n, StringBuilder b, int depth) {
        if (b.length() > 600) return;
        if (n instanceof NBTTagCompound) {
            b.append('{');
            for (String k : ((NBTTagCompound) n).getKeySet()) {
                if (b.length() > 600) break;
                b.append(k).append(':');
                if (depth > 5) b.append("…"); else walk(((NBTTagCompound) n).getTag(k), b, depth + 1);
                b.append(' ');
            }
            b.append('}');
        } else if (n instanceof NBTTagList) {
            NBTTagList l = (NBTTagList) n;
            b.append('[').append(l.tagCount()).append(": ");
            for (int i = 0; i < l.tagCount() && b.length() <= 600; i++) { if (depth > 5) { b.append("…"); break; } walk(l.get(i), b, depth + 1); b.append(' '); }
            b.append(']');
        } else if (n.getId() == 7 || n.getId() == 11 || n.getId() == 12) b.append("<массив>");
        else b.append(cut(n.toString(), 80));
    }

    static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }
}
