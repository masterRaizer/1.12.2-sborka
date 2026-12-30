package laglog;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/** Turns a stack of the server thread into a short text: what part of the tick it is and which mod is working. */
final class Causes {

    /** Mods that sit under everybody else's calls; naming them would hide the real one. */
    private static final Set<String> BELOW = new HashSet<>();
    private static final Map<String, String> MOD_BY_PACKAGE = new HashMap<>();
    private static final Map<String, String> MOD_BY_CLASS = new HashMap<>();
    private static final String NONE = "";

    static {
        for (String id : new String[]{"minecraft", "mcp", "fml", "forge", "loliasm", "mixinbooter", "configanytime", "redcore",
                "vintagefix", "alfheim", "neid", "packfixes", LagLog.ID}) BELOW.add(id);
    }

    private Causes() {}

    static void loadMods() {
        Set<String> shared = new HashSet<>();
        for (ModContainer mod : Loader.instance().getActiveModList()) {
            if (BELOW.contains(mod.getModId().toLowerCase(java.util.Locale.ROOT)) || mod.getMod() == null) continue;
            String main = mod.getMod().getClass().getName();
            int dot = main.lastIndexOf('.');
            if (dot > 0) put(main.substring(0, dot), mod.getName(), shared);
            for (String owned : mod.getOwnedPackages()) put(owned, mod.getName(), shared);
        }
        MOD_BY_PACKAGE.keySet().removeAll(shared);
    }

    private static void put(String pack, String mod, Set<String> shared) {
        if (infrastructure(pack + ".")) return;
        String old = MOD_BY_PACKAGE.put(pack, mod);
        if (old != null && !old.equals(mod)) shared.add(pack);
    }

    private static boolean infrastructure(String cls) {
        return cls.startsWith("net.minecraft.") || cls.startsWith("java.") || cls.startsWith("javax.") || cls.startsWith("sun.")
                || cls.startsWith("com.sun.") || cls.startsWith("net.minecraftforge.") || cls.startsWith("it.unimi.")
                || cls.startsWith("com.google.") || cls.startsWith("io.netty.") || cls.startsWith("org.") || cls.startsWith("kotlin.")
                || cls.startsWith("scala.") || cls.startsWith("zone.rong.") || cls.startsWith("com.llamalad7.")
                || cls.startsWith("ru.fewizz.") || cls.startsWith("dev.redstudio.") || cls.startsWith("org.embeddedt.")
                || cls.startsWith("packfixes.") || cls.startsWith("laglog.");
    }

    /** Name of the mod a class belongs to, or "" for the game, Java and libraries. Called by the watcher thread only. */
    static String mod(String cls) {
        String known = MOD_BY_CLASS.get(cls);
        if (known != null) return known;
        String found = NONE;
        if (!infrastructure(cls)) {
            String pack = cls;
            int dot;
            while (found.equals(NONE) && (dot = pack.lastIndexOf('.')) > 0) {
                pack = pack.substring(0, dot);
                String mod = MOD_BY_PACKAGE.get(pack);
                if (mod != null) found = mod;
            }
            if (found.equals(NONE)) {
                String[] parts = cls.split("\\.");
                found = parts.length > 2 ? parts[0] + "." + parts[1] + (parts.length > 3 ? "." + parts[2] : "") : cls;
            }
        }
        MOD_BY_CLASS.put(cls, found);
        return found;
    }

    /** The innermost frame is first, as Java gives it. */
    static String of(StackTraceElement[] stack) {
        String outer = NONE, inner = NONE;
        for (int i = stack.length - 1; i >= 0; i--) {
            String mod = mod(stack[i].getClassName());
            if (mod.equals(NONE)) continue;
            if (outer.equals(NONE)) outer = mod;
            inner = mod;
        }
        String part = part(stack);
        if (outer.equals(NONE)) return part;
        return part + ": " + outer + (inner.equals(outer) ? "" : " → " + inner);
    }

    /** Many small causes of one kind are one big cause. */
    static String group(String cause) {
        if (cause.startsWith("сущность") || cause.startsWith("мобы и предметы")) return "мобы и предметы";
        if (cause.startsWith("механизм")) return "механизмы и блоки с содержимым";
        if (cause.startsWith("обработчик")) return "обработчики модов";
        if (cause.startsWith("обновление блок")) return "обновление блоков";
        int end = cause.indexOf(':');
        return end < 0 ? cause : cause.substring(0, end);
    }

