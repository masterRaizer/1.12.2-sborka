package backpackplus.client;

/** Opens the machine names to the checks. */
public final class MachineProbe {
    public static String of(net.minecraft.item.ItemStack stack) {
        return MachineHint.of(stack);
    }
}
