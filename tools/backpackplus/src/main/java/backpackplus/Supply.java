package backpackplus;

import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.item.BackpackItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Refills an emptied hand: first from the inventory, then from the backpack. */
public final class Supply {
    /** Quark swaps broken tools on the next tick, it goes first. */
    private static final int TOOL_DELAY = 2;
    private final Map<EntityPlayer, Track[]> tracks = new WeakHashMap<>();

    private static final class Track {
        Item item;
        int meta;
        NBTTagCompound tag;
        boolean tool;
        int count;
        int total;
        int slot;
        int wait;

        void clear() {
            this.item = null;
            this.tag = null;
            this.wait = 0;
        }

        /** Same thing to hold: tools by item only, the rest also by subtype and data. */
        boolean same(ItemStack stack) {
            if (stack.isEmpty() || stack.getItem() != this.item) {
                return false;
            }
            return this.tool || stack.getMetadata() == this.meta
                && (this.tag == null ? !stack.hasTagCompound() : this.tag.equals(stack.getTagCompound()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onToss(ItemTossEvent event) {
        Track[] pair = this.tracks.get(event.getPlayer());
        if (pair != null) {
            pair[0].clear();
            pair[1].clear();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote || player instanceof FakePlayer) {
            return;
        }
        Track[] pair = this.tracks.computeIfAbsent(player, p -> new Track[] {new Track(), new Track()});
        boolean idle = player.isDead || player.getHealth() <= 0 || player.isCreative() || player.isSpectator()
            || player.openContainer != player.inventoryContainer;
        for (EnumHand hand : EnumHand.values()) {
            Track track = pair[hand.ordinal()];
            if (idle) {
                track.clear();
            } else {
                this.update(player, hand, track);
            }
        }
    }

    private void update(EntityPlayer player, EnumHand hand, Track track) {
        ItemStack held = player.getHeldItem(hand);
        int slot = hand == EnumHand.MAIN_HAND ? player.inventory.currentItem : -1;
        if (held.isEmpty()) {
            if (track.item != null && track.slot == slot) {
                if (track.wait == 0) {
                    // moved elsewhere, not used up: the item is still somewhere on the player
                    if (track.total - this.total(player, track) < track.count) {
                        track.clear();
                        return;
                    }
                    track.wait = track.tool ? TOOL_DELAY : 0;
                    if (track.wait > 0) {
                        return;
                    }
                } else if (--track.wait > 0) {
                    return;
                }
                refill(player, hand, track);
            }
            track.clear();
            return;
        }
        track.item = held.getItem();
        track.meta = held.getMetadata();
        track.tag = held.getTagCompound();
        track.tool = held.isItemStackDamageable();
        track.count = held.getCount();
        track.slot = slot;
        track.wait = 0;
        track.total = this.total(player, track);
    }

    private int total(EntityPlayer player, Track track) {
        ItemStack cursor = player.inventory.getItemStack();
        int total = track.same(cursor) ? cursor.getCount() : 0;
        for (Slot slot : player.inventoryContainer.inventorySlots) {
            ItemStack stack = slot.getStack();
            if (track.same(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void refill(EntityPlayer player, EnumHand hand, Track track) {
        ItemStack sample = new ItemStack(track.item, 1, track.tool ? 0 : track.meta);
        if (sample.getItem() instanceof BackpackItem) {
            return;
        }
        if (track.tag != null) {
            sample.setTagCompound(track.tag.copy());
        }
        for (BackpackWrapper bag : Bags.of(player)) {
            for (SupplyUpgradeWrapper supply : Bags.supplies(bag)) {
                if (supply.hand && supply.accepts(sample)) {
                    ItemStack found = fromInventory(player, track);
                    if (found.isEmpty()) {
                        found = fromBags(player, track);
                    }
                    if (!found.isEmpty()) {
                        player.setHeldItem(hand, found);
                        player.inventory.markDirty();
                    }
                    return;
                }
            }
        }
    }

    private static ItemStack fromInventory(EntityPlayer player, Track track) {
        for (int i = 9; i < player.inventory.mainInventory.size(); i++) {
            ItemStack stack = player.inventory.mainInventory.get(i);
            if (track.same(stack)) {
                player.inventory.mainInventory.set(i, ItemStack.EMPTY);
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Only backpacks that have the upgrade give items away. */
    private static ItemStack fromBags(EntityPlayer player, Track track) {
        ItemStack out = ItemStack.EMPTY;
        for (BackpackWrapper bag : Bags.of(player)) {
            for (SupplyUpgradeWrapper supply : Bags.supplies(bag)) {
                for (int i = 0; i < bag.getSlots(); i++) {
                    ItemStack stack = bag.getStackInSlot(i);
                    if (!supply.hand || !track.same(stack) || !supply.accepts(stack)
                        || !out.isEmpty() && !ItemStack.areItemStackTagsEqual(out, stack)) {
                        continue;
                    }
                    ItemStack part = bag.getBackpackItemStackHandler().extractItem(i, stack.getMaxStackSize() - out.getCount(), false);
                    if (out.isEmpty()) {
                        out = part.copy();
                    } else {
                        out.grow(part.getCount());
                    }
                    if (out.getCount() >= out.getMaxStackSize()) {
                        return out;
                    }
                }
            }
        }
        return out;
    }

    // Effortless Building

    private static boolean isBlock(ItemStack stack, Block block) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemBlock && ((ItemBlock) stack.getItem()).getBlock() == block;
    }

    /** The live stack inside the backpack: the building mod takes blocks from it by shrinking it. */
    public static ItemStack findBlock(EntityPlayer player, Block block) {
        for (BackpackWrapper bag : Bags.of(player)) {
            if (!Bags.supplies(bag).isEmpty()) {
                for (int i = 0; i < bag.getSlots(); i++) {
                    if (isBlock(bag.getStackInSlot(i), block)) {
                        return bag.getStackInSlot(i);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static int countBlocks(EntityPlayer player, Block block) {
        long total = 0;
        for (BackpackWrapper bag : Bags.of(player)) {
            if (!Bags.supplies(bag).isEmpty()) {
                for (int i = 0; i < bag.getSlots(); i++) {
                    if (isBlock(bag.getStackInSlot(i), block)) {
                        total += bag.getStackInSlot(i).getCount();
                    }
                }
            }
        }
        return (int) Math.min(total, Integer.MAX_VALUE / 2);
    }
}
