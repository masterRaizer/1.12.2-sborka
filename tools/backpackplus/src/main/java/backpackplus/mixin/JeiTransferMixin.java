package backpackplus.mixin;

import backpackplus.BigCrafting;
import backpackplus.BigMatrixHandler;
import backpackplus.BigSlot;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.IndexedInventoryCraftingWrapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.transfer.BasicRecipeTransferHandlerServer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** JEI «+» for the big grid. */
@Mixin(value = BasicRecipeTransferHandlerServer.class, remap = false)
public abstract class JeiTransferMixin {
    /**
     * JEI returns the old grid to the inventory assuming normal stacks and loses everything above one stack. So the big
     * grid is emptied here first, and JEI is pointed at the places where the ingredients lie now.
     */
    @Inject(method = "setItems", at = @At("HEAD"), cancellable = true)
    private static void bp$empty(EntityPlayer player, Map<Integer, Integer> map, List<Integer> grid, List<Integer> inventory,
        boolean max, boolean sets, CallbackInfo ci) {
        BigMatrixHandler matrix = matrix(player.openContainer, grid);
        if (matrix == null) {
            return;
        }
        Container container = player.openContainer;
        Map<Integer, ItemStack> wanted = new HashMap<>();
        map.forEach((index, slot) -> wanted.put(index, container.getSlot(slot).getStack().copy()));
        BigCrafting.ContainerAccess access = (BigCrafting.ContainerAccess) container;
        if (!BigCrafting.empty(player, access.bp$bag(), wrapper(container, grid), matrix)) {
            player.sendStatusMessage(new TextComponentTranslation("backpackplus.jei.no_room"), true);
            ci.cancel();
            return;
        }
        for (Map.Entry<Integer, ItemStack> entry : wanted.entrySet()) {
            ItemStack stack = entry.getValue();
            if (stack.isEmpty() || ItemHandlerHelper.canItemStacksStack(stack, container.getSlot(map.get(entry.getKey())).getStack())) {
                continue;
            }
            for (int number : inventory) {
                if (ItemHandlerHelper.canItemStacksStack(stack, container.getSlot(number).getStack())) {
                    map.put(entry.getKey(), number);
                    break;
                }
            }
        }
    }

    /** With Shift the big grid is filled completely, not just to a normal stack. */
    @Inject(method = "setItems", at = @At("TAIL"))
    private static void bp$fill(EntityPlayer player, Map<Integer, Integer> map, List<Integer> grid, List<Integer> inventory,
        boolean max, boolean sets, CallbackInfo ci) {
        BigMatrixHandler matrix = max ? matrix(player.openContainer, grid) : null;
        if (matrix != null) {
            BigCrafting.fill(player, ((BigCrafting.ContainerAccess) player.openContainer).bp$bag(), wrapper(player.openContainer, grid), matrix);
        }
    }

    private static BigMatrixHandler matrix(Container container, List<Integer> grid) {
        if (grid.isEmpty() || !(container instanceof BigCrafting.ContainerAccess)) {
            return null;
        }
        Slot slot = container.getSlot(grid.get(0));
        return slot instanceof BigSlot && wrapper(container, grid) != null ? ((BigSlot) slot).matrix() : null;
    }

    private static IndexedInventoryCraftingWrapper wrapper(Container container, List<Integer> grid) {
        return ((BigCrafting.ContainerAccess) container).bp$crafting(((BigSlot) container.getSlot(grid.get(0))).upgradeSlot);
    }
}
