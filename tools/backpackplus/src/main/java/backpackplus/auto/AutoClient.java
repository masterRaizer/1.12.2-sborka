package backpackplus.auto;

import java.util.function.Predicate;

/** The last answers of the server. Free of client classes, so the packet handler loads everywhere. */
public final class AutoClient {
    private static final int HOLD_TICKS = 100;

    /** For the open window. */
    public static Net.Reply view = new Net.Reply();
    /** The goal shown on the screen, null = none. */
    public static Net.Reply goal;
    /** Grows with every answer. */
    public static int version;
    /** Looks up the missing items; true = the server will soon answer better. */
    public static Predicate<Net.Reply> expand = reply -> false;
    public static Runnable forget = () -> {};
    /** An answer that still names things made in machines. */
    private static Net.Reply held;
    private static int hold;

    private AutoClient() {}

    static void accept(Net.Reply reply) {
        if (reply.state == Net.PLAN && expand.test(reply)) {
            if (hold == 0) {
                hold = HOLD_TICKS;
            }
            held = reply;
            return;
        }
        show(reply);
    }

    private static void show(Net.Reply reply) {
        held = null;
        hold = 0;
        if (reply.slot >= 0) {
            view = reply;
        }
        if (reply.goal) {
            goal = reply;
        } else if (reply.slot < 0 || reply.state == Net.NOTHING) {
            goal = null;
        }
        version++;
    }

    /** Better a rough list than none. */
    public static void tick() {
        if (hold > 0 && --hold == 0 && held != null) {
            show(held);
        }
    }

    /** JEI had nothing to add, so no better answer will come. */
    public static void settled() {
        if (held != null) {
            show(held);
        }
    }

    public static void reset() {
        held = null;
        hold = 0;
        view = new Net.Reply();
        goal = null;
        version++;
        forget.run();
    }
}
