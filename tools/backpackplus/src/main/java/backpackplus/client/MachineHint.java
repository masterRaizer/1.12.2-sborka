package backpackplus.client;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.item.ItemStack;

/** Name of the machine that makes an item, if JEI knows one. */
public final class MachineHint {
    private static Function<ItemStack, String> source;
    private static final Map<String, String> KNOWN = new HashMap<>();

    private MachineHint() {}

    public static void source(Function<ItemStack, String> from) {
        source = from;
        KNOWN.clear();
    }

    /** Empty = simply to be found or mined. */
    static String of(ItemStack stack) {
        if (source == null) {
            return "";
        }
        return KNOWN.computeIfAbsent(stack.getItem().getRegistryName() + "@" + stack.getMetadata() + stack.getTagCompound(), key -> {
            try {
                return source.apply(stack);
            } catch (RuntimeException | LinkageError e) {
                return "";
            }
        });
    }
}