    private static String part(StackTraceElement[] stack) {
        String packet = null, entity = null, block = null, tile = null;
        boolean entities = false, blocks = false;
        for (StackTraceElement frame : stack) {
            String cls = frame.getClassName(), method = frame.getMethodName();
            switch (method) {
                case "func_71267_a": return "сохранение мира";
                case "func_185931_b": case "func_185932_a": case "func_186030_a": return "создание новых чанков";
                case "func_77192_a": return "появление мобов";
                case "func_72788_a": if (cls.endsWith("EntityTracker")) return "отправка сущностей игрокам"; break;
                case "func_72693_b": if (cls.endsWith("PlayerChunkMap")) return "отправка чанков игрокам"; break;
                case "func_72939_s": case "func_184147_l": entities = true; break;
                case "func_147456_g": case "func_72955_a": blocks = true; break;
                case "func_73660_a": if (!cls.startsWith("net.minecraft.network.") && !cls.startsWith("net.minecraft.server.")) tile = cls; break;
                case "func_180650_b": case "func_180645_a": block = cls; break;
                default:
            }
            if (cls.startsWith("net.minecraft.network.play.client.")) packet = cls;
            if (entity == null && specificEntity(cls)) entity = cls;
        }
        if (packet != null) return "действие игрока (" + action(simple(packet)) + ")";
        if (entities) {
            if (has(stack, "net.minecraft.entity.player.EntityPlayerMP")) return "обновление игрока";
            if (tile != null) return "механизм " + simple(tile);
            return entity == null ? "мобы и предметы" : "сущность " + simple(entity);
        }
        if (blocks) return block == null ? "обновление блоков" : "обновление блока " + simple(block);
        for (int i = stack.length - 1; i >= 0; i--) {
            String cls = stack[i].getClassName();
            if (cls.contains(".ASMEventHandler_")) return "обработчик " + cls.substring(cls.indexOf("ASMEventHandler_") + 16).replaceFirst("^\\d+_", "");
        }
        return "прочее в такте";
    }

    private static boolean specificEntity(String cls) {
        String name = simple(cls);
        if (!name.startsWith("Entity") || name.contains("EntityAI") || name.startsWith("EntityTracker") || !cls.contains("entity")) return false;
        switch (name) {
            case "Entity": case "EntityLivingBase": case "EntityLiving": case "EntityCreature": case "EntityMob": case "EntityAgeable":
            case "EntityAnimal": case "EntityTameable": case "EntityPlayer": case "EntityPlayerMP": case "EntityMoveHelper":
            case "EntityLookHelper": case "EntityJumpHelper": case "EntityBodyHelper": case "EntitySenses": case "EntitySelectors":
            case "EntityFlying": case "EntityWaterMob": case "EntityGolem": case "EntityEquipmentSlot": case "EntityDamageSource":
                return false;
            default:
                return true;
        }
    }

    private static String action(String packet) {
        if (packet.startsWith("CPacketPlayerDigging")) return "копание";
        if (packet.startsWith("CPacketPlayerTryUseItem")) return "использование предмета или блока";
        if (packet.startsWith("CPacketClickWindow")) return "щелчок в окне";
        if (packet.startsWith("CPacketPlayer")) return "движение";
        if (packet.startsWith("CPacketUseEntity")) return "удар или действие с сущностью";
        if (packet.startsWith("CPacketChatMessage")) return "команда или чат";
        return packet;
    }

    private static boolean has(StackTraceElement[] stack, String cls) {
        for (StackTraceElement frame : stack) if (frame.getClassName().equals(cls)) return true;
        return false;
    }

    static String simple(String cls) {
        return cls.substring(Math.max(cls.lastIndexOf('.'), cls.lastIndexOf('$')) + 1);
    }

    /** The part of the stack that explains the cause: mods and the game, without repeats and libraries. */
    static String path(StackTraceElement[] stack) {
        StringBuilder text = new StringBuilder();
        int shown = 0;
        String last = "";
        for (StackTraceElement frame : stack) {
            String cls = frame.getClassName();
            if (cls.startsWith("java.") || cls.startsWith("sun.") || cls.contains("$$Lambda$") || frame.getMethodName().contains("$mixinextras$")) continue;
            String line = simple(cls) + "." + frame.getMethodName();
            if (line.equals(last)) continue;
            last = line;
            if (shown++ == 14) break;
            if (text.length() > 0) text.append(" < ");
            text.append(line);
        }
        return text.toString();
    }
}
