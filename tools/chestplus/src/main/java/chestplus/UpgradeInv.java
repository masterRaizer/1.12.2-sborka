package chestplus;

import com.cleanroommc.retrosophisticatedbackpacks.item.ExponentialStackUpgradeItem;
import com.cleanroommc.retrosophisticatedbackpacks.item.StackUpgradeItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/** Upgrade places of one chest. Multipliers add up, or multiply when the exponential upgrade is in, as in the backpacks. */
public final class UpgradeInv implements IInventory {
    private static final String KEY = "cpUpgrades";
    private final IBigStore store;
    private final NonNullList<ItemStack> items;
    private int multiplier = 1;

    public UpgradeInv(IBigStore store, int size) {
        this.store = store;
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public static boolean isUpgrade(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof StackUpgradeItem || item instanceof ExponentialStackUpgradeItem;
    }

    public int multiplier() {
        return this.multiplier;
    }

    /** Multiplier with the given place replaced; 0 when the set is not allowed. */
    private int multiplierWith(int slot, ItemStack changed) {
        long sum = 0, product = 1;
        int exponential = 0;
        for (int i = 0; i < this.items.size(); i++) {
            Item item = (i == slot ? changed : this.items.get(i)).getItem();
            if (item instanceof ExponentialStackUpgradeItem) {
                exponential++;
            } else if (item instanceof StackUpgradeItem) {
                int one = Math.max(1, ((StackUpgradeItem) item).getMultiplier().invoke());
                sum += one;
                product = Math.min(product * one, Integer.MAX_VALUE);
            }
        }
        long total = Math.max(1, exponential > 0 ? product : sum);
        return exponential > 1 || total * 64 > Integer.MAX_VALUE ? 0 : (int) total;
    }

    /** May this place hold the given stack (or become empty) without squeezing out what the cells hold? */
    public boolean canSet(int slot, ItemStack stack) {
        if (!stack.isEmpty() && !isUpgrade(stack)) {
            return false;
        }
        int next = this.multiplierWith(slot, stack);
        if (next == 0) {
            return false;
        }
        if (next < this.multiplier) {
            for (ItemStack cell : this.store.cpCells()) {
                if (cell.getCount() > cell.getMaxStackSize() * next) {
                    return false;
                }
            }
        }
        return true;
    }

    private void changed() {
        int next = this.multiplierWith(-1, ItemStack.EMPTY);
        this.multiplier = next == 0 ? 1 : next;
    }

    public void write(NBTTagCompound tag) {
        if (!this.isEmpty()) {
            tag.setTag(KEY, ItemStackHelper.saveAllItems(new NBTTagCompound(), this.items).getTag("Items"));
        }
    }

    public void read(NBTTagCompound tag) {
        this.items.clear();
        if (tag.hasKey(KEY, 9)) {
            NBTTagCompound box = new NBTTagCompound();
            NBTTagList list = tag.getTagList(KEY, 10);
            box.setTag("Items", list);
            ItemStackHelper.loadAllItems(box, this.items);
        }
        this.changed();
    }

    public void copyFrom(UpgradeInv other) {
        for (int i = 0; i < other.items.size() && i < this.items.size(); i++) {
            this.items.set(i, other.items.get(i).copy());
        }
        this.changed();
    }

    public int used() {
        int n = 0;
        for (ItemStack s : this.items) {
            n += s.isEmpty() ? 0 : 1;
        }
        return n;
    }

    @Override
    public int getSizeInventory() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        return this.used() == 0;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return this.items.get(index);
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        return count > 0 ? this.removeStackFromSlot(index) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        ItemStack old = this.items.set(index, ItemStack.EMPTY);
        this.changed();
        this.markDirty();
        return old;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        this.items.set(index, stack);
        this.changed();
        this.markDirty();
    }

    @Override
    public int getInventoryStackLimit() {
        return 1;
    }

    @Override
    public void markDirty() {
        this.changed();
        this.store.markDirty();
    }

    @Override
    public boolean isUsableByPlayer(EntityPlayer player) {
        return this.store.isUsableByPlayer(player);
    }

    @Override
    public void openInventory(EntityPlayer player) {}

    @Override
    public void closeInventory(EntityPlayer player) {}

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return !stack.isEmpty() && this.canSet(index, stack);
    }

    @Override
    public int getField(int id) {
        return 0;
    }

    @Override
    public void setField(int id, int value) {}

    @Override
    public int getFieldCount() {
        return 0;
    }

    @Override
    public void clear() {
        this.items.clear();
        this.changed();
    }

    @Override
    public String getName() {
        return "chestplus.upgrades";
    }

    @Override
    public boolean hasCustomName() {
        return false;
    }

    @Override
    public ITextComponent getDisplayName() {
        return new TextComponentString(this.getName());
    }
}
