package chestplus;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

public class ContainerBigChest extends Container implements IBigContainer {
    public static final int COLUMNS = 12, UPGRADE_ROWS = 7;
    public final TileBigChest chest;
    private final BigLogic logic;

    public ContainerBigChest(InventoryPlayer inv, TileBigChest chest) {
        this.chest = chest;
        this.logic = new BigLogic(this, chest);
        chest.openInventory(inv.player);
        int cells = chest.getSizeInventory();
        for (int i = 0; i < cells; i++) {
            this.addSlotToContainer(new BigSlot(chest, i, 8, 17)); // the window moves them
        }
        for (int i = 0; i < 36; i++) {
            this.addSlotToContainer(new Slot(inv, (i + 9) % 36, 0, 0));
        }
        UpgradeInv up = chest.cpUpgrades();
        for (int i = 0; i < up.getSizeInventory(); i++) {
            int[] at = BigLogic.upgradePos(i, up.getSizeInventory(), UPGRADE_ROWS);
            this.addSlotToContainer(new UpgradeSlot(up, i, at[0], at[1]));
        }
    }

    @Override
    public BigLogic cpLogic() {
        return this.logic;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return this.chest.isUsableByPlayer(player);
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        this.chest.closeInventory(player);
    }

    @Override
    public ItemStack slotClick(int id, int button, ClickType type, EntityPlayer player) {
        return this.logic.click(id, button, type, player) ? ItemStack.EMPTY : super.slotClick(id, button, type, player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int id) {
        this.logic.shift(this.inventorySlots.get(id), player);
        return ItemStack.EMPTY;
    }

    @Override
    protected boolean mergeItemStack(ItemStack stack, int from, int to, boolean backwards) {
        return this.logic.merge(stack, from, to, backwards);
    }

    @Override
    public NonNullList<ItemStack> getInventory() {
        return this.logic.withoutCells(super.getInventory());
    }

    @Override
    public void setCanCraft(EntityPlayer player, boolean can) {
        super.setCanCraft(player, can);
        this.logic.resend();
    }

    @Override
    public void detectAndSendChanges() {
        this.logic.sync(this.listeners, this.inventoryItemStacks);
    }
}
