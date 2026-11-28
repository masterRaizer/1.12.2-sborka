package chestsort.client;

import java.lang.reflect.Field;

import net.minecraft.client.gui.GuiTextField;

/** Quark's chest search bar sits in the chest's title row, where our buttons are: shorten it so both fit. */
final class QuarkCompat {
    private static boolean looked;
    private static Field field;

    private QuarkCompat() {
    }

    private static GuiTextField searchBar() {
        if (!looked) {
            looked = true;
            try {
                field = Class.forName("vazkii.quark.client.feature.ChestSearchBar").getField("searchBar");
            } catch (Throwable t) {
                field = null;
            }
        }
        if (field == null) return null;
        try {
            Object o = field.get(null);
            return o instanceof GuiTextField ? (GuiTextField) o : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Make the search bar end left of the area [left, right) x [top, bottom) if it overlaps it. */
    /**
     * Its 90-px background is a fixed texture drawn after the screen, so the caller also redraws its buttons on top.
     * Returns true when the bar (with its 2-px frame and fixed 90-px background) overlaps the area.
     */
    static boolean keepClear(int left, int top, int right, int bottom) {
        GuiTextField sb = searchBar();
        if (sb == null) return false;
        int bx = sb.x - 2, by = sb.y - 2;
        if (bx >= right || bx + 90 <= left || by >= bottom || by + 12 <= top) return false;
        int w = left - 2 - sb.x;
        if (w >= 20 && sb.width > w) sb.width = w;
        return true;
    }

}
