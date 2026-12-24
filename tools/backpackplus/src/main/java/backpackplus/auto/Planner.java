package backpackplus.auto;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraftforge.fluids.Fluid;

/** Finds a chain of crafts for an order. Works on numbers only, so it runs outside the server thread. */
final class Planner {
    private static final int MAX_DEPTH = 40, MAX_WAYS = 24;

    private final Book book;
    private final Ways ways;
    private final Stock stock;
    private final long deadline;
    private int budget = 400_000;
    private boolean rough;

    /** Amounts by id; under ~id the uses left on tools that some step has already taken. */
    private final Int2LongOpenHashMap have;
    private final IntArrayList undoIds = new IntArrayList();
    private final LongArrayList undoCounts = new LongArrayList();
    private final List<Plan.Step> steps = new ArrayList<>();
    private final Int2LongOpenHashMap missing = new Int2LongOpenHashMap();
    /** Millibuckets taken from stored buckets, by fluid. */
    private final Int2LongOpenHashMap poured = new Int2LongOpenHashMap();
    private final IntOpenHashSet path = new IntOpenHashSet();
    /** Items that can be made from the present materials if amounts are ignored. */
    private final boolean[] reachable;

    Planner(Book book, Stock stock, long deadline) {
        this(book, book.ways(), stock, deadline);
    }

    Planner(Book book, Ways ways, Stock stock, long deadline) {
        this.book = book;
        this.ways = ways;
        ways.settle();
        this.stock = stock;
        this.deadline = deadline;
        this.have = new Int2LongOpenHashMap(stock.counts);
        this.reachable = this.reach();
    }

    Plan plan(int target, long count, int choice) {
        Book.Recipe[] all = Arrays.stream(this.book.recipesFor(target)).filter(r -> !r.bad).toArray(Book.Recipe[]::new);
        Plan plan = new Plan();
        plan.target = target;
        plan.count = count;
        plan.choices = all.length;
        plan.choice = choice;
        this.path.add(target);
        if (all.length == 0) {
            this.goal(null, target, count);
            this.write(plan);
            return plan;
        }
        int found = -1;
        if (choice >= 0 && choice < all.length) {
            if (this.attempt(all[choice], crafts(all[choice], count))) {
                found = choice;
            }
        } else {
            plan.choice = -1;
            for (Book.Recipe r : byPrice(all, count)) {
                if (this.partsReachable(r) && this.attempt(r, crafts(r, count))) {
                    found = Arrays.asList(all).indexOf(r);
                    break;
                }
            }
        }
        if (found < 0) {
            found = plan.choice >= 0 ? plan.choice : this.closest(all, target, count);
            // a fresh limit for the list of missing things
            this.budget = Math.max(this.budget, 100_000);
            this.goal(all[found], target, count);
        }
        plan.recipe = all[found];
        plan.choice = plan.choice < 0 ? -1 - found : found;
        this.write(plan);
        return plan;
    }

    /** Writes down what is missing for an order that cannot be crafted now. */
    private void goal(Book.Recipe table, int target, long count) {
        if (table == null || this.leadsBack(table, target)) {
            // an ingot from its own dust is no advice, a machine may make it from other things
            table = this.wayDown(target, count);
        }
        if (table == null) {
            this.missing.addTo(target, count);
        } else {
            this.craft(table, crafts(table, count), 0, false);
        }
    }

    private void write(Plan plan) {
        plan.steps.addAll(this.steps);
        this.missing.int2LongEntrySet().stream().sorted((a, b) -> Long.compare(b.getLongValue(), a.getLongValue()))
            .forEach(e -> plan.missing.put(e.getIntKey(), e.getLongValue()));
        this.fuel(plan);
        for (int id : plan.missing.keySet().toIntArray()) {
            long there = this.stock.counts.get(id) - this.have.get(id) + plan.fuel.get(id) + this.poured.get(id);
            if (there > 0) {
                plan.have.put(id, there);
            }
        }
        plan.rough = this.rough;
    }

    static long crafts(Book.Recipe r, long count) {
        return (count + r.outCount - 1) / r.outCount;
    }

    private static Book.Recipe[] byPrice(Book.Recipe[] all, long items) {
        if (all.length < 2) {
            return all;
        }
        Book.Recipe[] sorted = all.clone();
        Arrays.sort(sorted, (a, b) -> Float.compare(a.priceFor(items), b.priceFor(items)));
        return sorted;
    }

