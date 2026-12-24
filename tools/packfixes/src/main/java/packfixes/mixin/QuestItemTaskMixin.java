package packfixes.mixin;

import com.feed_the_beast.ftbquests.quest.task.ItemTask;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.PerfFixes;

/**
 * On every inventory change FTB Quests compares every inventory slot with every open item task, and reads the item's
 * share tag before it looks at the item itself. For a Retro Sophisticated Backpack that writes the whole contents to NBT,
 * hundreds of times per picked up block. The tag is only used for a task item of the same type, so read it only then.
 */
@Mixin(value = ItemTask.class, remap = false)
public abstract class QuestItemTaskMixin {

    @Shadow @Final public List<ItemStack> items;

    @Redirect(method = "test", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/item/Item;getNBTShareTag(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/nbt/NBTTagCompound;"))
    private NBTTagCompound packfixes$tagOnlyForSameItem(Item item, ItemStack stack) {
        if (PerfFixes.questItemCheck) {
            boolean same = false;
            for (ItemStack wanted : items) {
                if (wanted.getItem() == item) {
                    same = true;
                    break;
                }
            }
            if (!same) {
                PerfFixes.working("questItemCheck");
                return null;
            }
        }
        return item.getNBTShareTag(stack);
    }
}
