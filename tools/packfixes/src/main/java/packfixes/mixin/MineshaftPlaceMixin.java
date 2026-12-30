package packfixes.mixin;

import com.yungnickyoung.minecraft.bettermineshafts.config.Configuration;
import com.yungnickyoung.minecraft.bettermineshafts.world.MapGenBetterMineshaft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraftforge.common.BiomeDictionary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Stalls;

/**
 * For every chunk that is loaded Better Mineshafts asks for the biome of the 289 chunks around, and then rolls the dice, which
 * say no nearly always. Dice first: the dice are set anew for every chunk, so the mineshafts are the same.
 */
@Mixin(value = MapGenBetterMineshaft.class, remap = false)
public abstract class MineshaftPlaceMixin extends MapGenMineshaft {

    @Inject(method = "func_75047_a", at = @At("HEAD"), cancellable = true)
    private void packfixes$diceFirst(int x, int z, CallbackInfoReturnable<Boolean> result) {
        if (!Stalls.mineshaftDice) return;
        if (rand.nextDouble() >= Configuration.mineshaftSpawnRate) {
            result.setReturnValue(false);
            return;
        }
        Biome biome = world.getBiome(new BlockPos((x << 4) + 8, 64, (z << 4) + 8));
        result.setReturnValue(!BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN) && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH));
    }
}