    /** The way to follow when there is not enough; null = the item itself has to be found. */
    private Book.Recipe wayDown(int id, long items) {
        // when the item is cheaper to find than to craft there is no way down
        if (this.ways.best(id) == null) {
            return null;
        }
        for (Book.Recipe r : this.ways.recipesFor(id, items)) {
            if (!r.bad && !this.leadsBack(r, id)) {
                return r;
            }
        }
        return null;
    }

    /** Would the way down from this recipe come to the item itself or to one that is being made? */
    private boolean leadsBack(Book.Recipe from, int id) {
        IntOpenHashSet seen = new IntOpenHashSet();
        IntArrayList todo = new IntArrayList();
        for (Book.Recipe r = from; r != null; ) {
            for (int part : r.parts) {
                int next = this.ways.cheapest(part);
                if (next == id || this.path.contains(next)) {
                    return true;
                }
                if (seen.add(next)) {
                    todo.add(next);
                }
            }
            r = null;
            while (r == null && !todo.isEmpty()) {
                int next = todo.removeInt(todo.size() - 1);
                r = this.ways.best(next);
            }
        }
        return false;
    }

    /** With several recipes the goal follows the one that already has more of its parts. */
    private int closest(Book.Recipe[] all, int target, long count) {
        int at = 0;
        float least = Float.POSITIVE_INFINITY;
        for (int i = 0; i < all.length; i++) {
            float price = 0;
            for (int p = 0; p < all[i].parts.length; p++) {
                if (!this.partReachable(all[i].parts[p])) {
                    price += this.ways.price(this.ways.cheapest(all[i].parts[p])) * all[i].amounts[p];
                }
            }
            price = price * crafts(all[i], count) + 0.001F * all[i].priceFor(count);
            if (this.leadsBack(all[i], target)) {
                // repainting asks for the very thing that was ordered
                price += 1_000_000;
            }
            if (price < least) {
                least = price;
                at = i;
            }
        }
        return at;
    }

    private void fuel(Plan plan) {
        for (Plan.Step step : plan.steps) {
            if (step.recipe.machine) {
                plan.machines = true;
            } else if (step.recipe.recipe == null) {
                plan.smelts += step.crafts;
            }
        }
        long ticks = plan.smelts * Stock.SMELT_TICKS;
        for (int[] fuel : this.stock.fuels) {
            long can = Math.max(0, this.have.get(fuel[0]));
            long take = Math.min(can, (ticks + fuel[1] - 1) / fuel[1]);
            if (take > 0) {
                plan.fuel.put(fuel[0], take);
                ticks -= take * fuel[1];
            }
            if (ticks <= 0) {
                return;
            }
        }
        if (ticks > 0) {
            plan.missing.addTo(this.book.coal, (ticks + 1599) / 1600);
        }
    }

    // ---- search

    private boolean attempt(Book.Recipe r, long crafts) {
        int mark = this.undoIds.size(), step = this.steps.size();
        if (this.craft(r, crafts, 0, true)) {
            return true;
        }
        this.rollback(mark, step);
        return false;
    }

    /** strict: fails at the first missing thing; otherwise writes it into the list of missing. */
    private boolean craft(Book.Recipe r, long crafts, int depth, boolean strict) {
        Plan.Taken[] taken = new Plan.Taken[r.parts.length];
        for (int i = 0; i < taken.length; i++) {
            taken[i] = new Plan.Taken();
            if (!this.take(r.parts[i], r.amounts[i], crafts, depth, strict, r.eatsTools, taken[i])) {
                return false;
            }
        }
        this.steps.add(new Plan.Step(r, crafts, taken));
        this.change(r.out, crafts * r.outCount);
        for (Plan.Taken t : taken) {
            for (int i = 0; i < t.ids.size(); i++) {
                int id = t.ids.getInt(i);
                int rest = id < this.stock.left.length ? this.stock.left[id] : -1;
                if (rest >= 0 && this.stock.uses[id] == 0 && !r.eatsTools) {
                    this.change(rest, t.counts.getLong(i));
                }
            }
        }
        return true;
    }

