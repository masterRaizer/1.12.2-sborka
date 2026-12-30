package joinguardtest;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Test only: repeats the crash. -Djoinguard.test=same spawns a pig while a chunk is being sent, =thread does it from another thread. */
@Mod(modid = "joinguardtest", version = "1", acceptableRemoteVersions = "*")
public class Induce {
    private static final String MODE = System.getProperty("joinguard.test", "");
    private static boolean busy;
    private static int left = 5;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void tracking(PlayerEvent.StartTracking event) throws Exception {
        if (busy || left == 0 || MODE.isEmpty()) return;
        boolean chunk = false;
        for (StackTraceElement e : new Throwable().getStackTrace()) chunk |= e.getMethodName().equals("func_85172_a");
        if (!chunk) return;
        left--;
        busy = true;
        try {
            Object near = event.getTarget();
            if (MODE.equals("same")) spawn(near);
            else {
                Thread t = new Thread(() -> spawn(near), "joinguard-test");
                t.start();
                t.join();
            }
        } finally {
            busy = false;
        }
    }

    private static void spawn(Object near) {
        try {
            Class<?> entity = Class.forName("net.minecraft.entity.Entity"), world = Class.forName("net.minecraft.world.World");
            Object w = entity.getField("field_70170_p").get(near);
            Object pig = Class.forName("net.minecraft.entity.passive.EntityPig").getConstructor(world).newInstance(w);
            entity.getMethod("func_70107_b", double.class, double.class, double.class).invoke(pig,
                    entity.getField("field_70165_t").get(near), entity.getField("field_70163_u").get(near), entity.getField("field_70161_v").get(near));
            System.out.println("JGTEST spawned " + world.getMethod("func_72838_d", entity).invoke(w, pig) + " " + pig);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
