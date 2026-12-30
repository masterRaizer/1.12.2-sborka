package joinguard;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Walks a copy of the tracked entities, so that an entity that appears during the walk does not stop the server with
 * ConcurrentModificationException. The new entity needs no visit: EntityTracker.track already sends it to the players.
 * An entity removed during the walk is skipped, otherwise the client would get an entity that never disappears.
 */
public final class SafeEntries<T> implements Iterator<T> {
    private static final Logger LOG = LogManager.getLogger("joinguard");
    private static final int MAX_REPORTS = 20;
    /** The collections being walked right now (one per world), innermost first. */
    private static final Deque<Collection<?>> WALKS = new ArrayDeque<>();
    private static int reports;

    private final Collection<T> live;
    private final Object[] copy;
    private int at;
    private T next;
    private boolean finished;

    public SafeEntries(Collection<T> live) {
        this.live = live;
        this.copy = live.toArray();
        WALKS.push(live);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean hasNext() {
        while (next == null && at < copy.length) {
            T candidate = (T) copy[at++];
            if (live.contains(candidate)) next = candidate;
        }
        if (next == null && !finished) {
            finished = true;
            WALKS.pop();
        }
        return next != null;
    }

    @Override
    public T next() {
        if (!hasNext()) throw new NoSuchElementException();
        T result = next;
        next = null;
        return result;
    }

    /** Main thread only. Names whoever changes the list during a walk: without this mod the server stops there. */
    public static void changed(Collection<?> entries, String what, Object entity) {
        for (Collection<?> walked : WALKS) {
            if (walked == entries) {
                report(what + " during a walk over the tracked entities", entity);
                return;
            }
        }
    }

    public static synchronized void report(String what, Object entity) {
        if (reports >= MAX_REPORTS) return;
        reports++;
        LOG.warn("Entity {} ({}): {}. Without joinguard the server can stop here; the stack shows who did it",
                entity, entity.getClass().getName(), what, new Throwable("not a crash, only a trace"));
    }
}
