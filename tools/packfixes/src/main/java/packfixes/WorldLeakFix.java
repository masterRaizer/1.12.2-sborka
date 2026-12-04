package packfixes;

import net.minecraft.entity.Entity;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Client: old client worlds stayed in memory after every dimension change (10 of them after 11 dimensions, with all
 * their chunks: the heap filled up and Java stopped the game for ~5 s to clean it). Found by a reference scan:
 * - MoBends ModConfig.keepEntityAsVanillaCache and EntityBenderRegistry.entityToBenderMap: HashMaps keyed by every
 *   entity ever drawn (main leak) -> WeakHashMap, cleared on world unload;
 * - MoBends PlayerPreviewer.PREVIEW_DATA keeps the old player (and through it the old world);
 * - MoBends ArrowTrailManager.trailMap, Immersive Engineering IESmartObjModel.modelCache (CTM state -> ChunkCache),
 *   NeverEnoughAnimations OpeningAnimation.lastGui (old player inventory screen);
 * - ToroHealth's health bar keeps the last looked-at mob (and its world) in GuiEntityStatus and its displays.
 * On client world unload both references are dropped. MoBends recreates its preview data on demand; ToroHealth hides
 * the bar until the next mob is looked at (as it does anyway after a few seconds).
 */
public final class WorldLeakFix {

    /** config performance/clientWorldLeakFix */
    public static volatile boolean enabled = true;

    @SubscribeEvent
    public void onLoad(WorldEvent.Load e) {
        if (!enabled || !e.getWorld().isRemote || !Loader.isModLoaded("mobends")) return;
        try {
            Field cache = field(Class.forName("goblinbob.mobends.standard.main.ModConfig"), "keepEntityAsVanillaCache");
            Object m = cache.get(null);
            if (m instanceof java.util.Map && !(m instanceof java.util.WeakHashMap)) {
                cache.set(null, new java.util.WeakHashMap<Object, Object>());
            }
        } catch (Throwable t) {
            PackFixes.LOG.debug("MoBends entity cache swap failed", t);
        }
        try {
            Object reg = benderRegistry();
            Field f = reg == null ? null : findField(reg.getClass(), "entityToBenderMap");
            Object m = f == null ? null : f.get(reg);
            if (m instanceof java.util.Map && !(m instanceof java.util.WeakHashMap)) {
                f.set(reg, new java.util.WeakHashMap<Object, Object>((java.util.Map<?, ?>) m));
            }
        } catch (Throwable t) {
            PackFixes.LOG.debug("MoBends bender map swap failed", t);
        }
    }

    private static Object benderRegistry() throws Exception {
        return field(Class.forName("goblinbob.mobends.core.bender.EntityBenderRegistry"), "instance").get(null);
    }

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload e) {
        if (!enabled || !e.getWorld().isRemote) return;
        clearStaticHolders();
        if (Loader.isModLoaded("mobends")) {
            try {
                // ModConfig.keepEntityAsVanillaCache is a HashMap keyed by every entity ever drawn: it kept dead mobs
                // and through them every old world. A WeakHashMap forgets entities that are gone.
                Field cache = field(Class.forName("goblinbob.mobends.standard.main.ModConfig"), "keepEntityAsVanillaCache");
                Object m = cache.get(null);
                if (m instanceof java.util.Map && !(m instanceof java.util.WeakHashMap)) {
                    cache.set(null, new java.util.WeakHashMap<Object, Object>());
                } else if (m instanceof java.util.Map) {
                    ((java.util.Map<?, ?>) m).clear();
                }
                Object reg = benderRegistry();
                if (reg != null) reg.getClass().getMethod("clearCache").invoke(reg);
                PerfFixes.working("clientWorldLeakFix (MoBends entity cache)");
            } catch (Throwable t) {
                PackFixes.LOG.debug("MoBends entity cache reset failed", t);
            }
            try {
                Class.forName("goblinbob.mobends.standard.previewer.PlayerPreviewer").getMethod("deletePreviewData").invoke(null);
                PerfFixes.working("clientWorldLeakFix (MoBends)");
            } catch (Throwable t) {
                PackFixes.LOG.debug("MoBends preview reset failed", t);
            }
        }
        if (Loader.isModLoaded("torohealthmod")) {
            try {
                Object proxy = field(Class.forName("net.torocraft.torohealthmod.ToroHealthMod"), "proxy").get(null);
                Field gf = proxy == null ? null : findField(proxy.getClass(), "entityStatusGUI");
                Object gui = gf == null ? null : gf.get(proxy);
                if (gui != null) {
                    Field show = findField(gui.getClass(), "showHealthBar");
                    if (show != null) show.setBoolean(gui, false);
                    clearEntities(gui);
                    for (Class<?> k = gui.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                        for (Field f : k.getDeclaredFields()) {
                            if (Modifier.isStatic(f.getModifiers()) || !f.getType().getName().contains("torohealthmod.display")) continue;
                            f.setAccessible(true);
                            Object d = f.get(gui);
                            if (d != null) clearEntities(d);
                        }
                    }
                    PerfFixes.working("clientWorldLeakFix (ToroHealth)");
                }
            } catch (Throwable t) {
                PackFixes.LOG.debug("ToroHealth reset failed", t);
            }
        }
    }

    /** Static caches that keep entities/chunk caches (and so the old world): {class, field, "clear"|"null"}. */
    private static final String[][] STATIC_HOLDERS = {
            {"goblinbob.mobends.standard.client.renderer.entity.ArrowTrailManager", "trailMap", "clear"},
            {"blusunrize.immersiveengineering.client.models.IESmartObjModel", "modelCache", "clear"},
            {"com.cleanroommc.neverenoughanimations.animations.OpeningAnimation", "lastGui", "null"},
    };

    private static void clearStaticHolders() {
        for (String[] h : STATIC_HOLDERS) {
            try {
                Field f = field(Class.forName(h[0], false, WorldLeakFix.class.getClassLoader()), h[1]);
                Object v = f.get(null);
                if (v == null) continue;
                if ("clear".equals(h[2]) && v instanceof java.util.Map) ((java.util.Map<?, ?>) v).clear();
                else if ("clear".equals(h[2]) && v instanceof java.util.Collection) ((java.util.Collection<?>) v).clear();
                else if ("null".equals(h[2]) && !Modifier.isFinal(f.getModifiers())) f.set(null, null);
                PerfFixes.working("clientWorldLeakFix (" + h[0].substring(h[0].lastIndexOf('.') + 1) + "." + h[1] + ")");
            } catch (ClassNotFoundException | NoSuchFieldException ignored) {
                // mod not installed or another version
            } catch (Throwable t) {
                PackFixes.LOG.debug("clear {}.{} failed", h[0], h[1], t);
            }
        }
    }

    /** Sets every non-static Entity field of the object (and its superclasses) to null. */
    private static void clearEntities(Object o) throws IllegalAccessException {
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers())) continue;
                if (!Entity.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                f.set(o, null);
            }
        }
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Field findField(Class<?> c, String name) {
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }
}
