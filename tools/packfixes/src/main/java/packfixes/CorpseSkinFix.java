package packfixes;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntitySkull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Corpse (de.maxhenkel.corpse): the first time a corpse of a player is drawn, PlayerSkins.getGameProfile asks the
 * Mojang session server for that player's skin on the render thread (HTTPS, 0.3-1 s, seconds when the network is
 * slow, longer on timeouts) - the game freezes. With this fix the corpse is drawn with the default skin at once and
 * the profile is fetched on a background thread; the real skin appears when it arrives. Nothing else changes.
 */
public final class CorpseSkinFix {

    /** config fixes/corpseSkinAsync */
    public static volatile boolean enabled = true;

    private static final ExecutorService FETCH = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "packfixes corpse skin fetch");
        t.setDaemon(true);
        return t;
    });

    private CorpseSkinFix() {}

    /** Called by the mixin for a UUID that is not cached yet: cache a placeholder now, fill it later. */
    public static GameProfile placeholder(Map<UUID, GameProfile> cache, UUID uuid, String name) {
        PerfFixes.working("corpseSkinAsync");
        GameProfile placeholder = new GameProfile(uuid, name);
        cache.put(uuid, placeholder);
        FETCH.execute(() -> {
            GameProfile filled;
            try {
                filled = TileEntitySkull.updateGameProfile(placeholder);
            } catch (Throwable t) {
                PackFixes.LOG.debug("Corpse skin fetch failed for {}", name, t);
                return;
            }
            if (filled != null && filled != placeholder) {
                Minecraft.getMinecraft().addScheduledTask(() -> cache.put(uuid, filled));
            }
        });
        return placeholder;
    }
}
