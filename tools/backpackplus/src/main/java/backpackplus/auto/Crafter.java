package backpackplus.auto;

import backpackplus.Bags;
import backpackplus.BackpackPlus;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Carries out a plan in one go on the server thread. Everything is first played through with the real recipes on a list
 * of amounts; the backpack changes only after that, and is put back if the results do not fit.
 */
final class Crafter {
    enum Result { DONE, CHANGED, WRONG_RECIPE, NO_ROOM, TOO_BIG }

    /** Crafts that cannot be counted together (worn tools, mixed kinds). */
    private static final int MAX_SINGLE = 20_000;

    private static final class Stop extends RuntimeException {
        final Result result;

        Stop(Result result) {
            super(result.name(), null, false, false);
            this.result = result;
        }
    }

    private final Book book;
    private final EntityPlayer player;
    private final BackpackWrapper bag;
    private final Int2LongLinkedOpenHashMap counts;
    private final Int2LongLinkedOpenHashMap before;
    private final InventoryCrafting grid = new InventoryCrafting(new Container() {
        @Override
        public boolean canInteractWith(EntityPlayer who) {
            return true;
        }

        @Override
        public void onCraftMatrixChanged(net.minecraft.inventory.IInventory inventory) {}
    }, 3, 3);
    /** Tools in use, by the id they had in the backpack. */
    private final Int2ObjectOpenHashMap<List<ItemStack>> tools = new Int2ObjectOpenHashMap<>();
    private final Int2IntOpenHashMap renamed = new Int2IntOpenHashMap();
    private final List<ItemStack> made = new ArrayList<>();
    private float experience;
    private int singles;

    private Crafter(Book book, EntityPlayer player, BackpackWrapper bag) {
        this.book = book;
        this.player = player;
        this.bag = bag;
        this.before = new Stock(book, bag).counts;
        this.counts = new Int2LongLinkedOpenHashMap(this.before);
    }

    static Result run(Book book, EntityPlayer player, BackpackWrapper bag, Plan plan) {
        Crafter crafter = new Crafter(book, player, bag);
        ForgeHooks.setCraftingPlayer(player);
        try {
            for (int i = 0; i < plan.steps.size(); i++) {
                Plan.Step step = plan.steps.get(i);
                if (step.recipe.recipe == null) {
                    crafter.smelt(step);
                } else {
                    crafter.table(step);
                }
            }
            for (Int2LongMap.Entry fuel : plan.fuel.int2LongEntrySet()) {
                crafter.use(fuel.getIntKey(), fuel.getLongValue());
                int rest = book.left[fuel.getIntKey()];
                if (rest >= 0) {
                    crafter.counts.addTo(rest, fuel.getLongValue());
                }
            }
            for (List<ItemStack> open : crafter.tools.values()) {
                for (ItemStack tool : open) {
                    crafter.counts.addTo(book.intern(tool), 1);
                }
            }
            crafter.apply();
        } catch (Stop stop) {
            return stop.result;
        } finally {
            ForgeHooks.setCraftingPlayer(null);
        }
        crafter.tell();
        return Result.DONE;
    }

    /** What really came out where the book expected this item: a charged battery, a machine with settings. */
    private int real(int id, long count) {
        int other = this.renamed.getOrDefault(id, id);
        return other != id && this.counts.get(id) < count && this.counts.get(other) >= count ? other : id;
    }

    private void use(int id, long count) {
        long there = this.counts.get(id);
        if (there < count) {
            BackpackPlus.LOG.info("Autocrafter needs {} of {}, there is {}", count, this.book.protos[id], there);
            throw new Stop(Result.CHANGED);
        }
        this.counts.put(id, there - count);
    }

    private static Stop wrong(Book.Recipe recipe, String why) {
        recipe.bad = true;
        BackpackPlus.LOG.info("Autocrafter gives up on recipe {}: {}", recipe.recipe == null ? "furnace" : recipe.recipe.getRegistryName(), why);
        return new Stop(Result.WRONG_RECIPE);
    }

    private void smelt(Plan.Step step) {
        Plan.Taken taken = step.taken[0];
        for (int i = 0; i < taken.ids.size(); i++) {
            int id = taken.ids.getInt(i);
            long count = taken.counts.getLong(i);
            ItemStack out = FurnaceRecipes.instance().getSmeltingResult(this.book.protos[id].copy());
            if (out.isEmpty() || this.book.intern(out) != step.recipe.out || out.getCount() != step.recipe.outCount) {
                throw wrong(step.recipe, "other furnace result");
            }
            this.use(id, count);
            this.counts.addTo(step.recipe.out, count * out.getCount());
            this.experience += FurnaceRecipes.instance().getSmeltingExperience(out) * count * out.getCount();
            this.note(out, count * out.getCount());
        }
    }

