package chestplus;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Clicks and synchronisation for a container with big cells. Vanilla rules assume that a cell never holds more than a
 * normal stack and would lose or multiply items otherwise. The cursor never holds more than a normal stack.
 */
public final class BigLogic {
    private static final int PACKET_CELLS = 64, RECHECK_TICKS = 5;
    public final Container container;
    public final IBigStore store;
    /** Chest cells are slots 0..cells-1, then 36 player slots, then the upgrades. */
    public final int cells;
    private final int end;
    private boolean resend;
    private int quiet;
    private final BitSet unsent = new BitSet();
    private int dragStep, dragMode = -1;
    private final Set<Slot> dragged = new LinkedHashSet<>();

    public BigLogic(Container container, IBigStore store) {
        this.container = container;
        this.store = store;
        this.cells = store.cpCells().size();
        this.end = this.cells + 36;
    }

    /** Places for the upgrades left of the window, filled by columns from the window outwards. */
    public static int[] upgradePos(int index, int total, int rows) {
        int column = index / rows;
        return new int[] {-22 - column * 18, 8 + index % rows * 18};
    }

    public static int upgradeColumns(int total, int rows) {
        return (total + rows - 1) / rows;
    }

    private List<Slot> slots() {
        return this.container.inventorySlots;
    }

    private static int limit(Slot slot, ItemStack stack) {
        return slot instanceof BigSlot ? slot.getItemStackLimit(stack) : Math.min(slot.getItemStackLimit(stack), stack.getMaxStackSize());
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return ItemHandlerHelper.canItemStacksStack(a, b);
    }

    /** Moves up to n items from the stack into the slot. */
    private static int fill(Slot slot, ItemStack from, int n) {
        ItemStack in = slot.getStack();
        if (from.isEmpty() || !slot.isItemValid(from) || !in.isEmpty() && !same(in, from)) {
            return 0;
        }
        int moved = Math.min(Math.min(n, from.getCount()), limit(slot, from) - in.getCount());
        if (moved <= 0) {
            return 0;
        }
        slot.putStack(ItemHandlerHelper.copyStackWithSize(from, in.getCount() + moved));
        from.shrink(moved);
        return moved;
    }

