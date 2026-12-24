package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.IndexedInventoryCraftingWrapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

/** Server side of the «Большой верстак». */
public final class BigCrafting {
    /** Recipes with leftovers or special logic go one by one. */
    private static final int SINGLE_LIMIT = 1024;

    private BigCrafting() {}

    public interface ContainerAccess {
        IndexedInventoryCraftingWrapper bp$crafting(int upgradeSlot);

        BackpackWrapper bp$bag();
    }

    /** Shift-click on the result: crafts while there are materials and room. */
    public static void craftAll(EntityPlayer player, BackpackWrapper bag, IndexedInventoryCraftingWrapper grid, BigMatrixHandler matrix) {
        boolean bagFirst = grid.getCraftingDestination() == CraftingUpgradeWrapper.CraftingDestination.BACKPACK;
        grid.notifyContainer();
        ForgeHooks.setCraftingPlayer(player);
        try {
            for (int step = 0; step < SINGLE_LIMIT; step++) {
                IRecipe recipe = CraftingManager.findMatchingRecipe(grid, player.world);
                if (recipe == null || matrix.getStackInSlot(BigMatrixHandler.RESULT).isEmpty()) {
                    break;
                }
                ItemStack result = recipe.getCraftingResult(grid).copy();
                if (result.isEmpty()) {
                    break;
                }
                NonNullList<ItemStack> left = recipe.getRemainingItems(grid);
                boolean plain = !recipe.isDynamic() && left.stream().allMatch(ItemStack::isEmpty);
                int crafts = plain ? Integer.MAX_VALUE : 1;
                for (int i = 0; i < BigMatrixHandler.RESULT && plain; i++) {
                    ItemStack in = matrix.getStackInSlot(i);
                    if (!in.isEmpty()) {
                        crafts = Math.min(crafts, in.getCount());
                    }
                }
                long wanted = (long) crafts * result.getCount();
                long room = Bags.capacity(bag, result, wanted) + playerRoom(player, result);
                crafts = (int) Math.min(crafts, room / result.getCount());
                if (crafts <= 0) {
                    break;
                }
                List<ItemStack> spill = consume(matrix, crafts, left);
                int total = crafts * result.getCount();
                ItemStack made = ItemHandlerHelper.copyStackWithSize(result, total);
                made.onCrafting(player.world, player, total);
                FMLCommonHandler.instance().firePlayerCraftingEvent(player, made, grid);
                if (!recipe.isDynamic()) {
                    player.unlockRecipes(Collections.singletonList(recipe));
                }
                give(player, bag, ItemHandlerHelper.copyStackWithSize(made, total), bagFirst);
                for (ItemStack extra : spill) {
                    give(player, bag, extra, bagFirst);
                }
                if (plain) {
                    break;
                }
            }
        } finally {
            ForgeHooks.setCraftingPlayer(null);
        }
        refresh(player, grid);
    }

    private static List<ItemStack> consume(BigMatrixHandler matrix, int crafts, NonNullList<ItemStack> left) {
        List<ItemStack> spill = new ArrayList<>();
        for (int i = 0; i < BigMatrixHandler.RESULT; i++) {
            ItemStack in = matrix.getStackInSlot(i);
            ItemStack rest = in.isEmpty() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(in, in.getCount() - crafts);
            ItemStack extra = i < left.size() ? left.get(i).copy() : ItemStack.EMPTY;
            if (!extra.isEmpty()) {
                if (rest.isEmpty()) {
                    rest = extra;
                } else {
                    spill.add(extra);
                }
            }
            matrix.setStackInSlot(i, rest);
        }
        return spill;
    }

