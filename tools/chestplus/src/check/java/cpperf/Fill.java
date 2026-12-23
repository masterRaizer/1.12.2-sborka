package cpperf;

import chestplus.IBigStore;
import net.minecraft.item.*;
import net.minecraft.util.ResourceLocation;

class Fill {
    static void upgrades(Object te) {
        IBigStore s = (IBigStore) te;
        for (int i = 0; i < s.cpUpgrades().getSizeInventory(); i++) s.cpUpgrades().setInventorySlotContents(i, new ItemStack(Item.REGISTRY.getObject(new ResourceLocation("retro_sophisticated_backpacks:stack_upgrade_tier_4"))));
    }
}
