package packfixes.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import packfixes.TreeLuck;
import treechopper.common.handler.TreeHandler;
import treechopper.common.tree.Tree;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Extra logs for Luck, dropped inside the body of DestroyTree (not at HEAD or RETURN), so mods that watch the
 * method from HEAD to RETURN, such as the backpack add-on, see them together with the normal logs.
 */
@Mixin(value = TreeHandler.class, remap = false)
public abstract class TreeChopperLuckMixin {

    @Shadow
    private static Map<UUID, Tree> m_Trees;

    @Inject(method = "DestroyTree", at = @At(value = "INVOKE",
            target = "Ltreechopper/common/tree/Tree;GetM_Wood()Ljava/util/Set;"))
    private void packfixes$luckLogs(World world, EntityPlayer player, CallbackInfo ci) {
        Map<BlockPos, IBlockState> logs = new LinkedHashMap<>();
        for (BlockPos pos : m_Trees.get(player.getPersistentID()).GetM_Wood()) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock().isWood(world, pos)) logs.put(pos, state);
        }
        TreeLuck.dropExtraLogs(world, player, logs);
    }
}
