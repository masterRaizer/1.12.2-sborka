package chestplus.mixin;

import chestplus.IBigStore;
import cpw.mods.ironchest.common.items.chest.ItemChestChanger;
import cpw.mods.ironchest.common.tileentity.chest.TileEntityIronChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemChestChanger.class, remap = false)
public abstract class ItemChestChangerMixin {
    @Unique private static IBigStore cp$before;

    @Inject(method = "onItemUseFirst", at = @At("HEAD"))
    private void cp$remember(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float x, float y, float z, EnumHand hand,
        CallbackInfoReturnable<EnumActionResult> cir) {
        if (!world.isRemote) {
            TileEntity te = world.getTileEntity(pos);
            cp$before = te instanceof IBigStore ? (IBigStore) te : null;
        }
    }

    @Redirect(method = "onItemUseFirst", at = @At(value = "INVOKE",
        target = "Lcpw/mods/ironchest/common/tileentity/chest/TileEntityIronChest;setContents(Lnet/minecraft/util/NonNullList;)V"))
    private void cp$carry(TileEntityIronChest chest, NonNullList<ItemStack> contents) {
        chest.setContents(contents);
        if (cp$before != null) {
            ((IBigStore) chest).cpUpgrades().copyFrom(cp$before.cpUpgrades());
            cp$before = null;
        }
    }
}
