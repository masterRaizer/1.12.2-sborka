package backpackplus.auto;

import backpackplus.BackpackPlus;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * The cheapest way to every item, down to the raw materials. The book alone knows the crafting table and the furnace;
 * the recipes of machines come from the player's client and only serve the list of what to get, nothing is made by them.
 */
final class Ways {
    private static final float NOWHERE = 1000;
    private static final int MAX_ROOTS = 40;

    private final Book book;
    private final Book.Recipe[] machines;
    /** Ingredients of the machine recipes, numbered after those of the book. */
    private final int[][] parts;
    /** Items the client was asked about and, for the ones the book has not priced, a price. */
    private final int[] asked;
    private final float[] found;
    /** Filled bucket by fluid. */
    final Int2IntOpenHashMap buckets;
    private final int first;
    private Book.Recipe[][] byOut;
    private float[] cost;
    private Book.Recipe[] best;
    private boolean[] plain;
    /** 0 = not known yet, 1 = rests on something nobody knows how to get, -1 = fine. */
    private byte[] doomed;
    private IntOpenHashSet known;

    /** Only the book. */
    Ways(Book book) {
        this(book, new Book.Recipe[0], new int[0][], new int[0], new float[0], new Int2IntOpenHashMap());
    }

    Ways(Book book, Book.Recipe[] machines, int[][] parts, int[] asked, float[] found, Int2IntOpenHashMap buckets) {
        this.book = book;
        this.machines = machines;
        this.parts = parts;
        this.asked = asked;
        this.found = found;
        this.buckets = buckets;
        this.first = book.ingredients.size();
    }

    /** Runs on the planner thread. */
    void settle() {
        if (this.cost != null) {
            return;
        }
        long start = System.nanoTime();
        int size = Math.max(this.book.cost.length, this.found.length);
        float[] leaf = Arrays.copyOf(this.found, size);
        System.arraycopy(this.book.cost, 0, leaf, 0, this.book.cost.length);
        this.cost = leaf.clone();
        this.best = new Book.Recipe[size];
        this.plain = new boolean[size];
        this.doomed = new byte[size];
        this.known = new IntOpenHashSet(this.asked);
        for (int id = 0; id < this.book.best.length; id++) {
            this.plain[id] = this.book.plain(id);
            if (this.plain[id]) {
                this.cost[id] = this.book.found(id);
            } else if (this.book.best[id] != null) {
                this.cost[id] = Float.POSITIVE_INFINITY;
            }
        }
        this.byOut = new Book.Recipe[size][];
        for (Book.Recipe r : this.machines) {
            Book.Recipe[] old = this.byOut[r.out];
            this.byOut[r.out] = old == null ? new Book.Recipe[1] : Arrays.copyOf(old, old.length + 1);
            this.byOut[r.out][this.byOut[r.out].length - 1] = r;
        }
        for (int id : this.asked) {
            this.cost[id] = Float.POSITIVE_INFINITY;
        }
        this.spread();
        // nobody makes it; then what is made only from itself; at last what rests on those two
        this.giveUp(leaf, id -> this.byOut[id] == null && !this.crafted(id));
        for (int root, n = 0; n < MAX_ROOTS && (root = this.root()) >= 0; n++) {
            this.giveUp(leaf, root);
            this.spread();
        }
        this.giveUp(leaf, id -> true);
        for (int id = 0; id < size; id++) {
            if (this.cost[id] == Float.POSITIVE_INFINITY) {
                this.cost[id] = 20;
            }
        }
        BackpackPlus.LOG.debug("Autocrafter: {} machine recipes sorted in {} ms", this.machines.length, (System.nanoTime() - start) / 1_000_000);
    }

    /**
     * Some things are made only from each other (a shard from nine pieces, a piece from a shard).
     * Returns the one that rests on the fewest others: it is in the circle itself, not above it. -1 = none.
     * One that the client was not asked about goes first: it may know a way out of the circle.
     */
    private int root() {
        IntOpenHashSet open = new IntOpenHashSet();
        for (int id : this.asked) {
            if (this.cost[id] == Float.POSITIVE_INFINITY) {
                this.below(id, Integer.MAX_VALUE, open);
            }
        }
        int at = -1, least = Integer.MAX_VALUE;
        for (int id : open) {
            int below = this.below(id, least, new IntOpenHashSet());
            if (below < least || below == least && this.rank(id) < this.rank(at)) {
                least = below;
                at = id;
            }
        }
        return at;
    }

    private int rank(int id) {
        return !this.known.contains(id) ? 0 : this.crafted(id) ? 2 : 1;
    }

