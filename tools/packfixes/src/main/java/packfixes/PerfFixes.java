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
    private static final java.util.Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Logs once per fix that it is working (proof that the mixin applied). */
    public static void working(String fix) {
        if (LOGGED.add(fix)) PackFixes.LOG.info("{} is active", fix);
    }

    private PerfFixes() {}
}
