package packfixes;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The first meeting with a block, mob or machine loads its classes in the middle of a tick, and with ~40 coremods and
 * hundreds of mixins that takes up to seconds. Write down what was loaded during the game and load it at the next start
 * of the server. Classes are only loaded, not run.
 */
final class ClassWarmup {
    static volatile boolean enabled = true;
    private static final File FILE = new File("config", "packfixes-classes.txt");
    private static final int MOST = 20000;
    private static int loadedAtStart = -1;

    /** Before the worlds are loaded. */
    static void load() {
        if (!enabled || !FILE.isFile()) return;
        long start = System.nanoTime();
        int loaded = 0;
        ClassLoader loader = ClassWarmup.class.getClassLoader();
        try {
            for (String name : Files.readAllLines(FILE.toPath(), StandardCharsets.UTF_8)) {
                try {
                    Class.forName(name, false, loader);
                    loaded++;
                } catch (Throwable gone) {
                    // the mod was removed or updated
                }
            }
        } catch (Exception e) {
            PackFixes.LOG.warn("Cannot read {}", FILE, e);
        }
        PackFixes.LOG.info("classWarmup: {} classes loaded in {} ms", loaded, (System.nanoTime() - start) / 1_000_000);
    }

    static void started() {
        List<Class<?>> classes = classes();
        if (!enabled || classes == null) return;
        loadedAtStart = classes.size();
        // not FMLServerStoppingEvent: it does not come when the process is told to end or the game crashes
        Runtime.getRuntime().addShutdownHook(new Thread(ClassWarmup::save, "packfixes class list"));
    }

    static void save() {
        List<Class<?>> classes = classes();
        if (!enabled || classes == null || loadedAtStart < 0) return;
        try {
            Set<String> names = new LinkedHashSet<>();
            for (int i = loadedAtStart; i < classes.size(); i++) {
                String name = classes.get(i).getName();
                if (!generated(name)) names.add(name);
            }
            int fresh = names.size();
            if (FILE.isFile()) names.addAll(Files.readAllLines(FILE.toPath(), StandardCharsets.UTF_8));
            List<String> lines = new ArrayList<>(names);
            Files.write(FILE.toPath(), lines.subList(0, Math.min(MOST, lines.size())), StandardCharsets.UTF_8);
            PackFixes.LOG.info("classWarmup: {} classes were loaded during the game", fresh);
        } catch (Exception e) {
            PackFixes.LOG.warn("Cannot write {}", FILE, e);
        }
    }

    private static boolean generated(String name) {
        return name.indexOf('/') >= 0 || name.contains("$$") || name.contains("ASMEventHandler_")
                || name.startsWith("org.spongepowered.asm.synthetic") || name.contains("$Proxy");
    }

    /** The classes defined by the game's class loader, in order. */
    private static List<Class<?>> classes() {
        try {
            Field field = ClassLoader.class.getDeclaredField("classes");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<Class<?>> classes = (List<Class<?>>) field.get(ClassWarmup.class.getClassLoader());
            synchronized (classes) {
                return new ArrayList<>(classes);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private ClassWarmup() {}
}
