package chestplus;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.ShapedOreRecipe;

/** The next chest keeps what is packed in the previous one. */
public class ChestRecipe extends ShapedOreRecipe {
    public ChestRecipe(ItemStack result, ItemStack chest, ItemStack corner, ItemStack edge) {
        super(new ResourceLocation(ChestPlus.ID, "chests"), result, "CEC", "EBE", "CEC", 'C', corner, 'E', edge, 'B', chest);
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting grid) {
        ItemStack out = super.getCraftingResult(grid);
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            ItemStack in = grid.getStackInSlot(i);
            if (Packing.isPacked(in)) {
                NBTTagCompound tag = in.getTagCompound().getCompoundTag(Packing.KEY).copy();
                out.setTagInfo(Packing.KEY, tag);
                if (in.hasDisplayName()) {
                    out.setStackDisplayName(in.getDisplayName());
                }
            }
        }
        return out;
    }
}