    private boolean take(int part, int amount, long crafts, int depth, boolean strict, boolean whole, Plan.Taken into) {
        if (--this.budget < 0 || (this.budget & 1023) == 0 && System.nanoTime() > this.deadline) {
            this.budget = Math.min(this.budget, 0);
            this.rough = true;
            if (strict) {
                return false;
            }
        }
        int[] listed = this.ways.part(part);
        IntArrayList extra = this.stock.extra.get(part);
        long need = amount * crafts;
        // 1. what is already there, the cheapest first
        IntArrayList present = new IntArrayList(4);
        for (int id : listed) {
            if (this.have.get(id) > 0 || this.have.get(~id) > 0) {
                present.add(id);
            }
        }
        for (int i = 0; extra != null && i < extra.size(); i++) {
            if (this.have.get(extra.getInt(i)) > 0 || this.have.get(~extra.getInt(i)) > 0) {
                present.add(extra.getInt(i));
            }
        }
        for (int i = 0; i < present.size() && need > 0; i++) {
            int at = i;
            for (int j = i + 1; j < present.size(); j++) {
                if (this.price(present.getInt(j)) < this.price(present.getInt(at))) {
                    at = j;
                }
            }
            int id = present.getInt(at);
            present.set(at, present.getInt(i));
            present.set(i, id);
            need -= this.takeStored(id, amount, need, depth, whole, into);
        }
        if (need <= 0) {
            return true;
        }
        // 2. made from what is there, several kinds may be mixed (oak and birch planks)
        if (depth < MAX_DEPTH) {
            IntArrayList ways = new IntArrayList(4);
            for (int id : listed) {
                if (this.isReachable(id) && this.book.recipesFor(id).length > 0 && !this.path.contains(id)) {
                    ways.add(id);
                }
            }
            for (int i = 0; i < Math.min(ways.size(), MAX_WAYS) && need > 0; i++) {
                int at = i;
                for (int j = i + 1; j < ways.size(); j++) {
                    if (this.price(ways.getInt(j)) < this.price(ways.getInt(at))) {
                        at = j;
                    }
                }
                int id = ways.getInt(at);
                ways.set(at, ways.getInt(i));
                ways.set(i, id);
                need -= this.make(id, amount, need, depth, whole, into);
            }
        }
        if (need <= 0) {
            return true;
        }
        if (strict) {
            return false;
        }
        // 3. not enough: go down the cheapest way to the raw materials
        int id = this.ways.cheapest(part);
        need = this.pour(id, need, into);
        if (need <= 0) {
            return true;
        }
        int uses = whole ? 0 : this.stock.uses[id];
        long items = uses == 0 ? need : uses == Book.ENDLESS ? amount : Math.max(amount, (need + uses - 1) / uses);
        Book.Recipe r = this.wayDown(id, items);
        if (r == null || this.path.contains(id) || depth >= MAX_DEPTH) {
            this.missing.addTo(id, items);
            this.change(id, items);
        } else {
            this.path.add(id);
            this.craft(r, crafts(r, items), depth + 1, false);
            this.path.remove(id);
        }
        // a tool stays for the next steps
        if (uses != Book.ENDLESS) {
            this.change(id, -items);
            if (uses > 0) {
                this.change(~id, items * uses - need);
            }
        }
        into.add(id, need);
        return true;
    }

    /** A fluid for a machine may stand in the backpack in buckets. Returns what is still needed. */
    private long pour(int fluid, long need, Plan.Taken into) {
        int bucket = this.ways.buckets.containsKey(fluid) ? this.ways.buckets.get(fluid) : -1;
        long there = bucket < 0 ? 0 : this.have.get(bucket);
        if (there <= 0) {
            return need;
        }
        long buckets = Math.min(there, (need + Fluid.BUCKET_VOLUME - 1) / Fluid.BUCKET_VOLUME), used = Math.min(need, buckets * Fluid.BUCKET_VOLUME);
        this.change(bucket, -buckets);
        this.change(fluid, buckets * Fluid.BUCKET_VOLUME - used);
        this.poured.addTo(fluid, used);
        into.add(fluid, used);
        return need - used;
    }

    /** Returns how many units of the need the stored item covers. */
    private long takeStored(int id, int amount, long need, int depth, boolean whole, Plan.Taken into) {
        long there = this.have.get(id);
        int uses = whole ? 0 : this.stock.uses[id];
        if (uses == Book.ENDLESS) {
            if (there < amount) {
                return 0;
            }
            into.add(id, need);
            return need;
        }
        if (uses > 0) {
            long open = this.have.get(~id);
            long items = Math.min(there, Math.max((Math.max(0, need - open) + uses - 1) / uses, amount - (open > 0 ? 1 : 0)));
            if (items + (open > 0 ? 1 : 0) < amount) {
                // this many have to lie in the grid at once
                return 0;
            }
            long units = Math.min(need, open + items * uses);
            this.change(id, -items);
            this.change(~id, items * uses - units);
            into.add(id, units);
            return units;
        }
        // tools and weapons only for the ordered thing itself, never for something in between
        if (depth > 0 && this.stock.fragile[id]) {
            return 0;
        }
        long take = Math.min(there, need);
        this.change(id, -take);
        into.add(id, take);
        return take;
    }

