package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.CraftingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.item.UpgradeItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

public class BigCraftingUpgradeItem extends UpgradeItem {
    public BigCraftingUpgradeItem(String name) {
        super(name, true);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable NBTTagCompound nbt) {
        CraftingUpgradeWrapper wrapper = new CraftingUpgradeWrapper();
        wrapper.setCraftMatrix(new BigMatrixHandler());
        if (nbt != null) {
            wrapper.deserializeNBT(nbt);
        }
        return wrapper;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(new TextComponentTranslation("backpackplus.tooltip.big_crafting", Cfg.bigCraftingLimit).getFormattedText());
    }
}
