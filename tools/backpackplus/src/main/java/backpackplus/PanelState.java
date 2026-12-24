package backpackplus;

import com.cleanroommc.modularui.widget.ScrollWidget;

/** Extra state of an open backpack window: search text and scroll positions. */
public class PanelState {
    public static final int MAX_ROWS = 10;
    /** Added window width when the storage has a scroll bar. */
    public static final int BAR = 8;
    public static final int UPGRADE_PITCH = 27;

    public String query = "";
    public int version;
    public ScrollWidget<?> scroll;
    public int tabOffset;
    public int tabMax;
    public int tabRows = 1;

    public interface Holder {
        PanelState bp$state();

        void bp$scrollTabs(int by);
    }

    public static int rows(int slots) {
        int row = slots > 81 ? 12 : 9;
        return (slots + row - 1) / row;
    }

    public boolean tabVisible(int order) {
        int at = order - this.tabOffset;
        return at >= 1 && at <= this.tabRows;
    }
}
