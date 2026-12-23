package chestplus;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/** A chest block entity whose cells may hold more than a normal stack. */
public interface IBigStore extends IInventory {
    NonNullList<ItemStack> cpCells();

    /** Never null; size 0 when this chest takes no upgrades (the dirt chest). */
    UpgradeInv cpUpgrades();

    /** True when breaking the block must give one item with everything inside. */
    boolean cpKeepsContents();

    /** Set once the contents went into the vault. */
    boolean cpPacked();

    void cpSetPacked(boolean packed);

    /** Vault id these contents were loaded from when the block was placed. */
    String cpLoadedFrom();

    void cpSetLoadedFrom(String id);

    /** Biggest count of this item in one cell. */
    default int cpLimit(ItemStack stack) {
        return stack.getMaxStackSize() * this.cpUpgrades().multiplier();
    }
}
