package packfixes;

/** Flags of the performance fixes (config category "performance"). */
public final class PerfFixes {
    /** RadEnchants: build the enchantment name text once instead of String.format on every call. */
    public static volatile boolean radEnchantsNameCache = true;
    /** Server: no mob-spawn entity counting in worlds without players (same result, less work). */
    public static volatile boolean spawnerSkipEmptyWorlds = true;
    /** Draconic Evolution: no copying of armor and baubles per block when its armor is not worn. */
    public static volatile boolean draconicBreakSpeed = true;
    public static boolean questItemCheck = true;
    /** RadEnchants: Haven looks for its wearers in loaded chunks only. */
    public static volatile boolean havenLoadedChunks = true;
    /** Tinkers Overdrive: area mining takes only what is left of the tick. */
    public static volatile boolean areaMiningTimeLeft = false;
    private static final long TICK_NANOS = 44_000_000L;

    /** Time for area mining in this tick, between the base share and what the tool speed earned. */
    public static long areaMiningTime(long base, long wanted) {
        if (!areaMiningTimeLeft || wanted <= base) return Math.max(base, wanted);
        working("areaMiningTimeLeft");
        long left = TICK_NANOS - (System.nanoTime() - DigWatch.tickStart);
        return Math.max(base, Math.min(wanted, left));
    }

    private static final java.util.Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Logs once per fix that it is working (proof that the mixin applied). */
    public static void working(String fix) {
        if (LOGGED.add(fix)) PackFixes.LOG.info("{} is active", fix);
    }

    private PerfFixes() {}
}
