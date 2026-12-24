package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.item.UpgradeItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

public class SupplyUpgradeItem extends UpgradeItem {
    public SupplyUpgradeItem(String name) {
        super(name, true);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable NBTTagCompound nbt) {
        SupplyUpgradeWrapper wrapper = new SupplyUpgradeWrapper();
        if (nbt != null) {
            wrapper.deserializeNBT(nbt);
        }
        return wrapper;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(new TextComponentTranslation("backpackplus.tooltip.supply").getFormattedText());
    }
}
