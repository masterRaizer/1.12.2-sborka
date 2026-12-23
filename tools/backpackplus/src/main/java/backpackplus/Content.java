package backpackplus;

import backpackplus.auto.AutoCraftUpgradeItem;
import com.cleanroommc.retrosophisticatedbackpacks.backpack.BackpackTier;
import com.cleanroommc.retrosophisticatedbackpacks.block.BackpackBlock;
import com.cleanroommc.retrosophisticatedbackpacks.block.Blocks;
import com.cleanroommc.retrosophisticatedbackpacks.item.BackpackItem;
import com.cleanroommc.retrosophisticatedbackpacks.item.Items;
import java.util.function.IntSupplier;
import net.minecraft.item.Item;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/** New backpacks and upgrades. Constructors of the base mod put them into its own registration lists. */
public final class Content {
    public static BackpackItem draconic, awakened, chaotic;
    public static Item bigCrafting, supply, autoCraft;

    private Content() {}

    static void create() {
        // the base mod creates its items on first use and names them after the mod that is active at that moment
        Loader loader = Loader.instance();
        ModContainer self = loader.activeModContainer();
        loader.setActiveModContainer(loader.getIndexedModList().get("retro_sophisticated_backpacks"));
        try {
            Class.forName(Blocks.class.getName());
            Class.forName(Items.class.getName());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        } finally {
            loader.setActiveModContainer(self);
        }
        draconic = backpack("backpack_draconic", () -> Cfg.draconicSlots);
        awakened = backpack("backpack_awakened", () -> Cfg.awakenedSlots);
        chaotic = backpack("backpack_chaotic", () -> Cfg.chaoticSlots);
        bigCrafting = new BigCraftingUpgradeItem("big_crafting_upgrade");
        supply = new SupplyUpgradeItem("supply_upgrade");
        autoCraft = new AutoCraftUpgradeItem("autocraft_upgrade");
    }

    private static BackpackItem backpack(String name, IntSupplier slots) {
        BackpackBlock block = new BackpackBlock(name, BackpackTier.OBSIDIAN);
        return new BackpackItem(name, block, slots::getAsInt, () -> upgradePlaces(slots.getAsInt()), BackpackTier.OBSIDIAN);
    }

    private static int[][] places;

    /** Upgrade places for a storage size, taken from the config table. */
    public static int upgradePlaces(int slots) {
        if (places == null) {
            places = parse(Cfg.upgradePlaces);
        }
        int last = 1;
        for (int[] row : places) {
            last = row[1];
            if (slots <= row[0]) {
                break;
            }
        }
        return last;
    }

    static int[][] parse(String[] rows) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (String row : rows) {
            try {
                String[] kv = row.split("=");
                out.add(new int[] {Integer.parseInt(kv[0].trim()), Math.max(1, Math.min(54, Integer.parseInt(kv[1].trim())))});
            } catch (RuntimeException e) {
                BackpackPlus.LOG.warn("Bad upgradePlaces row '{}'", row);
            }
        }
        out.sort((a, b) -> Integer.compare(a[0], b[0]));
        return out.toArray(new int[0][]);
    }
}
