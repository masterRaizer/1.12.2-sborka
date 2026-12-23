package chestplus;

import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Chest cell. getSlotStackLimit stays 64 for mods that only know normal stacks. */
public class BigSlot extends Slot {
    public final IBigStore store;
    /** Client only: false while scrolled or searched out of the window. */
    public boolean shown = true;

    public BigSlot(IBigStore store, int index, int x, int y) {
        super(store, index, x, y);
        this.store = store;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return this.store.isItemValidForSlot(this.getSlotIndex(), stack);
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return this.store.cpLimit(stack);
    }

    @Override
    public boolean isEnabled() {
        return this.shown;
    }
}
