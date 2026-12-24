package packfixes;

import java.util.HashMap;
import java.util.Map;

/** Keeps /rtp and /rtpd (RandomTP) inside the part of each dimension that is already generated. */
public final class RtpLimit {
    /** Dimension id to the largest |x| and |z|. Dimensions that are not listed stay unlimited. */
    private static volatile Map<Integer, Integer> limits = new HashMap<>();

    /** Reads "dimension=blocks" lines; a broken line is reported and skipped. */
    static void load(String[] lines) {
        Map<Integer, Integer> parsed = new HashMap<>();
        for (String line : lines) {
            String[] parts = line.split("=");
            try {
                int blocks = Integer.parseInt(parts[1].trim());
                if (blocks > 0) parsed.put(Integer.parseInt(parts[0].trim()), blocks);
            } catch (RuntimeException e) {
                PackFixes.LOG.warn("randomTeleportLimits: \"{}\" is not dimension=blocks, skipped", line);
            }
        }
        limits = parsed;
    }

    /** RandomTP picks between a negative lower and a positive upper edge, so both can be clamped on their own. */
    public static int clamp(int edge, int dimension) {
        Integer limit = limits.get(dimension);
        if (limit == null) return edge;
        PerfFixes.working("randomTeleportLimits");
        return Math.max(-limit, Math.min(limit, edge));
    }

    private RtpLimit() {}
}
