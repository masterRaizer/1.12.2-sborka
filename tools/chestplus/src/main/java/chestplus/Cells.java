package chestplus;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.items.ItemHandlerHelper;

/** Rules and storage format of cells with big counts. The vanilla format keeps the count in one byte. */
public final class Cells {
    private static final String BIG = "cpCount";

    private Cells() {}

    public static void write(NBTTagCompound tag, String key, NonNullList<ItemStack> cells) {
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < cells.size(); i++) {
            ItemStack stack = cells.get(i);
            if (!stack.isEmpty()) {
                NBTTagCompound one = stack.writeToNBT(new NBTTagCompound());
                one.setShort("Slot", (short) i);
                putCount(one, stack.getCount());
                list.appendTag(one);
            }
        }
        tag.setTag(key, list);
    }

    private static void putCount(NBTTagCompound one, int count) {
        one.setByte("Count", (byte) Math.min(count, 64));
        if (count > 64) {
            one.setInteger(BIG, count);
        }
    }

    /** @return false when some cell number does not fit into this chest; nothing is changed then */
    public static boolean read(NBTTagCompound tag, String key, NonNullList<ItemStack> cells) {
        NBTTagList list = tag.getTagList(key, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            if (list.getCompoundTagAt(i).getShort("Slot") >= cells.size()) {
                return false;
            }
        }
        cells.clear();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound one = list.getCompoundTagAt(i);
            ItemStack stack = new ItemStack(one);
            if (one.hasKey(BIG, 3) && !stack.isEmpty()) {
                stack.setCount(one.getInteger(BIG));
            }
            cells.set(one.getShort("Slot"), stack);
        }
        return true;
    }

    /** Adds the real counts to a list written by ItemStackHelper (byte slot, byte count). */
    public static void fixWritten(NBTTagCompound tag, NonNullList<ItemStack> cells) {
        NBTTagList list = tag.getTagList("Items", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound one = list.getCompoundTagAt(i);
            int slot = one.getByte("Slot") & 255;
            if (slot < cells.size() && cells.get(slot).getCount() > 64) {
                putCount(one, cells.get(slot).getCount());
            }
        }
    }

    public static void fixRead(NBTTagCompound tag, NonNullList<ItemStack> cells) {
        NBTTagList list = tag.getTagList("Items", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound one = list.getCompoundTagAt(i);
            int slot = one.getByte("Slot") & 255;
            if (one.hasKey(BIG, 3) && slot < cells.size() && !cells.get(slot).isEmpty()) {
                cells.get(slot).setCount(one.getInteger(BIG));
            }
        }
    }

    private static boolean gone(IInventory store) {
        return store instanceof TileEntity && ((TileEntity) store).isInvalid();
    }

    /** Item handler rule: fill the cell up to its limit, hand back the rest. */
    public static ItemStack insert(IBigStore store, int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || gone(store) || !store.isItemValidForSlot(slot, stack)) {
            return stack;
        }
        ItemStack cell = store.cpCells().get(slot);
        if (!cell.isEmpty() && !ItemHandlerHelper.canItemStacksStack(cell, stack)) {
            return stack;
        }
        int fits = Math.min(stack.getCount(), store.cpLimit(stack) - cell.getCount());
        if (fits <= 0) {
            return stack;
        }
        if (!simulate) {
            if (cell.isEmpty()) {
                store.cpCells().set(slot, ItemHandlerHelper.copyStackWithSize(stack, fits));
            } else {
                cell.grow(fits);
            }
            store.markDirty();
        }
        return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - fits);
    }

    /** Item handler rule: never more than a normal stack at once. */
    public static ItemStack extract(IBigStore store, int slot, int amount, boolean simulate) {
        ItemStack cell = store.cpCells().get(slot);
        int taken = Math.min(Math.min(amount, cell.getCount()), cell.getMaxStackSize());
        if (cell.isEmpty() || taken <= 0 || gone(store)) {
            return ItemStack.EMPTY;
        }
        ItemStack out = ItemHandlerHelper.copyStackWithSize(cell, taken);
        if (!simulate) {
            cell.shrink(taken);
            if (cell.isEmpty()) {
                store.cpCells().set(slot, ItemStack.EMPTY);
            }
            store.markDirty();
        }
        return out;
    }

    public static int slotLimit(IBigStore store) {
        return 64 * store.cpUpgrades().multiplier();
    }

    /** Comparator signal measured against the big limits. */
    public static int comparator(IBigStore store) {
        double full = 0;
        boolean any = false;
        for (ItemStack cell : store.cpCells()) {
            if (!cell.isEmpty()) {
                full += (double) cell.getCount() / store.cpLimit(cell);
                any = true;
            }
        }
        return any ? MathHelper.clamp(MathHelper.floor(full / store.cpCells().size() * 14) + 1, 1, 15) : 0;
    }
}