    private static ItemStack take(Slot slot, EntityPlayer player, int n) {
        if (n <= 0 || !slot.getHasStack() || !slot.canTakeStack(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack out = slot.decrStackSize(Math.min(n, slot.getStack().getMaxStackSize()));
        slot.onTake(player, out);
        return out;
    }

    /** @return true when the click was handled here, otherwise the vanilla rules are fine */
    public boolean click(int id, int button, ClickType type, EntityPlayer player) {
        if (!this.container.canInteractWith(player)) {
            return true; // the chest was broken in this tick
        }
        if (type == ClickType.QUICK_CRAFT) {
            this.drag(id, button, player);
            return true;
        }
        this.stopDrag();
        if (type == ClickType.PICKUP_ALL) {
            if (id >= 0) {
                this.gather(button, player);
            }
            return true;
        }
        if (id < 0 || id >= this.slots().size()) {
            return false;
        }
        Slot slot = this.slots().get(id);
        if (type == ClickType.QUICK_MOVE) {
            this.shift(slot, player);
            return true;
        }
        if (!(slot instanceof BigSlot) && !(slot instanceof UpgradeSlot) || type == ClickType.CLONE) {
            return false;
        }
        InventoryPlayer inv = player.inventory;
        if (type == ClickType.PICKUP) {
            inv.setItemStack(this.pickup(slot, inv.getItemStack(), button, player));
        } else if (type == ClickType.SWAP && button >= 0 && button < 9) {
            this.swap(slot, button, player);
        } else if (type == ClickType.THROW && inv.getItemStack().isEmpty()) {
            ItemStack out = take(slot, player, button == 0 ? 1 : Integer.MAX_VALUE);
            if (!out.isEmpty()) {
                player.dropItem(out, true);
            }
        }
        return true;
    }

    private ItemStack pickup(Slot slot, ItemStack cursor, int button, EntityPlayer player) {
        ItemStack in = slot.getStack();
        if (cursor.isEmpty()) {
            int stack = Math.min(in.getCount(), in.getMaxStackSize());
            return take(slot, player, button == 0 ? stack : (stack + 1) / 2);
        }
        if (in.isEmpty() || same(in, cursor)) {
            fill(slot, cursor, button == 0 ? cursor.getCount() : 1);
            return cursor;
        }
        return this.exchange(slot, cursor) ? in : cursor;
    }

    /** Puts another item into an occupied slot if what was there is a normal stack. */
    private boolean exchange(Slot slot, ItemStack with) {
        ItemStack in = slot.getStack();
        boolean ok = slot instanceof UpgradeSlot
            ? with.getCount() == 1 && ((UpgradeSlot) slot).upgrades.canSet(slot.getSlotIndex(), with)
            : in.getCount() <= in.getMaxStackSize() && slot.isItemValid(with) && with.getCount() <= limit(slot, with);
        if (ok) {
            slot.putStack(with);
        }
        return ok;
    }

    private void swap(Slot slot, int hotbar, EntityPlayer player) {
        ItemStack held = player.inventory.getStackInSlot(hotbar);
        if (held.isEmpty()) {
            player.inventory.setInventorySlotContents(hotbar, take(slot, player, Integer.MAX_VALUE));
        } else if (!slot.getHasStack()) {
            fill(slot, held, held.getCount());
            player.inventory.setInventorySlotContents(hotbar, held.isEmpty() ? ItemStack.EMPTY : held);
        } else {
            ItemStack in = slot.getStack();
            if (this.exchange(slot, held)) {
                player.inventory.setInventorySlotContents(hotbar, in);
            }
        }
    }

    private void gather(int button, EntityPlayer player) {
        ItemStack cursor = player.inventory.getItemStack();
        if (cursor.isEmpty()) {
            return;
        }
        int size = this.end;
        // Full stacks last, as in vanilla.
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < size && cursor.getCount() < cursor.getMaxStackSize(); k++) {
                Slot slot = this.slots().get(button == 0 ? k : size - 1 - k);
                ItemStack in = slot.getStack();
                if (!in.isEmpty() && same(in, cursor) && (pass == 1 || in.getCount() < in.getMaxStackSize())) {
                    cursor.grow(take(slot, player, cursor.getMaxStackSize() - cursor.getCount()).getCount());
                }
            }
        }
    }

    private void stopDrag() {
        this.dragStep = 0;
        this.dragged.clear();
    }

    /** Same protocol as vanilla: start, add slots, finish. */
    private void drag(int id, int button, EntityPlayer player) {
        int step = Container.getDragEvent(button);
        int before = this.dragStep;
        this.dragStep = step;
        ItemStack cursor = player.inventory.getItemStack();
        if ((before != 1 || step != 2) && before != step || cursor.isEmpty()) {
            this.stopDrag();
        } else if (step == 0) {
            this.dragMode = Container.extractDragMode(button);
            this.dragged.clear();
            if (Container.isValidDragMode(this.dragMode, player)) {
                this.dragStep = 1;
            } else {
                this.stopDrag();
            }
        } else if (step == 1) {
            if (id >= 0 && id < this.slots().size()) {
                Slot slot = this.slots().get(id);
                if (this.room(slot, cursor) > 0 && (this.dragMode == 2 || cursor.getCount() > this.dragged.size())) {
                    this.dragged.add(slot);
                }
            }
        } else if (step == 2) {
            if (!this.dragged.isEmpty()) {
                int share = this.dragMode == 0 ? cursor.getCount() / this.dragged.size() : 1;
                for (Slot slot : this.dragged) {
                    if (this.dragMode == 2) {
                        // creative middle button: a full stack everywhere, for free
                        fill(slot, ItemHandlerHelper.copyStackWithSize(cursor, cursor.getMaxStackSize()), cursor.getMaxStackSize());
                    } else {
                        fill(slot, cursor, share);
                    }
                }
                player.inventory.setItemStack(cursor.isEmpty() ? ItemStack.EMPTY : cursor);
            }
            this.stopDrag();
        } else {
            this.stopDrag();
        }
    }

