package chestplus.client;

import chestplus.ContainerBigChest;
import chestplus.IBigContainer;
import cpw.mods.ironchest.client.gui.chest.GUIChest;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IAdvancedGuiHandler;
import net.minecraft.client.gui.inventory.GuiContainer;

/** Keeps the item list away from the upgrade places. */
@JEIPlugin
public class JeiPlugin implements IModPlugin {
    @Override
    public void register(IModRegistry registry) {
        registry.addAdvancedGuiHandlers(new Panel<>(GUIChest.class, IBigContainer.OLD_ROWS),
            new Panel<>(GuiBigChest.class, ContainerBigChest.UPGRADE_ROWS));
    }

    private static final class Panel<T extends GuiContainer> implements IAdvancedGuiHandler<T> {
        private final Class<T> type;
        private final int rows;

        Panel(Class<T> type, int rows) {
            this.type = type;
            this.rows = rows;
        }

        @Override
        public Class<T> getGuiContainerClass() {
            return this.type;
        }

        @Override
        public List<Rectangle> getGuiExtraAreas(T gui) {
            int[] a = UpgradePanel.area(gui, this.rows);
            return a == null ? Collections.emptyList()
                : Collections.singletonList(new Rectangle(gui.getGuiLeft() + a[0], gui.getGuiTop() + a[1], a[2], a[3]));
        }
    }
}
