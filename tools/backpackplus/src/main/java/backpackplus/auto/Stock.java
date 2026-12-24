package backpackplus.auto;

import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.oredict.OreDictionary;

/** What lies in a backpack at one moment, made on the server thread and then only read. */
final class Stock {
    static final int SMELT_TICKS = 200;

    final Int2LongLinkedOpenHashMap counts = new Int2LongLinkedOpenHashMap();
    /** Stored items an ingredient takes besides the listed ones (worn tools and the like). */
    final Int2ObjectOpenHashMap<IntArrayList> extra = new Int2ObjectOpenHashMap<>();
    /** Fuels in the order they are burnt: id, ticks. */
    final List<int[]> fuels = new ArrayList<>();
    final int[] left, uses;
    final boolean[] fragile;
    final ItemStack[] protos;
    long hash;

    Stock(Book book, BackpackWrapper bag) {
        for (int slot = 0; slot < bag.getSlots(); slot++) {
            ItemStack stack = bag.getStackInSlot(slot);
            int id = idOf(book, stack);
            if (id >= 0) {
                this.counts.addTo(id, stack.getCount());
            }
        }
        this.hash = hash(bag);
        for (int id : this.counts.keySet().toIntArray()) {
            book.leftover(id);
            ItemStack proto = book.protos[id];
            for (int part : book.extraOf.computeIfAbsent(id, k -> extraOf(book, k))) {
                this.extra.computeIfAbsent(part, k -> new IntArrayList()).add(id);
            }
            int rank = fuelRank(proto);
            if (rank > 0) {
                int burn = TileEntityFurnace.getItemBurnTime(proto);
                if (burn > 0) {
                    this.fuels.add(new int[] {id, burn, rank});
                }
            }
        }
        this.fuels.sort((a, b) -> Integer.compare(a[2], b[2]));
        this.left = book.left;
        this.uses = book.uses;
        this.protos = book.protos;
        // the same arrays: ids above their length do not occur in this stock
        this.fragile = new boolean[book.size];
        for (int id : this.counts.keySet().toIntArray()) {
            this.fragile[id] = book.protos[id].isItemStackDamageable() && book.recipesFor(id).length > 0;
        }
    }

    private static int[] extraOf(Book book, int id) {
        IntArrayList out = new IntArrayList(0), parts = book.ingredientsOf.get(book.protos[id].getItem());
        for (int i = 0; parts != null && i < parts.size(); i++) {
            int part = parts.getInt(i);
            if (!contains(book.ingredients.get(part), id) && sameTag(book, part, book.protos[id]) && book.fits(part, book.protos[id])) {
                out.add(part);
            }
        }
        return out.toIntArray();
    }

    /** Items that carry something more than their type (a filled backpack, a named sword) are never touched. */
    static int idOf(Book book, ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        int id = book.intern(stack);
        return ItemHandlerHelper.canItemStacksStack(book.protos[id], stack) ? id : book.protos[id].getMaxStackSize() == 1 && same(book.protos[id], stack) ? id : -1;
    }

    private static boolean same(ItemStack proto, ItemStack stack) {
        return ItemStack.areItemStackTagsEqual(proto, stack) && proto.areCapsCompatible(stack);
    }

    private static boolean sameTag(Book book, int part, ItemStack stored) {
        NBTTagCompound tag = stored.getTagCompound();
        if (tag == null) {
            return true;
        }
        for (int id : book.ingredients.get(part)) {
            if (book.protos[id].getItem() == stored.getItem() && tag.equals(book.protos[id].getTagCompound())) {
                return true;
            }
        }
        // a crafting tool may keep its state in NBT
        return stored.isItemStackDamageable() && stored.getItem().hasContainerItem(stored);
    }

    static boolean contains(int[] list, int id) {
        for (int i : list) {
            if (i == id) {
                return true;
            }
        }
        return false;
    }

    /** 0 = never burnt by the autocrafter: only real fuels, then wood. */
    private static int fuelRank(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.COAL) {
            return stack.getMetadata() == 1 ? 1 : 2;
        }
        if (item == Item.getItemFromBlock(Blocks.COAL_BLOCK)) {
            return 3;
        }
        if (item == Items.BLAZE_ROD) {
            return 5;
        }
        if (item == Items.LAVA_BUCKET) {
            return 4;
        }
        for (int ore : OreDictionary.getOreIDs(stack)) {
            switch (OreDictionary.getOreName(ore)) {
                case "fuelCoke": case "blockCharcoal": case "blockFuelCoke":
                    return 3;
                case "stickWood": case "treeSapling":
                    return 6;
                case "plankWood":
                    return 7;
                case "logWood":
                    return 8;
                default:
            }
        }
        return 0;
    }

    static long hash(BackpackWrapper bag) {
        long hash = 1;
        for (int slot = 0; slot < bag.getSlots(); slot++) {
            ItemStack stack = bag.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                // the place does not matter
                hash += ((System.identityHashCode(stack.getItem()) * 31L + stack.getMetadata()) * 0x9E3779B97F4A7C15L ^ 0x5bd1e995L) * stack.getCount();
            }
        }
        return hash;
    }
}