    private int room(Slot slot, ItemStack stack) {
        ItemStack in = slot.getStack();
        return !slot.isItemValid(stack) || !in.isEmpty() && !same(in, stack) ? 0 : limit(slot, stack) - in.getCount();
    }

    /** Shift click: one normal stack out of the chest, or the whole stack into it. */
    public void shift(Slot slot, EntityPlayer player) {
        if (!slot.getHasStack() || !slot.canTakeStack(player)) {
            return;
        }
        ItemStack in = slot.getStack();
        ItemStack moving = ItemHandlerHelper.copyStackWithSize(in, Math.min(in.getCount(), in.getMaxStackSize()));
        int before = moving.getCount();
        if (slot instanceof BigSlot || slot instanceof UpgradeSlot) {
            this.merge(moving, this.cells, this.end, true);
        } else {
            if (UpgradeInv.isUpgrade(moving)) {
                this.merge(moving, this.end, this.slots().size(), false);
            }
            this.merge(moving, 0, this.cells, false);
        }
        int moved = before - moving.getCount();
        if (moved > 0) {
            slot.decrStackSize(moved);
            slot.onSlotChanged();
        }
    }

    /** Replacement of mergeItemStack that knows the big limits. */
    public boolean merge(ItemStack stack, int from, int to, boolean backwards) {
        int before = stack.getCount();
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < to - from && !stack.isEmpty(); k++) {
                Slot slot = this.slots().get(backwards ? to - 1 - k : from + k);
                if (slot.getHasStack() == (pass == 0)) {
                    fill(slot, stack, stack.getCount());
                }
            }
        }
        return stack.getCount() != before;
    }

    // --- synchronisation ---

    /** Everything big is sent again with the next check. */
    public void resend() {
        this.resend = true;
    }

    /** Vanilla packets cut counts to a byte, so cells are left out of them and follow in own packets. */
    public NonNullList<ItemStack> withoutCells(NonNullList<ItemStack> all) {
        for (int i = 0; i < this.cells; i++) {
            all.set(i, ItemStack.EMPTY);
        }
        this.resend = true;
        return all;
    }

    public void sync(List<IContainerListener> listeners, NonNullList<ItemStack> known) {
        // While a click is being confirmed the client has already done the same itself. What changed is sent once the
        // clicking stops, in case the client guessed wrong (a hopper may have been faster).
        boolean confirming = false;
        for (IContainerListener one : listeners) {
            confirming |= one instanceof EntityPlayerMP && ((EntityPlayerMP) one).isChangingQuantityOnly;
        }
        boolean all = this.resend && !confirming;
        this.quiet = confirming ? 0 : this.quiet + 1;
        boolean recheck = this.quiet >= RECHECK_TICKS && !this.unsent.isEmpty();
        List<Integer> changedCells = new ArrayList<>();
        for (int i = 0; i < this.slots().size(); i++) {
            ItemStack now = this.slots().get(i).getStack();
            boolean changed = !ItemStack.areItemStacksEqual(known.get(i), now);
            if (changed) {
                known.set(i, now.isEmpty() ? ItemStack.EMPTY : now.copy());
            }
            if (confirming) {
                if (changed) {
                    this.unsent.set(i);
                }
            } else if (i < this.cells) {
                if (changed || all && !now.isEmpty() || recheck && this.unsent.get(i)) {
                    changedCells.add(i);
                }
            } else if (changed || recheck && this.unsent.get(i)) {
                for (IContainerListener one : listeners) {
                    one.sendSlotContents(this.container, i, known.get(i));
                }
            }
        }
        if (all) {
            this.resend = false;
        }
        if (recheck) {
            this.unsent.clear();
        }
        for (IContainerListener one : listeners) {
            if (one instanceof EntityPlayerMP) {
                EntityPlayerMP player = (EntityPlayerMP) one;
                for (int i = 0; i < changedCells.size(); i += PACKET_CELLS) {
                    List<Integer> part = changedCells.subList(i, Math.min(changedCells.size(), i + PACKET_CELLS));
                    ChestPlus.NET.sendTo(new MsgCells(this.container.windowId, part, known), player);
                }
                if (recheck) {
                    player.updateHeldItem();
                }
            }
        }
    }
}