    private long make(int id, int amount, long need, int depth, boolean whole, Plan.Taken into) {
        int uses = whole ? 0 : this.stock.uses[id];
        long items = uses == 0 ? need : uses == Book.ENDLESS ? amount : Math.max(amount, (need + uses - 1) / uses);
        long made = 0;
        this.path.add(id);
        Book.Recipe[] all = byPrice(this.book.recipesFor(id), items);
        for (int i = 0; i < Math.min(all.length, MAX_WAYS) && made < items; i++) {
            Book.Recipe r = all[i];
            if (r.bad || !this.partsReachable(r)) {
                continue;
            }
            made += this.most(r, crafts(r, items - made), depth) * r.outCount;
        }
        this.path.remove(id);
        long got = Math.min(items, made);
        boolean useless = got <= 0 || uses > 0 && got < amount;
        // what was set aside and is not needed here goes back
        this.change(id, useless || uses == Book.ENDLESS ? made : made - got);
        if (useless) {
            return 0;
        }
        long units = uses == 0 ? got : uses == Book.ENDLESS ? need : Math.min(need, got * uses);
        if (uses > 0 && uses != Book.ENDLESS) {
            this.change(~id, got * uses - units);
        }
        into.add(id, units);
        return units;
    }

    /** Crafts as many as the materials allow, up to {@code want}. */
    private long most(Book.Recipe r, long want, int depth) {
        if (this.tryCraft(r, want, depth)) {
            return want;
        }
        if (want == 1 || !this.tryCraft(r, 1, depth)) {
            return 0;
        }
        long done = 1;
        // the first one is made, now add the biggest pieces that still fit
        for (long piece = Long.highestOneBit(want - 1); piece > 0; piece >>= 1) {
            if (done + piece <= want && this.tryCraft(r, piece, depth)) {
                done += piece;
            }
        }
        return done;
    }

    private boolean tryCraft(Book.Recipe r, long crafts, int depth) {
        int mark = this.undoIds.size(), step = this.steps.size();
        if (this.craft(r, crafts, depth + 1, true)) {
            // set aside, or the next piece could take it as its own material
            this.change(r.out, -crafts * r.outCount);
            return true;
        }
        this.rollback(mark, step);
        return false;
    }

    private void change(int id, long by) {
        long old = this.have.get(id);
        this.undoIds.add(id);
        this.undoCounts.add(old);
        this.have.put(id, old + by);
    }

    private void rollback(int mark, int step) {
        for (int i = this.undoIds.size() - 1; i >= mark; i--) {
            this.have.put(this.undoIds.getInt(i), this.undoCounts.getLong(i));
        }
        this.undoIds.size(mark);
        this.undoCounts.size(mark);
        this.steps.subList(step, this.steps.size()).clear();
    }

    // ---- prices and reachability

    private float price(int id) {
        return id < this.book.cost.length ? this.book.cost[id] : 5;
    }

    private boolean isReachable(int id) {
        return id < this.reachable.length && this.reachable[id];
    }

    private boolean partReachable(int part) {
        if (this.stock.extra.containsKey(part)) {
            return true;
        }
        for (int id : this.book.ingredients.get(part)) {
            if (this.isReachable(id)) {
                return true;
            }
        }
        return false;
    }

    private boolean partsReachable(Book.Recipe r) {
        for (int part : r.parts) {
            if (!this.partReachable(part)) {
                return false;
            }
        }
        return true;
    }

    private boolean[] reach() {
        boolean[] out = new boolean[this.stock.fragile.length];
        for (int id : this.stock.counts.keySet().toIntArray()) {
            out[id] = true;
        }
        // buckets come back empty
        for (int id : this.stock.counts.keySet().toIntArray()) {
            if (this.stock.left[id] >= 0) {
                out[this.stock.left[id]] = true;
            }
        }
        boolean[] parts = new boolean[this.book.ingredients.size()];
        for (int part : this.stock.extra.keySet().toIntArray()) {
            parts[part] = true;
        }
        for (int round = 0; round < MAX_DEPTH; round++) {
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i]) {
                    for (int id : this.book.ingredients.get(i)) {
                        if (out[id]) {
                            parts[i] = true;
                            break;
                        }
                    }
                }
            }
            boolean changed = false;
            for (Book.Recipe r : this.book.recipes) {
                if (out[r.out] || r.bad) {
                    continue;
                }
                boolean can = true;
                for (int part : r.parts) {
                    can &= parts[part];
                }
                if (can) {
                    out[r.out] = true;
                    changed = true;
                    if (this.stock.left[r.out] >= 0) {
                        out[this.stock.left[r.out]] = true;
                    }
                }
            }
            if (!changed) {
                break;
            }
        }
        return out;
    }
}
