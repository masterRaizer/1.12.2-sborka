package backpackplus.mixin;

import backpackplus.BigCrafting;
import backpackplus.BigMatrixHandler;
import backpackplus.BigSlot;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.BackpackContainer;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.IndexedModularCraftingSlot;
import com.cleanroommc.retrosophisticatedbackpacks.inventory.DelegatedItemHandler;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.IndexedInventoryCraftingWrapper;
import java.util.HashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BackpackContainer.class, remap = false)
public abstract class BackpackContainerMixin extends ModularContainer implements BigCrafting.ContainerAccess {
    @Shadow @Final private BackpackWrapper wrapper;
    @Shadow @Final private HashMap<Integer, IndexedInventoryCraftingWrapper> inventoryCraftingInstances;

    @Override
    public IndexedInventoryCraftingWrapper bp$crafting(int upgradeSlot) {
        return this.inventoryCraftingInstances.get(upgradeSlot);
    }

    @Override
    public BackpackWrapper bp$bag() {
        return this.wrapper;
    }

    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"), cancellable = true)
    private void bp$bigGrid(int slotId, int button, ClickType type, EntityPlayer player, CallbackInfoReturnable<ItemStack> cir) {
        if (slotId < 0 || slotId >= this.inventorySlots.size()) {
            return;
        }
        Slot slot = this.inventorySlots.get(slotId);
        if (slot instanceof BigSlot && ((BigSlot) slot).isOversized() && (type == ClickType.SWAP || type == ClickType.THROW && button != 0)) {
            // would move thousands of items as one stack
            cir.setReturnValue(ItemStack.EMPTY);
        } else if (slot instanceof IndexedModularCraftingSlot && type == ClickType.QUICK_MOVE) {
            IndexedInventoryCraftingWrapper grid = this.bp$crafting(((IndexedModularCraftingSlot) slot).getUpgradeSlotIndex());
            IItemHandler handler = grid == null ? null : grid.getDelegate();
            if (handler instanceof DelegatedItemHandler) {
                handler = ((DelegatedItemHandler) handler).getDelegated().invoke();
            }
            if (handler instanceof BigMatrixHandler) {
                if (!player.world.isRemote) {
                    BigCrafting.craftAll(player, this.wrapper, grid, (BigMatrixHandler) handler);
                }
                cir.setReturnValue(ItemStack.EMPTY);
            }
        }
    }
}
