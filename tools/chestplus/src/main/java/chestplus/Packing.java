package chestplus;

import java.io.IOException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Turns a chest with everything inside into one item and back. */
public final class Packing {
    public static final String KEY = "chestplus";
    private static World lastWorld;
    private static BlockPos lastPos;
    private static long lastTime;

    private Packing() {}

    public static boolean isPacked(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey(KEY, 10);
    }

    private static NBTTagCompound save(IBigStore store) {
        NBTTagCompound data = new NBTTagCompound();
        Cells.write(data, "Cells", store.cpCells());
        store.cpUpgrades().write(data);
        return data;
    }

    private static boolean load(NBTTagCompound data, IBigStore store) {
        if (!Cells.read(data, "Cells", store.cpCells())) {
            return false;
        }
        store.cpUpgrades().read(data);
        store.markDirty();
        return true;
    }

    private static NBTTagCompound summary(IBigStore store) {
        NBTTagCompound tag = new NBTTagCompound();
        int cells = 0;
        long items = 0;
        for (ItemStack cell : store.cpCells()) {
            cells += cell.isEmpty() ? 0 : 1;
            items += cell.getCount();
        }
        tag.setInteger("cells", cells);
        tag.setLong("items", items);
        tag.setInteger("upgrades", store.cpUpgrades().used());
        tag.setInteger("mult", store.cpUpgrades().multiplier());
        return tag;
    }

    /** Called from breakBlock while the block entity still exists. */
    public static void onBreak(World world, BlockPos pos, IBigStore store, ItemStack chest) {
        if (world.isRemote || store.cpPacked() || !store.cpKeepsContents()) {
            return;
        }
        if (world.restoringBlockSnapshots) {
            // The placement was cancelled and the player gets the item back.
            if (store.cpLoadedFrom() != null) {
                Vault.unplaced(store.cpLoadedFrom());
                empty(store);
            }
            return;
        }
        NBTTagCompound data = save(store);
        NBTTagCompound tag = summary(store);
        try {
            tag.setString("id", Vault.put(data));
        } catch (IOException | RuntimeException e) {
            ChestPlus.LOG.error("Cannot write chest contents at " + pos + ", keeping them in the item", e);
            tag.setTag("data", data);
        }
        chest.setTagInfo(KEY, tag);
        if (store.hasCustomName()) {
            chest.setStackDisplayName(store.getName());
        }
        empty(store);
        lastWorld = world;
        lastPos = pos.toImmutable();
        lastTime = world.getTotalWorldTime();
        EntityItem drop = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, chest);
        drop.setDefaultPickupDelay();
        world.spawnEntity(drop);
    }

    private static void empty(IBigStore store) {
        store.cpCells().clear();
        store.cpUpgrades().clear();
        store.cpSetPacked(true);
    }

    /** The usual block drop must not appear next to (or before) the packed one. */
    public static boolean noUsualDrop(IBlockAccess world, BlockPos pos, TileEntity te) {
        if (te instanceof IBigStore) {
            return ((IBigStore) te).cpPacked() || ((IBigStore) te).cpKeepsContents();
        }
        return world == lastWorld && pos.equals(lastPos) && lastWorld.getTotalWorldTime() == lastTime;
    }

    public static void onPlaced(World world, TileEntity te, EntityLivingBase placer, ItemStack stack) {
        if (world.isRemote || !(te instanceof IBigStore) || !isPacked(stack)) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound().getCompoundTag(KEY);
        if (tag.hasKey("data", 10)) {
            load(tag.getCompoundTag("data"), (IBigStore) te);
        } else if (!unpack(tag.getString("id"), (IBigStore) te) && placer instanceof EntityPlayer) {
            ((EntityPlayer) placer).sendMessage(new TextComponentTranslation("chestplus.already_placed"));
        }
    }

    private static boolean unpack(String id, IBigStore store) {
        NBTTagCompound data = Vault.read(id);
        if (data == null || !load(data, store)) {
            ChestPlus.LOG.warn("Chest contents {} are missing or already placed", id);
            return false;
        }
        Vault.placed(id);
        store.cpSetLoadedFrom(id);
        return true;
    }

    /** Carry On keeps the whole tile tag in the held item: leave only an id there. */
    public static void slimTag(IBigStore store, NBTTagCompound tag) {
        if (!store.cpKeepsContents()) {
            return;
        }
        try {
            tag.setString("cpVault", Vault.put(save(store)));
            tag.removeTag("Items");
            tag.removeTag("Cells");
            tag.removeTag("cpUpgrades");
        } catch (IOException | RuntimeException e) {
            ChestPlus.LOG.error("Cannot write carried chest contents, keeping them in the item", e);
        }
    }

    /** Called at the end of readFromNBT. */
    public static void readSlim(TileEntity te, NBTTagCompound tag) {
        if (tag.hasKey("cpVault", 8) && te.getWorld() != null && !te.getWorld().isRemote) {
            unpack(tag.getString("cpVault"), (IBigStore) te);
        }
    }
}