    private void note(ItemStack out, long count) {
        this.made.add(ItemHandlerHelper.copyStackWithSize(out, (int) Math.min(Integer.MAX_VALUE, count)));
    }

    private void table(Plan.Step step) {
        Book.Recipe r = step.recipe;
        int n = r.places.length;
        int[] partOf = new int[n];
        int[] at = new int[r.parts.length];
        long[] used = new long[r.parts.length];
        ItemStack[] in = new ItemStack[n];
        for (int i = 0; i < n; i++) {
            partOf[i] = -1;
            for (int p = 0; p < r.parts.length; p++) {
                if (r.places[i] == r.parts[p]) {
                    partOf[i] = p;
                }
            }
        }
        ItemStack result = ItemStack.EMPTY;
        long total = 0;
        for (long left = step.crafts; left > 0; ) {
            long batch = left;
            boolean[] single = new boolean[r.parts.length];
            for (int p = 0; p < r.parts.length; p++) {
                Plan.Taken t = step.taken[p];
                int uses = r.eatsTools ? 0 : this.book.uses[t.ids.getInt(at[p])];
                long run = t.counts.getLong(at[p]) - used[p];
                if (uses > 0 && uses != Book.ENDLESS || run < r.amounts[p]) {
                    single[p] = true;
                    batch = 1;
                } else {
                    batch = Math.min(batch, run / r.amounts[p]);
                }
            }
            if (batch < left && ++this.singles > MAX_SINGLE) {
                throw new Stop(Result.TOO_BIG);
            }
            boolean[] tool = new boolean[n];
            int[] toolOf = new int[n];
            for (int i = 0; i < n; i++) {
                int p = partOf[i];
                in[i] = ItemStack.EMPTY;
                if (p < 0) {
                    continue;
                }
                Plan.Taken t = step.taken[p];
                int id = t.ids.getInt(at[p]);
                int uses = r.eatsTools ? 0 : this.book.uses[id];
                if (uses > 0 && uses != Book.ENDLESS) {
                    tool[i] = true;
                    List<ItemStack> open = this.tools.get(id);
                    if (open == null || open.isEmpty()) {
                        this.use(id, 1);
                        in[i] = this.book.protos[id].copy();
                    } else {
                        in[i] = open.remove(open.size() - 1);
                    }
                    toolOf[i] = id;
                } else {
                    if (uses == 0) {
                        id = this.real(id, batch);
                        this.use(id, batch);
                    } else if (this.counts.get(id) < r.amounts[p]) {
                        throw new Stop(Result.CHANGED);
                    }
                    in[i] = this.book.protos[id];
                }
                if (single[p]) {
                    this.advance(t, p, at, used, 1);
                }
            }
            for (int p = 0; p < r.parts.length; p++) {
                if (!single[p]) {
                    this.advance(step.taken[p], p, at, used, batch * r.amounts[p]);
                }
            }
            int width = this.lay(r, in);
            ItemStack out = r.recipe.getCraftingResult(this.grid).copy();
            ItemStack expected = this.book.protos[r.out];
            boolean same = !out.isEmpty() && out.getItem() == expected.getItem()
                && (out.getMetadata() == expected.getMetadata() || expected.isItemStackDamageable());
            if (!same || out.getCount() < r.outCount) {
                throw wrong(r, "result " + out + " for " + expected);
            }
            int came = this.book.intern(out);
            if (came != r.out) {
                this.renamed.put(r.out, came);
            }
            NonNullList<ItemStack> rest = r.recipe.getRemainingItems(this.grid);
            for (int i = 0; i < n; i++) {
                int slot = i / width * 3 + i % width;
                ItemStack back = slot < rest.size() ? rest.get(slot) : ItemStack.EMPTY;
                if (tool[i]) {
                    if (back.isEmpty() && this.lasting(in[i])) {
                        r.eatsTools = true;
                        throw new Stop(Result.CHANGED);
                    }
                    if (!back.isEmpty()) {
                        this.tools.computeIfAbsent(toolOf[i], k -> new ArrayList<>(1)).add(back.copy());
                    }
                } else if (partOf[i] >= 0 && !r.eatsTools && this.book.uses[this.book.intern(in[i])] == Book.ENDLESS) {
                    if (back.isEmpty() || back.getItem() != in[i].getItem()) {
                        if (back.isEmpty()) {
                            r.eatsTools = true;
                            throw new Stop(Result.CHANGED);
                        }
                        throw wrong(r, "tool turned into " + back);
                    }
                } else if (!back.isEmpty()) {
                    this.counts.addTo(this.book.intern(back), batch * back.getCount());
                }
            }
            this.counts.addTo(came, batch * out.getCount());
            result = out;
            total += batch * out.getCount();
            left -= batch;
        }
        this.note(result, total);
    }

