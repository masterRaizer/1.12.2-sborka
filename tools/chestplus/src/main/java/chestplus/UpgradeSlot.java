package chestplus;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class UpgradeSlot extends Slot {
    public final UpgradeInv upgrades;

    public UpgradeSlot(UpgradeInv upgrades, int index, int x, int y) {
        super(upgrades, index, x, y);
        this.upgrades = upgrades;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return this.upgrades.isItemValidForSlot(this.getSlotIndex(), stack);
    }

    @Override
    public boolean canTakeStack(EntityPlayer player) {
        return this.upgrades.canSet(this.getSlotIndex(), ItemStack.EMPTY);
    }
}
