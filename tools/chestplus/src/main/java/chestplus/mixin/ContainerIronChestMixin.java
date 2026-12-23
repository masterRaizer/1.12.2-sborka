package chestplus.mixin;

import chestplus.BigLogic;
import chestplus.IBigContainer;
import chestplus.IBigStore;
import chestplus.UpgradeInv;
import chestplus.UpgradeSlot;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import cpw.mods.ironchest.common.gui.chest.ContainerIronChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ContainerIronChest.class, remap = false)
public abstract class ContainerIronChestMixin extends Container implements IBigContainer {
    @Unique private BigLogic cp$logic;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void cp$upgradeSlots(IInventory player, IInventory chest, IronChestType type, int xSize, int ySize, CallbackInfo ci) {
        if (!(chest instanceof IBigStore)) {
            return;
        }
        UpgradeInv up = ((IBigStore) chest).cpUpgrades();
        if (up.getSizeInventory() == 0 || ((IBigStore) chest).cpCells().size() + 36 != this.inventorySlots.size()) {
            return;
        }
        this.cp$logic = new BigLogic(this, (IBigStore) chest);
        for (int i = 0; i < up.getSizeInventory(); i++) {
            int[] at = BigLogic.upgradePos(i, up.getSizeInventory(), OLD_ROWS);
            this.addSlotToContainer(new UpgradeSlot(up, i, at[0], at[1]));
        }
    }

    @Override
    public BigLogic cpLogic() {
        return this.cp$logic;
    }

    @Override
    public ItemStack slotClick(int id, int button, ClickType type, EntityPlayer player) {
        return this.cp$logic != null && this.cp$logic.click(id, button, type, player) ? ItemStack.EMPTY : super.slotClick(id, button, type, player);
    }

    @Inject(method = "func_82846_b", at = @At("HEAD"), cancellable = true)
    private void cp$shift(EntityPlayer player, int id, CallbackInfoReturnable<ItemStack> cir) {
        if (this.cp$logic != null) {
            this.cp$logic.shift(this.inventorySlots.get(id), player);
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Override
    protected boolean mergeItemStack(ItemStack stack, int from, int to, boolean backwards) {
        return this.cp$logic != null ? this.cp$logic.merge(stack, from, to, backwards) : super.mergeItemStack(stack, from, to, backwards);
    }

    @Override
    public NonNullList<ItemStack> getInventory() {
        return this.cp$logic != null ? this.cp$logic.withoutCells(super.getInventory()) : super.getInventory();
    }

    @Override
    public void setCanCraft(EntityPlayer player, boolean can) {
        super.setCanCraft(player, can);
        if (this.cp$logic != null) {
            this.cp$logic.resend();
        }
    }

    @Override
    public void detectAndSendChanges() {
        if (this.cp$logic != null) {
            this.cp$logic.sync(this.listeners, this.inventoryItemStacks);
        } else {
            super.detectAndSendChanges();
        }
    }
}