    /** Should this tool have survived one more craft? */
    private boolean lasting(ItemStack tool) {
        int id = this.book.intern(tool);
        this.book.leftover(id);
        return this.book.uses[id] > 1;
    }

    private void advance(Plan.Taken t, int p, int[] at, long[] used, long by) {
        used[p] += by;
        if (used[p] >= t.counts.getLong(at[p]) && at[p] < t.ids.size() - 1) {
            used[p] -= t.counts.getLong(at[p]);
            at[p]++;
        }
    }

    /** Lays the items out in the grid so that the real recipe accepts them. Returns the width that worked. */
    private int lay(Book.Recipe r, ItemStack[] in) {
        // some mods fill the list of ingredients up to 3x3 and still report a smaller width
        for (int width : new int[] {r.width, 3, 2, 1}) {
            if (width <= 0 || in.length > width * 3) {
                continue;
            }
            this.grid.clear();
            for (int i = 0; i < in.length; i++) {
                this.grid.setInventorySlotContents(i / width * 3 + i % width, in[i].isEmpty() ? ItemStack.EMPTY : in[i].copy());
            }
            if (r.recipe.matches(this.grid, this.player.world)) {
                r.width = width;
                return width;
            }
        }
        throw wrong(r, "does not match: " + java.util.Arrays.toString(in));
    }

    private void apply() {
        List<ItemStack> snapshot = new ArrayList<>(this.bag.getSlots());
        for (int i = 0; i < this.bag.getSlots(); i++) {
            snapshot.add(this.bag.getStackInSlot(i).copy());
        }
        Int2LongLinkedOpenHashMap less = new Int2LongLinkedOpenHashMap();
        List<ItemStack> more = new ArrayList<>(), toPlayer = new ArrayList<>();
        for (Int2LongMap.Entry e : this.counts.int2LongEntrySet()) {
            long by = e.getLongValue() - this.before.get(e.getIntKey());
            if (by < 0) {
                less.put(e.getIntKey(), -by);
            }
            for (; by > 0; by -= Integer.MAX_VALUE) {
                more.add(ItemHandlerHelper.copyStackWithSize(this.book.protos[e.getIntKey()], (int) Math.min(by, Integer.MAX_VALUE)));
            }
        }
        for (int i = 0; i < this.bag.getSlots() && !less.isEmpty(); i++) {
            ItemStack stack = this.bag.getStackInSlot(i);
            int id = Stock.idOf(this.book, stack);
            long need = id < 0 ? 0 : less.get(id);
            if (need <= 0) {
                continue;
            }
            int take = (int) Math.min(need, stack.getCount());
            this.bag.getBackpackItemStackHandler().setStackInSlot(i,
                take == stack.getCount() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - take));
            if (take == need) {
                less.remove(id);
            } else {
                less.put(id, need - take);
            }
        }
        boolean fits = less.isEmpty();
        for (int i = 0; i < more.size() && fits; i++) {
            if (this.bag.getBackpackItemStackHandler().isItemValid(0, more.get(i))) {
                fits = Bags.insertAnyway(this.bag, more.get(i)).isEmpty();
            } else {
                // a backpack does not go into a backpack
                toPlayer.add(more.get(i));
            }
        }
        if (!fits) {
            for (int i = 0; i < snapshot.size(); i++) {
                if (!ItemStack.areItemStacksEqual(snapshot.get(i), this.bag.getStackInSlot(i))) {
                    this.bag.getBackpackItemStackHandler().setStackInSlot(i, snapshot.get(i));
                }
            }
            throw new Stop(less.isEmpty() ? Result.NO_ROOM : Result.CHANGED);
        }
        for (ItemStack stack : toPlayer) {
            while (!stack.isEmpty()) {
                ItemHandlerHelper.giveItemToPlayer(this.player, stack.splitStack(stack.getMaxStackSize()));
            }
        }
    }

    /** Statistics, advancements and experience, as after ordinary crafting. */
    private void tell() {
        try {
            this.grid.clear();
            for (ItemStack stack : this.made) {
                ItemStack copy = stack.copy();
                copy.onCrafting(this.player.world, this.player, copy.getCount());
                FMLCommonHandler.instance().firePlayerCraftingEvent(this.player, copy, this.grid);
            }
        } catch (RuntimeException e) {
            BackpackPlus.LOG.warn("A mod failed on a crafting event of the autocrafter", e);
        }
        int whole = (int) this.experience;
        if (this.player.world.rand.nextFloat() < this.experience - whole) {
            whole++;
        }
        if (whole > 0) {
            this.player.addExperience(whole);
        }
        this.player.openContainer.detectAndSendChanges();
    }
}
