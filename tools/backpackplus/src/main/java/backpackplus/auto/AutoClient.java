package backpackplus.auto;

/** The last answers of the server. Free of client classes, so the packet handler loads everywhere. */
public final class AutoClient {
    /** For the open window. */
    public static Net.Reply view = new Net.Reply();
    /** The goal shown on the screen, null = none. */
    public static Net.Reply goal;
    /** Grows with every answer. */
    public static int version;

    private AutoClient() {}

    static void accept(Net.Reply reply) {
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

    public static void reset() {
        view = new Net.Reply();
        goal = null;
        version++;
    }
}
