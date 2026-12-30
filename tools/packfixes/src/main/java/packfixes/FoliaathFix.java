package packfixes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.item.Item;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Food list of the baby foliaath (Mowzie's Mobs) for the client, which has no loot tables. */
public final class FoliaathFix {
    /** Client: config option babyFoliaathClientFood. */
    public static volatile boolean enabled = true;
    private static final String TABLE = "/assets/mowziesmobs/loot_tables/entities/baby_foliaath.json";
    private static Set<Item> food;

    /** The items of the mod's own food table, read from its JAR once. Never fails: at worst the list is empty. */
    public static synchronized Set<Item> clientFood() {
        if (food != null) return food;
        Set<Item> items = new HashSet<>();
        try (InputStream in = FoliaathFix.class.getResourceAsStream(TABLE)) {
            if (in != null) {
                JsonObject table = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement pool : table.getAsJsonArray("pools")) {
                    for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                        JsonElement name = entry.getAsJsonObject().get("name");
                        Item item = name == null ? null : Item.getByNameOrId(name.getAsString());
                        if (item != null) items.add(item);
                    }
                }
            }
        } catch (Exception e) {
            PackFixes.LOG.error("Could not read the food list of the baby foliaath", e);
        }
        PackFixes.LOG.info("Baby foliaath: {} food items on the client", items.size());
        return food = items;
    }

    private FoliaathFix() {}
}
