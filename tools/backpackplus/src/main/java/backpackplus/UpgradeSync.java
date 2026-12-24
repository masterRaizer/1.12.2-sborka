package backpackplus;

import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.ModularUpgradeSlot;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.IndexedInventoryCraftingWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.sync.UpgradeSlotSH;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** Button messages of the new upgrades, carried by the base mod's upgrade slot channel (it uses ids up to 18). */
public final class UpgradeSync {
    public static final int THINGS = 40, THINGS_CLEAR = 41, BLOCKS = 42, BLOCKS_OFF = 43, HAND = 44, FILL = 45, EMPTY = 46, STATE = 47;

    private UpgradeSync() {}

    public static boolean onServer(UpgradeSlotSH sync, int id) {
        if (id < THINGS || id > EMPTY) {
            return false;
        }
        if (!(sync.getSlot() instanceof ModularUpgradeSlot)) {
            return true;
        }
        ModularContainer container = sync.getSyncManager().getContainer();
        EntityPlayer player = container.getPlayer();
        BackpackWrapper bag = ((BigCrafting.ContainerAccess) container).bp$bag();
        UpgradeWrapper<?> upgrade = Bags.upgrade(sync.getSlot().getStack());
        if (upgrade instanceof SupplyUpgradeWrapper && id <= HAND) {
            SupplyUpgradeWrapper supply = (SupplyUpgradeWrapper) upgrade;
            apply(supply, bag, id);
            ((ModularUpgradeSlot) sync.getSlot()).packPatchDirty();
            sync.syncToClient(STATE, buf -> {
                buf.writeVarInt(supply.items.size());
                buf.writeBoolean(supply.blocks);
                buf.writeBoolean(supply.hand);
            });
        } else if (upgrade instanceof CraftingUpgradeWrapper && id >= FILL
            && ((CraftingUpgradeWrapper) upgrade).getCraftMatrix() instanceof BigMatrixHandler) {
            BigMatrixHandler matrix = (BigMatrixHandler) ((CraftingUpgradeWrapper) upgrade).getCraftMatrix();
            IndexedInventoryCraftingWrapper grid = ((BigCrafting.ContainerAccess) container).bp$crafting(sync.getSlot().getSlotIndex());
            if (grid != null) {
                if (id == FILL) {
                    BigCrafting.fill(player, bag, grid, matrix);
                } else {
                    BigCrafting.empty(player, bag, grid, matrix);
                }
            }
        }
        return true;
    }

    static void apply(SupplyUpgradeWrapper supply, BackpackWrapper bag, int id) {
        switch (id) {
            case THINGS:
                for (int i = 0; i < bag.getSlots(); i++) {
                    supply.remember(bag.getStackInSlot(i));
                }
                break;
            case THINGS_CLEAR:
                supply.items.clear();
                break;
            case BLOCKS:
                supply.blocks = true;
                break;
            case BLOCKS_OFF:
                supply.blocks = false;
                break;
            default:
                supply.hand = !supply.hand;
        }
    }

    public static boolean onClient(UpgradeSlotSH sync, int id, PacketBuffer buf) {
        if (id != STATE) {
            return false;
        }
        int items = buf.readVarInt();
        boolean blocks = buf.readBoolean();
        boolean hand = buf.readBoolean();
        ItemStack stack = sync.getSlot().getStack();
        UpgradeWrapper<?> upgrade = Bags.upgrade(stack);
        if (upgrade instanceof SupplyUpgradeWrapper) {
            SupplyUpgradeWrapper supply = (SupplyUpgradeWrapper) upgrade;
            supply.shownItems = items;
            supply.blocks = blocks;
            supply.hand = hand;
        }
        return true;
    }
}
