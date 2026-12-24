package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.inventory.ExposedItemStackHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** 3x3 grid + result (slot 9). Counts are stored as int, vanilla NBT would cut them to a byte. */
public class BigMatrixHandler extends ExposedItemStackHandler {
    public static final int RESULT = 9;

    public BigMatrixHandler() {
        super(10);
    }

    public static int limitFor(ItemStack stack) {
        return stack.getMaxStackSize() > 1 ? Math.max(Cfg.bigCraftingLimit, stack.getMaxStackSize()) : 1;
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot == RESULT ? 64 : Cfg.bigCraftingLimit;
    }

    @Override
    protected int getStackLimit(int slot, ItemStack stack) {
        return slot == RESULT ? stack.getMaxStackSize() : limitFor(stack);
    }

    /** True while some grid slot holds more than a normal stack: such an upgrade must not be taken out. */
    public boolean hasOversized() {
        for (int i = 0; i < RESULT; i++) {
            ItemStack stack = this.stacks.get(i);
            if (stack.getCount() > stack.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < this.stacks.size(); i++) {
            ItemStack stack = this.stacks.get(i);
            if (!stack.isEmpty()) {
                NBTTagCompound tag = new NBTTagCompound();
                stack.writeToNBT(tag);
                tag.setInteger("Slot", i);
                tag.setByte("Count", (byte) 1);
                tag.setInteger("BigCount", stack.getCount());
                list.appendTag(tag);
            }
        }
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setTag("Items", list);
        nbt.setInteger("Size", this.stacks.size());
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        for (int i = 0; i < this.stacks.size(); i++) {
            this.stacks.set(i, ItemStack.EMPTY);
        }
        NBTTagList list = nbt.getTagList("Items", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int slot = tag.getInteger("Slot");
            if (slot >= 0 && slot < this.stacks.size()) {
                ItemStack stack = new ItemStack(tag);
                if (!stack.isEmpty() && tag.hasKey("BigCount")) {
                    stack.setCount(tag.getInteger("BigCount"));
                }
                this.stacks.set(slot, stack);
            }
        }
        this.onLoad();
    }
}
