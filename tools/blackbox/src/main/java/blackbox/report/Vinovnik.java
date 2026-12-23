package blackbox.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds which mods appear in a stack trace. */
public final class Vinovnik {
    private Vinovnik() {}

    /** "at a.b.C.m(File.java:1)", and "j a.b.C.m()V+1" / "J 12 C2 a.b.C.m()V" from hs_err files. */
    private static final Pattern FRAME = Pattern.compile("(?:^|\\s)(?:at|[jJ])\\s+(?:\\d+%?\\s+(?:C1|C2|c1|c2|n)?\\s*)?(?:[\\w.-]+//)?([\\w$.]+)\\.([\\w$<>]+)\\(");
    private static final Pattern MIXIN = Pattern.compile("^(?:handler|redirect|modify|wrapOperation|wrapWithCondition|modifyExpressionValue|modifyReturnValue|localvar|constant|args|md|inject)\\w*\\$\\w+\\$(?:([a-z][\\w-]*)\\$)?(\\w+)");

    public static String[] frame(String line) {
        Matcher m = FRAME.matcher(line);
        return m.find() ? new String[]{m.group(1), m.group(2)} : null;
    }

    public static boolean vanilla(String c) {
        return c.startsWith("java.") || c.startsWith("javax.") || c.startsWith("sun.") || c.startsWith("com.sun.") || c.startsWith("jdk.") || c.startsWith("net.minecraft.")
                || c.startsWith("net.minecraftforge.") || c.startsWith("org.lwjgl.") || c.startsWith("io.netty.") || c.startsWith("com.google.") || c.startsWith("com.mojang.")
                || c.startsWith("org.apache.") || c.startsWith("it.unimi.") || c.startsWith("org.spongepowered.") || c.startsWith("blackbox.") || c.startsWith("paulscode.") || c.indexOf('.') < 0;
    }

    /** Mods in stack order, the innermost cause first, with the first frame of each. */
    public static Map<String, String> mods(List<String> stack, Function<String, String> modOf) {
        List<List<String>> parts = new ArrayList<>();
        parts.add(new ArrayList<>());
        for (String l : stack) {
            if (l.startsWith("Caused by:")) parts.add(new ArrayList<>());
            parts.get(parts.size() - 1).add(l);
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = parts.size() - 1; i >= 0; i--) for (String l : parts.get(i)) {
            String[] f = frame(l);
            if (f == null) continue;
            String who = null;
            if (!vanilla(f[0])) who = modOf.apply(f[0]);
            else if (f[0].startsWith("net.minecraft")) {
                Matcher m = MIXIN.matcher(f[1]);
                if (m.find()) who = "миксин " + (m.group(1) == null ? "" : "мода " + m.group(1) + " ") + "(" + m.group(2) + ")";
            }
            if (who != null && !out.containsKey(who)) out.put(who, f[0] + "." + f[1]);
        }
        return out;
    }
}
