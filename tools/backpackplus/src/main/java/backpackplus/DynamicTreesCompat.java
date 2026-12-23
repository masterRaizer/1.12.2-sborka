package backpackplus;

import com.ferreusveritas.dynamictrees.entities.EntityFallingTree;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

/** A falling tree carries its drops and throws them only on landing: they are offered at the moment of felling. */
final class DynamicTreesCompat {
    private DynamicTreesCompat() {}

    static void offer(Entity entity, EntityPlayerMP player) {
        if (!(entity instanceof EntityFallingTree)) {
            return;
        }
        EntityFallingTree tree = (EntityFallingTree) entity;
        List<ItemStack> wood = new ArrayList<>(tree.getPayload());
        TreeDrops.offerAll(player, wood);
        tree.getPayload().clear();
        tree.getPayload().addAll(wood);
        if (tree.getDestroyData() != null) {
            tree.getDestroyData().leavesDrops.removeIf(drop -> {
                ItemStack rest = TreeDrops.offer(player, drop.stack);
                if (!rest.isEmpty() && rest != drop.stack) {
                    drop.stack.setCount(rest.getCount());
                }
                return rest.isEmpty();
            });
        }
    }
}
