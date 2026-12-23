package backpackplus.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/** Matches stacks by shown name, English name and mod, ignoring case. */
public final class SearchIndex {
    private static Map<String, String> english;

    private SearchIndex() {}

    static String normal(String text) {
        String plain = TextFormatting.getTextWithoutFormattingCodes(text);
        return (plain == null ? "" : plain).toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("\\p{Cntrl}", "").trim();
    }

    /** All words must match; a word with @ in front is looked for in the mod id and mod name. */
    public static boolean matches(ItemStack stack, String query) {
        return new Names(stack).match(normal(query));
    }

    /** Texts of one stack, read on first need. */
    static final class Names {
        private final ItemStack stack;
        private String names, mod;

        Names(ItemStack stack) {
            this.stack = stack;
        }

        private String names() {
            if (this.names == null) {
                this.names = namesOf(this.stack);
            }
            return this.names;
        }

        boolean match(String normalQuery) {
            for (String word : normalQuery.split("\\s+")) {
                if (word.isEmpty() || word.equals("@")) {
                    continue;
                }
                if (word.charAt(0) == '@') {
                    if (this.mod == null) {
                        this.mod = modOf(this.stack);
                    }
                    if (!this.mod.contains(word.substring(1))) {
                        return false;
                    }
                } else if (!this.names().contains(word)) {
                    return false;
                }
            }
            return true;
        }

        /** Smaller = closer to the query: the same name, then names starting with it, then shorter ones. */
        int rank(String normalQuery) {
            int best = 1 << 20;
            for (String name : this.names().split("\n")) {
                int rank = name.equals(normalQuery) ? 0 : name.startsWith(normalQuery) ? 1000 : 2000;
                best = Math.min(best, rank + Math.min(900, name.length()));
            }
            return best;
        }
    }

    private static String modOf(ItemStack stack) {
        ResourceLocation id = stack.getItem().getRegistryName();
        if (id == null) {
            return "";
        }
        ModContainer mod = Loader.instance().getIndexedModList().get(id.getNamespace());
        String name = mod == null ? "" : normal(mod.getName());
        return id.getNamespace() + "\n" + name + "\n" + name.replace(" ", "");
    }

    private static String namesOf(ItemStack stack) {
        StringBuilder out = new StringBuilder();
        try {
            out.append(normal(stack.getDisplayName()));
            String name = english().get(stack.getTranslationKey() + ".name");
            if (name != null) {
                out.append('\n').append(name);
            }
        } catch (RuntimeException e) {
            // a broken item name must not break the window
        }
        ResourceLocation id = stack.getItem().getRegistryName();
        return id == null ? out.toString() : out.append('\n').append(id.getPath().replace('_', ' ')).toString();
    }

    private static Map<String, String> english() {
        if (english == null) {
            Map<String, String> map = new HashMap<>();
            for (Object domain : Minecraft.getMinecraft().getResourceManager().getResourceDomains()) {
                try {
                    for (IResource res : Minecraft.getMinecraft().getResourceManager()
                        .getAllResources(new ResourceLocation((String) domain, "lang/en_us.lang"))) {
                        read(map, res);
                    }
                } catch (java.io.IOException | RuntimeException e) {
                    // no English file in this mod
                }
            }
            english = map;
        }
        return english;
    }

    private static void read(Map<String, String> map, IResource res) throws java.io.IOException {
        try (InputStream in = res.getInputStream()) {
            for (String line : org.apache.commons.io.IOUtils.readLines(in, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq > 0 && line.charAt(0) != '#' && line.startsWith(".name", eq - 5)) {
                    map.put(line.substring(0, eq), normal(line.substring(eq + 1)));
                }
            }
        }
    }
}
