package backpackplus.auto;

import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** «Автокрафтер»: keeps the goal, so it survives leaving the game. */
public class AutoCraftWrapper extends UpgradeWrapper<AutoCraftUpgradeItem> {
    public ItemStack goal = ItemStack.EMPTY;
    public int count;
    /** Recipe chosen by the player, -1 = any. */
    public int choice = -1;
    /** Show the goal on the screen outside the backpack window. */
    public boolean hud = true;

    @Override
    public String getSettingsLangKey() {
        return "backpackplus.gui.auto_settings";
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound nbt = super.serializeNBT();
        if (!this.goal.isEmpty()) {
            nbt.setTag("AutoGoal", this.goal.writeToNBT(new NBTTagCompound()));
            nbt.setInteger("AutoCount", this.count);
            nbt.setInteger("AutoChoice", this.choice);
        }
        nbt.setBoolean("AutoHud", this.hud);
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        super.deserializeNBT(nbt);
        this.goal = nbt.hasKey("AutoGoal", 10) ? new ItemStack(nbt.getCompoundTag("AutoGoal")) : ItemStack.EMPTY;
        this.count = Math.max(1, nbt.getInteger("AutoCount"));
        this.choice = nbt.hasKey("AutoChoice") ? nbt.getInteger("AutoChoice") : -1;
        this.hud = !nbt.hasKey("AutoHud") || nbt.getBoolean("AutoHud");
    }
}
