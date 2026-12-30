package packfixes.mixin;

import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.util.FTBQuestsInventoryListener;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.DigWatch;
import packfixes.QuestIndex;

/** See QuestIndex and DigWatch. */
@Mixin(value = FTBQuestsInventoryListener.class, remap = false)
public abstract class QuestInventoryListenerMixin {

    @Shadow
    public static void detect(EntityPlayerMP player, ItemStack crafted, int excluded) {}

    @Inject(method = "detect", at = @At("HEAD"), cancellable = true)
    private static void packfixes$byHeldItems(EntityPlayerMP player, ItemStack crafted, int excluded, CallbackInfo ci) {
        if (QuestIndex.enabled && ServerQuestFile.INSTANCE != null) {
            QuestIndex.detect(player, crafted, excluded);
            ci.cancel();
        }
    }

    @Redirect(method = "func_71111_a", at = @At(value = "INVOKE",
            target = "Lcom/feed_the_beast/ftbquests/util/FTBQuestsInventoryListener;detect(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/item/ItemStack;I)V"))
    private void packfixes$afterTheSeries(EntityPlayerMP player, ItemStack crafted, int excluded) {
        if (!DigWatch.postpone(player, DigWatch.QUESTS)) detect(player, crafted, excluded);
    }
}
