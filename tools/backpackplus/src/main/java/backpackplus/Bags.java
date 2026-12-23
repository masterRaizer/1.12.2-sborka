package backpackplus;

import baubles.api.BaublesApi;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.Capabilities;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.inventory.BackpackItemStackHandler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Optional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/** Backpacks a player carries: inventory, off hand, armour, bauble slots. */
public final class Bags {
    private static Boolean baubles;

    private Bags() {}

    public static List<BackpackWrapper> of(EntityPlayer player) {
        List<BackpackWrapper> out = new ArrayList<>(2);
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            add(out, player.inventory.getStackInSlot(i));
        }
        if (baubles == null) {
            baubles = Loader.isModLoaded("baubles");
        }
        if (baubles) {
            addBaubles(out, player);
        }
        return out;
    }

    @Optional.Method(modid = "baubles")
    private static void addBaubles(List<BackpackWrapper> out, EntityPlayer player) {
        IItemHandler handler = BaublesApi.getBaublesHandler(player);
        for (int i = 0; handler != null && i < handler.getSlots(); i++) {
            add(out, handler.getStackInSlot(i));
        }
    }

    private static void add(List<BackpackWrapper> out, ItemStack stack) {
        BackpackWrapper wrapper = stack.isEmpty() ? null : stack.getCapability(Capabilities.BACKPACK_CAPABILITY, null);
        if (wrapper != null) {
            out.add(wrapper);
        }
    }

    public static UpgradeWrapper<?> upgrade(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getCapability(Capabilities.UPGRADE_CAPABILITY, null);
    }

    public static List<SupplyUpgradeWrapper> supplies(BackpackWrapper bag) {
        List<SupplyUpgradeWrapper> out = new ArrayList<>(1);
        for (ItemStack stack : bag.getUpgradeItemStackHandler().getInventory()) {
            if (stack.getItem() instanceof SupplyUpgradeItem) {
                UpgradeWrapper<?> upgrade = upgrade(stack);
                if (upgrade instanceof SupplyUpgradeWrapper && ((SupplyUpgradeWrapper) upgrade).getEnabled()) {
                    out.add((SupplyUpgradeWrapper) upgrade);
                }
            }
        }
        return out;
    }

    /** Room for this item in one slot, the real stack size of the item is respected for empty slots too. */
    private static int room(BackpackWrapper bag, int slot, ItemStack stack) {
        BackpackItemStackHandler handler = bag.getBackpackItemStackHandler();
        ItemStack present = handler.getStackInSlot(slot);
        if (!present.isEmpty() && !ItemHandlerHelper.canItemStacksStack(present, stack) || !handler.isItemValid(slot, stack)) {
            return 0;
        }
        return Math.max(0, (int) Math.min(Integer.MAX_VALUE, (long) stack.getMaxStackSize() * bag.getTotalStackMultiplier()) - present.getCount());
    }

    /** How many of this item fit into the backpack; {@code enough} stops the count early. */
    public static long capacity(BackpackWrapper bag, ItemStack stack, long enough) {
        long total = 0;
        if (bag.canInsert(stack)) {
            for (int i = 0; i < bag.getSlots() && total < enough; i++) {
                total += room(bag, i, stack);
            }
        }
        return total;
    }

    /** Puts the stack in (memorized slots, then started stacks, then empty slots). Returns what did not fit. */
    public static ItemStack insert(BackpackWrapper bag, ItemStack stack) {
        return bag.canInsert(stack) ? insertAnyway(bag, stack) : stack.copy();
    }

    /** The same without asking the filter upgrades. */
    public static ItemStack insertAnyway(BackpackWrapper bag, ItemStack stack) {
        ItemStack rest = stack.copy();
        if (rest.isEmpty()) {
            return rest;
        }
        BackpackItemStackHandler handler = bag.getBackpackItemStackHandler();
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < bag.getSlots() && !rest.isEmpty(); i++) {
                ItemStack present = handler.getStackInSlot(i);
                if (pass == 0 ? !bag.isSlotMemorized(i) : pass == 1 && present.isEmpty()) {
                    continue;
                }
                int count = Math.min(room(bag, i, rest), rest.getCount());
                if (count > 0) {
                    handler.setStackInSlot(i, ItemHandlerHelper.copyStackWithSize(rest, present.getCount() + count));
                    rest.shrink(count);
                }
            }
        }
        return rest.isEmpty() ? ItemStack.EMPTY : rest;
    }
}