    private static long playerRoom(EntityPlayer player, ItemStack stack) {
        long room = 0;
        for (ItemStack present : player.inventory.mainInventory) {
            if (present.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (ItemHandlerHelper.canItemStacksStack(present, stack)) {
                room += Math.max(0, stack.getMaxStackSize() - present.getCount());
            }
        }
        return room;
    }

    private static void give(EntityPlayer player, BackpackWrapper bag, ItemStack stack, boolean bagFirst) {
        ItemStack rest = stack;
        for (int pass = 0; pass < 2 && !rest.isEmpty(); pass++) {
            rest = bagFirst == (pass == 0) ? Bags.insert(bag, rest) : toPlayer(player, rest);
        }
        while (!rest.isEmpty()) {
            player.dropItem(rest.splitStack(rest.getMaxStackSize()), false);
        }
    }

    private static ItemStack toPlayer(EntityPlayer player, ItemStack stack) {
        PlayerMainInvWrapper main = new PlayerMainInvWrapper(player.inventory);
        ItemStack rest = stack.copy();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < main.getSlots() && !rest.isEmpty(); i++) {
                ItemStack present = main.getStackInSlot(i);
                if (pass == 0 ? present.isEmpty() || !ItemHandlerHelper.canItemStacksStack(present, rest) : !present.isEmpty()) {
                    continue;
                }
                int count = Math.min(rest.getCount(), rest.getMaxStackSize() - present.getCount());
                if (count > 0) {
                    main.setStackInSlot(i, ItemHandlerHelper.copyStackWithSize(rest, present.getCount() + count));
                    rest.shrink(count);
                }
            }
        }
        return rest;
    }

    /** Tops up every item already lying in the grid from the backpack, evenly between its slots. */
    public static void fill(EntityPlayer player, BackpackWrapper bag, IndexedInventoryCraftingWrapper grid, BigMatrixHandler matrix) {
        boolean[] done = new boolean[BigMatrixHandler.RESULT];
        for (int i = 0; i < done.length; i++) {
            ItemStack sample = matrix.getStackInSlot(i).copy();
            if (done[i] || sample.isEmpty()) {
                continue;
            }
            List<Integer> same = new ArrayList<>();
            long inGrid = 0;
            for (int j = i; j < done.length; j++) {
                ItemStack other = matrix.getStackInSlot(j);
                if (!other.isEmpty() && ItemHandlerHelper.canItemStacksStack(sample, other)) {
                    done[j] = true;
                    same.add(j);
                    inGrid += other.getCount();
                }
            }
            long stored = 0;
            for (int s = 0; s < bag.getSlots(); s++) {
                ItemStack stack = bag.getStackInSlot(s);
                if (!stack.isEmpty() && ItemHandlerHelper.canItemStacksStack(sample, stack)) {
                    stored += stack.getCount();
                }
            }
            long each = Math.min(BigMatrixHandler.limitFor(sample), (inGrid + stored) / same.size());
            long need = each * same.size() - inGrid;
            if (need <= 0) {
                continue;
            }
            for (int s = 0; s < bag.getSlots() && need > 0; s++) {
                ItemStack stack = bag.getStackInSlot(s);
                if (!stack.isEmpty() && ItemHandlerHelper.canItemStacksStack(sample, stack)) {
                    int take = (int) Math.min(need, stack.getCount());
                    bag.getBackpackItemStackHandler().setStackInSlot(s, ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - take));
                    need -= take;
                }
            }
            for (int slot : same) {
                matrix.setStackInSlot(slot, ItemHandlerHelper.copyStackWithSize(sample, (int) each));
            }
        }
        refresh(player, grid);
    }

    /** Puts the grid back into the backpack, then into the inventory; what does not fit stays in the grid. */
    public static boolean empty(EntityPlayer player, BackpackWrapper bag, IndexedInventoryCraftingWrapper grid, BigMatrixHandler matrix) {
        boolean clear = true;
        for (int i = 0; i < BigMatrixHandler.RESULT; i++) {
            ItemStack stack = matrix.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemStack rest = toPlayer(player, Bags.insert(bag, stack));
                matrix.setStackInSlot(i, rest);
                clear &= rest.isEmpty();
            }
        }
        refresh(player, grid);
        return clear;
    }

    private static void refresh(EntityPlayer player, IndexedInventoryCraftingWrapper grid) {
        grid.detectChanges();
        grid.notifyContainer();
        player.inventory.markDirty();
        player.openContainer.detectAndSendChanges();
    }
}
