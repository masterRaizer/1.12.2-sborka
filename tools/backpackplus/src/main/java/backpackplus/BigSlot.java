package backpackplus;

import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.retrosophisticatedbackpacks.inventory.DelegatedItemHandler;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/** Crafting grid slot. Behaves as a normal one unless the opened upgrade is the big one. */
public class BigSlot extends ModularSlot {
    public final int upgradeSlot;

    public BigSlot(IItemHandler handler, int index, int upgradeSlot) {
        super(handler, index);
        this.upgradeSlot = upgradeSlot;
    }

    public BigMatrixHandler matrix() {
        IItemHandler handler = this.getItemHandler();
        if (handler instanceof DelegatedItemHandler) {
            handler = ((DelegatedItemHandler) handler).getDelegated().invoke();
        }
        return handler instanceof BigMatrixHandler ? (BigMatrixHandler) handler : null;
    }

    public boolean isOversized() {
        ItemStack stack = this.getStack();
        return stack.getCount() > stack.getMaxStackSize();
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return stack.isEmpty() || this.matrix() == null ? super.getItemStackLimit(stack) : BigMatrixHandler.limitFor(stack);
    }

    /** An oversized stack must never be swapped onto the cursor. */
    @Override
    public boolean isItemValid(ItemStack stack) {
        return super.isItemValid(stack) && (!this.isOversized() || ItemHandlerHelper.canItemStacksStack(stack, this.getStack()));
    }
}
