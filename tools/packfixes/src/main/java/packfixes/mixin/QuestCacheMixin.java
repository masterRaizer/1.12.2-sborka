package packfixes.mixin;

import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.QuestIndex;

/** FTB Quests calls this after every edit, creation and removal of a quest or task. */
@Mixin(value = QuestObjectBase.class, remap = false)
public abstract class QuestCacheMixin {

    @Inject(method = "clearCachedData", at = @At("HEAD"))
    private void packfixes$questsChanged(CallbackInfo ci) {
        QuestIndex.questsChanged();
    }
}
