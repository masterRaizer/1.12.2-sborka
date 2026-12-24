package backpackplus.auto;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;

/** What the client of one player told about machines. JEI, the only one who knows them all, lives on the client. */
final class Machines {
    private static final int MAX_HINTS = 1500;
    private static final String FLUID = "bpFluid";

    private final List<Net.Hint> hints = new ArrayList<>();
    private Book book;
    private int read;
    private final List<Book.Recipe> recipes = new ArrayList<>();
    private final List<int[]> parts = new ArrayList<>();
    private final IntOpenHashSet asked = new IntOpenHashSet();
    private final Int2IntOpenHashMap buckets = new Int2IntOpenHashMap();
    private Ways ways;

    /** One millibucket as an item, so that fluids are counted like everything else. */
    static ItemStack fluid(Fluid fluid) {
        ItemStack stack = new ItemStack(Items.BUCKET);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(FLUID, fluid.getName());
        stack.setTagCompound(tag);
        return stack;
    }

    static Fluid fluidOf(ItemStack stack) {
        return stack.getItem() == Items.BUCKET && stack.hasTagCompound() ? FluidRegistry.getFluid(stack.getTagCompound().getString(FLUID)) : null;
    }

    boolean add(List<Net.Hint> more) {
        int old = this.hints.size();
        for (Net.Hint hint : more) {
            if (this.hints.size() < MAX_HINTS) {
                this.hints.add(hint);
            }
        }
        return this.hints.size() > old;
    }

    /** On the server thread, before the stock is read. */
    Ways ways(Book now) {
        if (this.book != now) {
            this.book = now;
            this.read = 0;
            this.recipes.clear();
            this.parts.clear();
            this.asked.clear();
            this.buckets.clear();
            this.ways = now.ways();
        }
        if (this.read < this.hints.size()) {
            while (this.read < this.hints.size()) {
                this.read(this.hints.get(this.read++));
            }
            this.ways = new Ways(now, this.recipes.toArray(new Book.Recipe[0]), this.parts.toArray(new int[0][]), this.asked.toIntArray(),
                now.prices(), new Int2IntOpenHashMap(this.buckets));
        }
        return this.ways;
    }

    private void read(Net.Hint hint) {
        int out = this.id(hint.out);
        if (out < 0 || this.book.raw(out) || !this.asked.add(out)) {
            return;
        }
        for (Net.Way way : hint.ways) {
            Book.Recipe r = new Book.Recipe();
            r.machine = true;
            r.out = out;
            r.outCount = Math.max(1, way.count);
            IntArrayList parts = new IntArrayList(), amounts = new IntArrayList();
            boolean good = !way.parts.isEmpty();
            for (Net.Part part : way.parts) {
                int[] ids = part.stacks.stream().mapToInt(this::id).filter(id -> id >= 0).distinct().toArray();
                // an item made from itself is a way to charge, paint or multiply it
                good &= ids.length > 0 && !Stock.contains(ids, out);
                parts.add(this.book.ingredients.size() + this.parts.size());
                this.parts.add(ids);
                amounts.add(Math.max(1, part.amount));
            }
            if (good) {
                r.parts = parts.toIntArray();
                r.amounts = amounts.toIntArray();
                this.recipes.add(r);
            }
        }
    }

    private int id(ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        Fluid fluid = fluidOf(stack);
        int id = this.book.price(stack, fluid);
        if (fluid != null && !this.buckets.containsKey(id)) {
            ItemStack bucket = FluidUtil.getFilledBucket(new FluidStack(fluid, Fluid.BUCKET_VOLUME));
            this.buckets.put(id, bucket.isEmpty() ? -1 : this.book.intern(bucket));
        }
        return id;
    }
}
