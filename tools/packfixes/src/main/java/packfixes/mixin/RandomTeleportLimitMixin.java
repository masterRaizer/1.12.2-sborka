package packfixes.mixin;

import com.gmail.picono435.randomtp.api.RandomTPAPI;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import packfixes.RtpLimit;

/**
 * RandomTP counts max_distance from the player and not from the centre of the world, so every /rtp leads further out,
 * into chunks that do not exist yet. Generating them stops the server for seconds.
 * The edges of the search area are the locals 3 (min x), 4 (max x), 5 (min z) and 6 (max z).
 */
@Mixin(value = RandomTPAPI.class, remap = false)
public abstract class RandomTeleportLimitMixin {

    @ModifyVariable(method = "randomTeleport", at = @At("STORE"), index = 3)
    private static int packfixes$minX(int edge, EntityPlayer player, World world) {
        return RtpLimit.clamp(edge, world.provider.getDimension());
    }

    @ModifyVariable(method = "randomTeleport", at = @At("STORE"), index = 4)
    private static int packfixes$maxX(int edge, EntityPlayer player, World world) {
        return RtpLimit.clamp(edge, world.provider.getDimension());
    }

    @ModifyVariable(method = "randomTeleport", at = @At("STORE"), index = 5)
    private static int packfixes$minZ(int edge, EntityPlayer player, World world) {
        return RtpLimit.clamp(edge, world.provider.getDimension());
    }

    @ModifyVariable(method = "randomTeleport", at = @At("STORE"), index = 6)
    private static int packfixes$maxZ(int edge, EntityPlayer player, World world) {
        return RtpLimit.clamp(edge, world.provider.getDimension());
    }
}
