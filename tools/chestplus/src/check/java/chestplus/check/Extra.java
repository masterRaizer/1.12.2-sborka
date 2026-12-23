package chestplus.check;

import buildcraft.api.core.IStackFilter;
import buildcraft.api.inventory.IItemTransactor;
import buildcraft.lib.inventory.ItemTransactorHelper;
import chestplus.*;
import cpw.mods.ironchest.common.blocks.chest.IronChestType;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Loader;

/** Checks that need mods of the full pack. */
class Extra {
    static void run(SelfTest t) {
        if (Loader.isModLoaded("lootclear")) t.run(() -> clear(t), "lootclear");
        if (Loader.isModLoaded("buildcraftlib")) t.run(() -> BC.run(t), "buildcraft");
    }

    static void clear(SelfTest t) {
        BlockPos pos = SelfTest.O.up(20);
        IBigStore st = t.big(pos, Tier.CHAOTIC);
        SelfTest.upgrades(st, 4); SelfTest.fill(st, 1);
        t.w.destroyBlock(pos, true);
        EntityItem plain = new EntityItem(t.w, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, new ItemStack(Items.APPLE));
        plain.motionX = plain.motionY = plain.motionZ = 0;
        t.w.spawnEntity(plain);
        for (EntityItem i : t.drops(pos)) { i.motionX = i.motionY = i.motionZ = 0; i.ticksExisted = 5000; }
        try {
            net.minecraft.nbt.NBTTagCompound n = plain.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
            n.setShort("Age", (short) 5000); plain.readFromNBT(n);
            Method m = Class.forName("lootclear.LootClear").getDeclaredMethod("clearNow");
            m.setAccessible(true);
            int cleared = (Integer) m.invoke(null);
            SelfTest.t("loot clear removes the apple", plain.isDead && cleared > 0, cleared);
        } catch (Exception x) { throw new RuntimeException(x); }
        t.single("loot clear keeps the packed chest", pos);
    }

    static class BC {
        static void run(SelfTest t) {
            BlockPos pos = SelfTest.O.up(24);
            for (int kind = 0; kind < 2; kind++) {
                IBigStore st = kind == 0 ? t.iron(pos, IronChestType.CRYSTAL) : t.big(pos, Tier.CHAOTIC);
                String n = kind == 0 ? "bc crystal " : "bc chaotic ";
                SelfTest.upgrades(st, 4); SelfTest.fill(st, .5);
                Map<String, Long> a = SelfTest.count(st);
                IItemTransactor tr = ItemTransactorHelper.getTransactor((TileEntity) st, EnumFacing.UP);
                int in = 0, out = 0, most = 0;
                for (int i = 0; i < 500; i++) in += 64 - tr.insert(new ItemStack(Items.IRON_INGOT, 64), false, false).getCount();
                for (int i = 0; i < 700; i++) { ItemStack s = tr.extract(x -> x.getItem() == Items.IRON_INGOT && !x.hasTagCompound(), 1, 64, false); out += s.getCount(); most = Math.max(most, s.getCount()); }
                ItemStack sim = tr.extract((IStackFilter) x -> true, 1, 64, true);
                Map<String, Long> b = SelfTest.count(st);
                String k = SelfTest.key(new ItemStack(Items.IRON_INGOT));
                a.merge(k, (long) in - out, Long::sum);
                SelfTest.t(n + "totals", SelfTest.diff(a, b).isEmpty(), in, out, SelfTest.diff(a, b));
                SelfTest.t(n + "moves", in == 32000 && out > 0 && most <= 64 && !sim.isEmpty(), in, out, most);
                t.clear(pos);
            }
        }
    }
}
