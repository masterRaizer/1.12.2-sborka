package packfixes;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The kovar, lavium and qivium blocks of Tinkers' Reforged are purple-black: their blockstate files say "default" and
 * "variant" instead of "defaults" and "variants". A corrected file with the same name does not help: the game reads the
 * blockstate from every resource pack and the broken one still fails to parse. So these blocks, placed and as items,
 * are pointed at correct files in assets/packfixes/blockstates, which use the textures from the mod itself.
 */
public class ReforgedBlocksFix {

    private static final String[] BLOCKS = {"kovar_block", "lavium_block", "qivium_block"};

    /** LOWEST: after the mod has registered its own models. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onModels(ModelRegistryEvent event) {
        int ok = 0;
        for (String name : BLOCKS) {
            Block block = Block.getBlockFromName("tinkers_reforged:" + name);
            if (block == null) continue;
            final ModelResourceLocation placed = new ModelResourceLocation("packfixes:" + name, "normal");
            ModelLoader.setCustomStateMapper(block, new StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                    return placed;
                }
            });
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                    new ModelResourceLocation("packfixes:" + name, "inventory"));
            ok++;
        }
        PackFixes.LOG.info("Tinkers' Reforged block models fixed: {}", ok);
    }
}