    /** How many things without a price are under this one; stops counting above the limit. */
    private int below(int from, int limit, IntOpenHashSet seen) {
        IntArrayList todo = new IntArrayList();
        if (seen.add(from)) {
            todo.add(from);
        }
        while (!todo.isEmpty() && seen.size() <= limit) {
            int id = todo.removeInt(todo.size() - 1);
            for (Book.Recipe r : this.recipesOf(id)) {
                for (int part : r.parts) {
                    boolean open = !r.bad;
                    for (int item : this.part(part)) {
                        open &= this.cost[item] == Float.POSITIVE_INFINITY;
                    }
                    if (open) {
                        for (int item : this.part(part)) {
                            if (seen.add(item)) {
                                todo.add(item);
                            }
                        }
                    }
                }
            }
        }
        return seen.size();
    }

    private boolean crafted(int id) {
        return this.book.recipesFor(id).length > 0;
    }

    private void giveUp(float[] leaf, IntPredicate which) {
        for (int id : this.asked) {
            if (this.cost[id] == Float.POSITIVE_INFINITY && which.test(id)) {
                this.giveUp(leaf, id);
            }
        }
        this.spread();
    }

    /** This item has to be got as it is, the last choice when there is another way. */
    private void giveUp(float[] leaf, int id) {
        // a fluid is counted in thousandths
        this.cost[id] = leaf[id] < 1 ? NOWHERE / 1000 : NOWHERE;
        this.doomed[id] = 1;
    }

    private void spread() {
        for (int round = 0; round < 64; round++) {
            boolean changed = this.spread(this.book.recipes);
            changed |= this.spread(Arrays.asList(this.machines));
            if (!changed) {
                return;
            }
        }
    }

    private boolean spread(List<Book.Recipe> recipes) {
        boolean changed = false;
        for (Book.Recipe r : recipes) {
            float price = r.bad ? Float.POSITIVE_INFINITY : this.price(r) / r.outCount;
            if (price < this.cost[r.out] * 0.999F && !this.plain[r.out]) {
                this.cost[r.out] = price;
                this.best[r.out] = r;
                changed = true;
            }
        }
        return changed;
    }

    int[] part(int part) {
        return part < this.first ? this.book.ingredients.get(part) : this.parts[part - this.first];
    }

    float price(int id) {
        return id < this.cost.length ? this.cost[id] : 5;
    }

    int cheapest(int part) {
        int[] listed = this.part(part);
        int at = listed[0];
        for (int id : listed) {
            if (this.price(id) < this.price(at)) {
                at = id;
            }
        }
        return at;
    }

    private boolean doomed(int id) {
        if (id >= this.doomed.length) {
            return false;
        }
        if (this.doomed[id] == 0) {
            this.doomed[id] = -1;
            if (this.best[id] != null) {
                for (int part : this.best[id].parts) {
                    if (this.doomed(this.cheapest(part))) {
                        this.doomed[id] = 1;
                    }
                }
            }
        }
        return this.doomed[id] > 0;
    }

    /** null = the item itself has to be got, or the client may know a machine that makes it. */
    Book.Recipe best(int id) {
        return id >= this.best.length || !this.known.contains(id) && this.doomed(id) && !this.book.raw(id) ? null : this.best[id];
    }

    /** Price of one craft. */
    private float price(Book.Recipe r) {
        float sum = 0.06F;
        for (int i = 0; i < r.parts.length; i++) {
            float min = Float.POSITIVE_INFINITY;
            for (int id : this.part(r.parts[i])) {
                min = Math.min(min, this.cost[id] * (id < this.book.uses.length && this.book.uses[id] > 1 ? 0.1F : 1));
            }
            sum += min * r.amounts[i];
        }
        return sum;
    }

    private Book.Recipe[] recipesOf(int id) {
        Book.Recipe[] table = this.book.recipesFor(id), machine = this.byOut == null || id >= this.byOut.length ? null : this.byOut[id];
        Book.Recipe[] all = Arrays.copyOf(table, table.length + (machine == null ? 0 : machine.length));
        if (machine != null) {
            System.arraycopy(machine, 0, all, table.length, machine.length);
        }
        return all;
    }

    /** All recipes of an item, the cheapest for this amount first. */
    Book.Recipe[] recipesFor(int id, long items) {
        Book.Recipe[] all = this.recipesOf(id);
        if (all.length > 1) {
            Arrays.sort(all, (a, b) -> Float.compare(this.price(a) * Planner.crafts(a, items), this.price(b) * Planner.crafts(b, items)));
        }
        return all;
    }
}
