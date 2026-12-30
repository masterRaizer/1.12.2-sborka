package packfixes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

/**
 * Simple Hammers registers its items and their models in two handlers of the same event, and Java does not promise
 * their order. When the models go first, the items have no registry name yet, all model entries share one key and
 * overwrite each other: the wooden hammer gets the diamond model and the other four get none.
 * By init every item has its name, so each hammer is bound to its own model again.
 */
final class SimpleHammersFix {

    private SimpleHammersFix() {}

    static void apply() {
        ItemModelMesher mesher = Minecraft.getMinecraft().getRenderItem().getItemModelMesher();
        int count = 0;
        for (Item item : Item.REGISTRY) {
            ResourceLocation name = Item.REGISTRY.getNameForObject(item);
            if (name == null || !"simple_hammers".equals(name.getNamespace())) continue;
            mesher.register(item, 0, new ModelResourceLocation(name, "inventory"));
            count++;
        }
        PackFixes.LOG.info("Simple Hammers item models bound: {}", count);
    }
}
