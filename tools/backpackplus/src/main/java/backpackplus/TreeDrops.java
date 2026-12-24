package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import packpatch.PickupAccess;

/**
 * TreeChopper and Dynamic Trees spawn drops without naming the player, so the base mod's instant pickup misses them.
 * While such a mod fells a tree the feller is remembered here and spawned items are offered to their backpacks.
 */
public final class TreeDrops {
    private static EntityPlayerMP feller;

    public static void begin(EntityLivingBase entity) {
        feller = Cfg.treeDrops && entity instanceof EntityPlayerMP && !(entity instanceof FakePlayer)
            && !((EntityPlayerMP) entity).capabilities.isCreativeMode ? (EntityPlayerMP) entity : null;
    }

    public static void end() {
        feller = null;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        feller = null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onJoin(EntityJoinWorldEvent event) {
        EntityPlayerMP player = feller;
        if (player == null || event.getWorld().isRemote || event.isCanceled()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof EntityItem) {
            ItemStack before = ((EntityItem) entity).getItem();
            ItemStack rest = offer(player, before);
            if (rest.isEmpty()) {
                event.setCanceled(true);
            } else if (rest.getCount() != before.getCount()) {
                ((EntityItem) entity).setItem(rest);
            }
        } else if (Loader.isModLoaded("dynamictrees")) {
            DynamicTreesCompat.offer(entity, player);
        }
    }

    /** Same rules as the base instant pickup: «Сбор» is on and the item passes the pickup filter. Returns the rest. */
    static ItemStack offer(EntityPlayerMP player, ItemStack stack) {
        ItemStack rest = stack;
        for (BackpackWrapper bag : instantBags(player)) {
            if (rest.isEmpty()) {
                break;
            }
            if (bag.canPickupItem(rest)) {
                rest = Bags.insert(bag, rest);
            }
        }
        if (rest != stack) {
            player.inventory.markDirty();
        }
        return rest;
    }

    static void offerAll(EntityPlayerMP player, List<ItemStack> stacks) {
        ListIterator<ItemStack> it = stacks.listIterator();
        while (it.hasNext()) {
            ItemStack before = it.next();
            ItemStack rest = offer(player, before);
            if (rest.isEmpty()) {
                it.remove();
            } else if (rest != before) {
                it.set(rest);
            }
        }
    }

    private static List<BackpackWrapper> instantBags(EntityPlayerMP player) {
        List<BackpackWrapper> out = new ArrayList<>(1);
        for (BackpackWrapper bag : Bags.of(player)) {
            if (PickupAccess.instant(bag)) {
                out.add(bag);
            }
        }
        return out;
    }
}
