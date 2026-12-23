package backpackplus.mixin;

import backpackplus.PanelState;
import backpackplus.client.PanelClient;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.BackpackPanel;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.TabWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.UpgradeSlotGroupWidget;
import com.cleanroommc.retrosophisticatedbackpacks.client.gui.widgets.slot.BackpackSlot;
import com.cleanroommc.retrosophisticatedbackpacks.item.UpgradeItem;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackPanel.class, remap = false)
public abstract class BackpackPanelMixin extends ModularPanel implements PanelState.Holder {
    @Shadow @Final private BackpackWrapper backpackWrapper;
    @Shadow @Final private int rowSize;
    @Mutable @Shadow @Final private int colSize;
    @Shadow @Final private List<ItemSlot> upgradeSlotWidgets;
    @Shadow @Final private UpgradeSlotGroupWidget upgradeSlotGroupWidget;
    @Shadow @Final private List<TabWidget> tabWidgets;
    @Unique private final PanelState bp$state = new PanelState();

    private BackpackPanelMixin() {
        super("");
    }

    @Override
    public PanelState bp$state() {
        return this.bp$state;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void bp$rows(CallbackInfo ci) {
        this.colSize = Math.min(this.colSize, PanelState.MAX_ROWS);
    }

    @Inject(method = "addBackpackInventorySlots$Retro_Sophisticated_Backpacks", at = @At("HEAD"), cancellable = true)
    private void bp$scrolledSlots(CallbackInfo ci) {
        int slots = this.backpackWrapper.getSlots();
        int rows = PanelState.rows(slots);
        if (rows <= PanelState.MAX_ROWS) {
            return;
        }
        SlotGroupWidget group = new SlotGroupWidget();
        group.name("backpack_inventory");
        group.size(this.rowSize * 18, rows * 18).pos(0, 0);
        for (int i = 0; i < slots; i++) {
            ItemSlot slot = new BackpackSlot((BackpackPanel) (Object) this, this.backpackWrapper);
            slot.syncHandler("backpack", i);
            slot.pos(i % this.rowSize * 18, i / this.rowSize * 18).name("slot_" + i);
            group.child(slot);
        }
        VerticalScrollData data = new VerticalScrollData(false, 6);
        data.setScrollSpeed(18);
        data.setScrollSize(rows * 18);
        data.setCancelScrollEdge(true);
        ScrollWidget<?> scroll = new ScrollWidget<>(data);
        scroll.name("backpack_scroll");
        scroll.pos(7, 17).size(this.rowSize * 18 + PanelState.BAR, PanelState.MAX_ROWS * 18);
        scroll.child(group);
        this.bp$state.scroll = scroll;
        this.child(scroll);
        ci.cancel();
    }

    /** Two columns instead of one. */
    @Inject(method = "addUpgradeSlots$Retro_Sophisticated_Backpacks", at = @At("HEAD"), cancellable = true)
    private void bp$upgradeColumns(CallbackInfo ci) {
        int places = this.upgradeSlotGroupWidget.getToggleWidgets().size();
        this.upgradeSlotGroupWidget.name("upgrade_inventory");
        this.upgradeSlotGroupWidget.size(23 + PanelState.UPGRADE_PITCH, 10 + (places + 1) / 2 * 18).left(-21 - PanelState.UPGRADE_PITCH);
        for (int i = 0; i < places; i++) {
            int x = i % 2 * PanelState.UPGRADE_PITCH;
            int y = i / 2 * 18;
            ItemSlot slot = new ItemSlot();
            slot.syncHandler("upgrades", i);
            slot.pos(5 + x, 5 + y).name("slot_" + i);
            this.upgradeSlotWidgets.add(slot);
            this.upgradeSlotGroupWidget.child(slot);
            this.upgradeSlotGroupWidget.getToggleWidgets().get(i).left(x - 4).top(y + 4);
        }
        this.child(this.upgradeSlotGroupWidget);
        ci.cancel();
    }

    @Inject(method = "addTexts$Retro_Sophisticated_Backpacks", at = @At("TAIL"))
    private void bp$search(EntityPlayer player, CallbackInfo ci) {
        if (player.world.isRemote) {
            this.child((IWidget) PanelClient.searchField((BackpackPanel) (Object) this, this.bp$state));
        }
    }

    @Inject(method = "updateUpgradeWidgets", at = @At("TAIL"))
    private void bp$layoutTabs(CallbackInfo ci) {
        PanelState state = this.bp$state;
        int opened = -1;
        int covered = 0;
        int count = 0;
        int[] orders = new int[this.tabWidgets.size()];
        for (int i = 0; i < orders.length; i++) {
            ItemStack stack = this.upgradeSlotWidgets.get(i).getSlot().getStack();
            UpgradeWrapper<?> upgrade = backpackplus.Bags.upgrade(stack);
            if (upgrade != null && stack.getItem() instanceof UpgradeItem && ((UpgradeItem) stack.getItem()).getHasTab()) {
                orders[i] = ++count;
                if (upgrade.isTabOpened() && opened < 0 && this.tabWidgets.get(i).getExpandedWidget() != null) {
                    opened = count;
                    covered = this.tabWidgets.get(i).getExpandedWidget().getCoveredTabSize();
                }
            }
        }
        for (int i = 0; i < orders.length; i++) {
            this.tabWidgets.get(i).setEnabled(orders[i] > 0 && (opened < 0 || orders[i] <= opened || orders[i] >= opened + covered));
        }
        state.tabRows = Math.max(1, (112 + this.colSize * 18) / 30 - 1);
        state.tabMax = Math.max(0, count - state.tabRows);
        int offset = Math.max(0, Math.min(state.tabOffset, state.tabMax));
        if (opened > 0) {
            offset = Math.max(offset, opened + covered - 1 - state.tabRows);
            offset = Math.min(offset, opened - 1);
            state.tabMax = Math.max(state.tabMax, offset);
        }
        state.tabOffset = offset;
        this.scheduleResize();
    }

    @Override
    public void bp$scrollTabs(int by) {
        PanelState state = this.bp$state;
        int offset = Math.max(0, Math.min(state.tabOffset + by, state.tabMax));
        for (TabWidget tab : this.tabWidgets) {
            if (tab.getShowExpanded() && tab.getExpandedWidget() != null) {
                return;
            }
        }
        if (offset != state.tabOffset) {
            state.tabOffset = offset;
            this.scheduleResize();
        }
    }
}
