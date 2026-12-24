package backpackplus.auto;

import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;

/** The whole chain: what is crafted in which order and what is missing. */
final class Plan {
    static final class Step {
        final Book.Recipe recipe;
        final long crafts;
        /** For every distinct ingredient: which items go in, in order. */
        final Taken[] taken;

        Step(Book.Recipe recipe, long crafts, Taken[] taken) {
            this.recipe = recipe;
            this.crafts = crafts;
            this.taken = taken;
        }
    }

    static final class Taken {
        final IntArrayList ids = new IntArrayList(2);
        final LongArrayList counts = new LongArrayList(2);

        void add(int id, long count) {
            int last = this.ids.size() - 1;
            if (last >= 0 && this.ids.getInt(last) == id) {
                this.counts.set(last, this.counts.getLong(last) + count);
            } else {
                this.ids.add(id);
                this.counts.add(count);
            }
        }
    }

    int target;
    long count;
    /** Chosen recipe of the target, its number and how many there are. */
    Book.Recipe recipe;
    int choice, choices;
    final List<Step> steps = new ArrayList<>();
    final Int2LongLinkedOpenHashMap missing = new Int2LongLinkedOpenHashMap();
    /** How much of a missing item is already there. */
    final Int2LongLinkedOpenHashMap have = new Int2LongLinkedOpenHashMap();
    /** Some step needs a machine, so the backpack alone cannot finish the order. */
    boolean machines;
    final Int2LongLinkedOpenHashMap fuel = new Int2LongLinkedOpenHashMap();
    long smelts;
    /** The search was cut short, a cheaper way may exist. */
    boolean rough;

    boolean enough() {
        return this.missing.isEmpty() && !this.machines && this.recipe != null;
    }
}
