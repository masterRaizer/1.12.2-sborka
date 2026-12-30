package packfixes.mixin;

import java.io.File;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.storage.SaveHandler;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.InjectedModContainer;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.WorldAccessContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import packfixes.Autosave;
import packfixes.PerfFixes;
import packfixes.Stalls;

/** Player files and level.dat of the autosave: the data is collected in the tick, packed and written in Autosave's thread. */
@Mixin(value = SaveHandler.class, remap = false)
public abstract class AutosaveFilesMixin {
    @Shadow @Final private File field_75770_b;
    @Shadow @Final private File field_75771_c;
    @Unique private NBTTagCompound packfixes$fml;

    /** writePlayerData */
    @Inject(method = "func_75753_a", at = @At("HEAD"), cancellable = true)
    private void packfixes$player(EntityPlayer player, CallbackInfo ci) {
        if (!Autosave.running || !Stalls.asyncAutosave) {
            Autosave.flush();
            return;
        }
        NBTTagCompound tag;
        try {
            tag = Autosave.detach(player.writeToNBT(new NBTTagCompound()), "recipeBook");
        } catch (Exception e) {
            return; // vanilla tries again and reports it
        }
        String name = player.getCachedUniqueIdString() + ".dat";
        File file = new File(field_75771_c, name);
        Autosave.write(tag, new File(field_75771_c, name + ".tmp"), written -> {
            if (file.exists()) file.delete();
            written.renameTo(file);
        });
        ForgeEventFactory.firePlayerSavingEvent(player, field_75771_c, player.getUniqueID().toString());
        PerfFixes.working("autosaveFilesInBackground");
        ci.cancel();
    }

    /** readPlayerData */
    @Inject(method = "func_75752_b", at = @At("HEAD"))
    private void packfixes$read(EntityPlayer player, CallbackInfoReturnable<NBTTagCompound> cir) {
        Autosave.flush();
    }

    /** saveWorldInfoWithPlayer */
    @Inject(method = "func_75755_a", at = @At("HEAD"), cancellable = true)
    private void packfixes$world(WorldInfo info, @Nullable NBTTagCompound playerTag, CallbackInfo ci) {
        if (!Autosave.running || !Stalls.asyncAutosave) {
            Autosave.flush();
            return;
        }
        NBTTagCompound all = new NBTTagCompound();
        all.setTag("Data", info.cloneNBTCompound(playerTag));
        packfixes$modData(info, all);
        File old = new File(field_75770_b, "level.dat_old");
        File now = new File(field_75770_b, "level.dat");
        Autosave.write(Autosave.detach(all, "FML"), new File(field_75770_b, "level.dat_new"), written -> {
            if (old.exists()) old.delete();
            now.renameTo(old);
            if (now.exists()) now.delete();
            written.renameTo(now);
            if (written.exists()) written.delete();
        });
        ci.cancel();
    }

    /**
     * FMLCommonHandler.handleWorldDataSave, but the part of FML itself (mod list and numbers of all blocks and items,
     * fixed once the server runs) is collected once.
     */
    @Unique
    private void packfixes$modData(WorldInfo info, NBTTagCompound all) {
        for (ModContainer mod : Loader.instance().getModList()) {
            if (!(mod instanceof InjectedModContainer)) continue;
            WorldAccessContainer access = ((InjectedModContainer) mod).getWrappedWorldAccessContainer();
            if (access == null) continue;
            boolean fml = "FML".equals(mod.getModId());
            NBTTagCompound tag = fml ? packfixes$fml : null;
            if (tag == null) tag = access.getDataForWriting((SaveHandler) (Object) this, info);
            if (fml) packfixes$fml = tag;
            all.setTag(mod.getModId(), tag);
        }
    }
}
