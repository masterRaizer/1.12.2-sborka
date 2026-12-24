package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.BasicUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.IBasicFilterable;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

/** «Снабжение»: what may be handed to the player and whether handing is on. */
public class SupplyUpgradeWrapper extends BasicUpgradeWrapper<SupplyUpgradeItem> {
    private static final int MAX_ITEMS = 4096;
    public final Set<String> items = new LinkedHashSet<>();
    public boolean blocks;
    public boolean hand = true;
    /** Client only: number of remembered items told by the server, -1 = use the set. */
    public int shownItems = -1;

    @Override
    public String getSettingsLangKey() {
        return "backpackplus.gui.supply_settings";
    }

    public static String key(ItemStack stack) {
        return stack.getItem().getRegistryName() + (stack.isItemStackDamageable() ? "" : "@" + stack.getMetadata());
    }

    public boolean remember(ItemStack stack) {
        return !stack.isEmpty() && this.items.size() < MAX_ITEMS && this.items.add(key(stack));
    }

    public int itemCount() {
        return this.shownItems >= 0 ? this.shownItems : this.items.size();
    }

    /** May this item be handed to the player? */
    public boolean accepts(ItemStack stack) {
        if (!this.getEnabled() || stack.isEmpty()) {
            return false;
        }
        if (this.checkFilter(stack)) {
            return true;
        }
        return this.getFilterType() == IBasicFilterable.FilterType.WHITELIST
            && (this.blocks && stack.getItem() instanceof ItemBlock || this.items.contains(key(stack)));
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound nbt = super.serializeNBT();
        NBTTagList list = new NBTTagList();
        for (String item : this.items) {
            list.appendTag(new NBTTagString(item));
        }
        nbt.setTag("SupplyItems", list);
        nbt.setBoolean("SupplyBlocks", this.blocks);
        nbt.setBoolean("SupplyHand", this.hand);
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        super.deserializeNBT(nbt);
        this.items.clear();
        this.shownItems = -1;
        NBTTagList list = nbt.getTagList("SupplyItems", 8);
        for (int i = 0; i < list.tagCount() && i < MAX_ITEMS; i++) {
            this.items.add(list.getStringTagAt(i));
        }
        this.blocks = nbt.getBoolean("SupplyBlocks");
        this.hand = !nbt.hasKey("SupplyHand") || nbt.getBoolean("SupplyHand");
    }
}
