package packfixes.mixin;

import com.mojang.authlib.GameProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.CorpseSkinFix;

import java.util.HashMap;
import java.util.UUID;

/** Corpse PlayerSkins.getGameProfile: no network request on the render thread, see {@link CorpseSkinFix}. */
@Mixin(targets = "de.maxhenkel.corpse.PlayerSkins", remap = false)
public abstract class CorpseSkinsMixin {

    @Shadow(remap = false)
    private static HashMap<UUID, GameProfile> players;

    @Inject(method = "getGameProfile", at = @At("HEAD"), cancellable = true, remap = false)
    private static void packfixes$asyncProfile(UUID uuid, String name, CallbackInfoReturnable<GameProfile> cir) {
        if (!CorpseSkinFix.enabled || uuid == null) return;
        GameProfile cached = players.get(uuid);
        cir.setReturnValue(cached != null ? cached : CorpseSkinFix.placeholder(players, uuid, name));
    }
}
