package packpatch;

/** The base patch keeps its «Сбор» flag package-private. */
public final class PickupAccess {
    private PickupAccess() {}

    public static boolean instant(Object backpackWrapper) {
        return BackpackPatch.instantEnabled(backpackWrapper);
    }
}
