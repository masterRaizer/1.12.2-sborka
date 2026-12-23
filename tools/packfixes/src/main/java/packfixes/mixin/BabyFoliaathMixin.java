package packfixes.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.FoliaathFix;

import java.util.Set;

/**
 * The constructor of the baby foliaath reads its food from the server's loot tables. A client has none, so the first
 * baby foliaath of every session crashed there and stayed invisible, and the later ones never reacted to food.
 */
@Pseudo
@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.foliaath.EntityBabyFoliaath", remap = false)
public abstract class BabyFoliaathMixin {

    @Inject(method = "getMeatList", at = @At("HEAD"), cancellable = true, remap = false)
    private void packfixes$clientFood(CallbackInfoReturnable<Set<Item>> cir) {
        if (FoliaathFix.enabled && ((Entity) (Object) this).world.isRemote) cir.setReturnValue(FoliaathFix.clientFood());
    }
}
