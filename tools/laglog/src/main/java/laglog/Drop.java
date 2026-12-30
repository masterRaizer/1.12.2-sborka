package laglog;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One finished TPS drop. */
final class Drop {
    static final String FREEZE = "freeze", GC = "gc", TICK = "tick";

    final long time, ms;
    final String kind, cause;
    /** cause and its share of the tick in percent */
    List<Map.Entry<String, Integer>> top = Collections.emptyList();
    List<Activity.Player> players = Collections.emptyList();

    Drop(long time, long ms, String kind, String cause) {
        this.time = time;
        this.ms = ms;
        this.kind = kind;
        this.cause = cause;
    }
}
