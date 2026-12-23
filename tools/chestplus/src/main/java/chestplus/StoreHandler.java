package chestplus;

import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;

/** What hoppers, pipes and networks see. */
public final class StoreHandler implements IItemHandlerModifiable {
    private final IBigStore store;

    StoreHandler(IBigStore store) {
        this.store = store;
    }

    @Override
    public int getSlots() {
        return this.store.cpCells().size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return this.store.cpCells().get(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return Cells.insert(this.store, slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return Cells.extract(this.store, slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Cells.slotLimit(this.store);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return this.store.isItemValidForSlot(slot, stack);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        this.store.setInventorySlotContents(slot, stack);
    }
}
