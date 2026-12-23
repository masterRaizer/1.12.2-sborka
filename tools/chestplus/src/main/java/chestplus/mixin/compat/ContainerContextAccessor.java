package chestplus.mixin.compat;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "cpw.mods.inventorysorter.ContainerContext", remap = false)
public interface ContainerContextAccessor {
    @Accessor("slot")
    Slot cp$slot();

    @Accessor("player")
    EntityPlayerMP cp$player();
}
