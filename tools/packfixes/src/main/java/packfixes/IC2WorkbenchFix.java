package packfixes;

import net.minecraftforge.fml.common.FMLCommonHandler;

/**
 * IC2 industrial workbench (ic2:te 88): on the client every grid slot the server syncs on open runs a full
 * search over all crafting recipes of the pack (the 3x3 grid, plus the hammer and cutter side grids), about
 * 10-14 searches per open, which freezes the game. Vanilla workbenches only search on the server and send the
 * result slot to the client. With this fix the IC2 workbench does the same: the client skips the search and
 * shows the result the server sends. The server is unchanged, so crafting works exactly as before.
 */
public final class IC2WorkbenchFix {

    /** config fixes/ic2WorkbenchNoClientRecipeSearch */
    public static volatile boolean enabled = true;
    /** config debug/ic2WorkbenchTiming: log every recipe search of the workbench on the client with its time */
    public static volatile boolean timing = false;

    private static long start;
    private static int skipped;

    private IC2WorkbenchFix() {}

    /** true: the caller must skip the recipe search (only on the client side thread) */
    public static boolean skip(String where) {
        if (!isClient()) return false;
        if (enabled) {
            if (timing) PackFixes.LOG.info("IC2 workbench: skipped client recipe search #{} ({})", ++skipped, where);
            return true;
        }
        if (timing) start = System.nanoTime();
        return false;
    }

    public static void done(String where) {
        if (timing && !enabled && isClient()) {
            PackFixes.LOG.info("IC2 workbench: client recipe search ({}) took {} ms", where,
                    String.format("%.1f", (System.nanoTime() - start) / 1e6));
        }
    }

    private static boolean isClient() {
        return FMLCommonHandler.instance().getEffectiveSide().isClient();
    }
}
