package chestplus.mixin;

import chestplus.Cells;
import chestplus.IBigStore;
import chestplus.Packing;
import chestplus.UpgradeInv;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import cpw.mods.ironchest.common.tileentity.chest.TileEntityIronChest;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityIronChest.class, remap = false)
public abstract class TileEntityIronChestMixin extends TileEntityLockableLoot implements IBigStore {
    @Shadow public NonNullList<ItemStack> chestContents;
    @Shadow private IronChestType chestType;
    @Unique private UpgradeInv cp$upgrades;
    @Unique private boolean cp$packed;
    @Unique private String cp$loadedFrom;

    @Override
    public NonNullList<ItemStack> cpCells() {
        return this.chestContents;
    }

    @Override
    public UpgradeInv cpUpgrades() {
        if (this.cp$upgrades == null) {
            this.cp$upgrades = new UpgradeInv(this, cp$places(this.chestType));
        }
        return this.cp$upgrades;
    }

    @Unique
    private static int cp$places(IronChestType type) {
        switch (type) {
            case COPPER:
                return 2;
            case IRON:
                return 3;
            case SILVER:
                return 4;
            case GOLD:
                return 6;
            case DIAMOND:
            case OBSIDIAN:
                return 9;
            case CRYSTAL:
                return 15;
            default:
                return 0;
        }
    }

    @Override
    public boolean cpKeepsContents() {
        return !this.cpUpgrades().isEmpty();
    }

    @Override
    public boolean cpPacked() {
        return this.cp$packed;
    }

    @Override
    public void cpSetPacked(boolean packed) {
        this.cp$packed = packed;
    }

    @Override
    public String cpLoadedFrom() {
        return this.cp$loadedFrom;
    }

    @Override
    public void cpSetLoadedFrom(String id) {
        this.cp$loadedFrom = id;
    }

    /** The original cuts the stack to 64. */
    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        this.fillWithLoot(null);
        this.chestContents.set(index, stack);
        this.markDirty();
    }

    @Inject(method = "func_94041_b", at = @At("HEAD"), cancellable = true)
    private void cp$noChestInChest(int index, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Packing.isPacked(stack)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "func_145839_a", at = @At("TAIL"))
    private void cp$read(NBTTagCompound tag, CallbackInfo ci) {
        Cells.fixRead(tag, this.chestContents);
        this.cpUpgrades().read(tag);
        Packing.readSlim((TileEntity) (Object) this, tag);
    }

    @Inject(method = "func_189515_b", at = @At("TAIL"))
    private void cp$write(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        Cells.fixWritten(tag, this.chestContents);
        this.cpUpgrades().write(tag);
    }

    @Inject(method = "func_189517_E_", at = @At("RETURN"))
    private void cp$updateTag(CallbackInfoReturnable<NBTTagCompound> cir) {
        Cells.fixWritten(cir.getReturnValue(), this.chestContents);
    }
}
