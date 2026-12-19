package pfcheck;

import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.Capabilities;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.AdvancedFeedingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.FeedingUpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.sync.FoodFilterSlotSH;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.mojang.authlib.GameProfile;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Cloud check for packfixes backpackEverlastingFood (SRG names: written for the cloud toolchain). */
@Mod(modid = "pfcheck", name = "pfcheck", version = "1", acceptableRemoteVersions = "*")
public class PfCheck {
    static int pass, fail;

    static void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        System.out.println("PFCHECK " + (ok ? "PASS " : "FAIL ") + name + " :: " + detail);
    }

    static Item item(String id) { return ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)); }
    static ItemStack st(String id, int n) { return new ItemStack(item(id), n); }

    FakePlayer player;
    WorldServer world;

    ItemStack newBackpack(String upgradeId, ItemStack[] filter, ItemStack[] inv) {
        ItemStack bp = st("retro_sophisticated_backpacks:backpack_iron", 1);
        BackpackWrapper w = bp.getCapability(Capabilities.BACKPACK_CAPABILITY, null);
        ItemStack up = st(upgradeId, 1);
        w.getUpgradeItemStackHandler().setStackInSlot(0, up);
        ItemStackHandler f = filterOf(w);
        for (int i = 0; i < filter.length; i++) {
            ItemStack rest = f.insertItem(i, filter[i], false);
            if (!rest.func_190926_b()) System.out.println("PFCHECK note: filter rejected " + filter[i]);
        }
        for (int i = 0; i < inv.length; i++) w.getBackpackItemStackHandler().setStackInSlot(i, inv[i]);
        return bp;
    }

    static ItemStackHandler filterOf(BackpackWrapper w) {
        ItemStack up = w.getUpgradeItemStackHandler().getStackInSlot(0);
        FeedingUpgradeWrapper b = up.getCapability(Capabilities.FEEDING_UPGRADE_CAPABILITY, null);
        if (b != null) return b.getFilterItems();
        return up.getCapability(Capabilities.ADVANCED_FEEDING_UPGRADE_CAPABILITY, null).getFilterItems();
    }

    /** Real path: BackpackItem.onUpdate on a server player, ticksExisted % 20 == 0. */
    void tick(ItemStack bp) {
        player.field_70173_aa = 0;
        bp.func_77973_b().func_77663_a(bp, world, player, 0, false);
    }

    int food() { return player.func_71024_bL().func_75116_a(); }
    void setFood(int f) { player.func_71024_bL().func_75114_a(f); }
    static ItemStack inv(ItemStack bp, int slot) {
        return bp.getCapability(Capabilities.BACKPACK_CAPABILITY, null).getBackpackItemStackHandler().getStackInSlot(slot);
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        try { run(); } catch (Throwable t) { fail++; System.out.println("PFCHECK FAIL exception :: " + t); t.printStackTrace(System.out); }
        System.out.println("PFCHECK RESULT pass=" + pass + " fail=" + fail);
    }

    void run() throws Exception {
        world = FMLCommonHandler.instance().getMinecraftServerInstance().func_71218_a(0);
        player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("41C82C87-7AfB-4024-BA57-13D2C99CAE77"), "[pfcheck]"));
        player.func_70606_j(20f);
        Class<?> ever = Class.forName("artifacts.common.item.ItemEverlastingFood");
        List<Item> evers = new ArrayList<>();
        for (Item it : ForgeRegistries.ITEMS) if (ever.isInstance(it)) evers.add(it);
        check("everlasting items found", evers.size() >= 10, "count=" + evers.size());
        String PORK = "artifacts:everlasting_cooked_porkchop";

        // 1. filter slots accept every everlasting item (basic, advanced, GUI slot handler)
        ItemStack basicUp = st("retro_sophisticated_backpacks:feeding_upgrade", 1);
        ItemStack advUp = st("retro_sophisticated_backpacks:advanced_feeding_upgrade", 1);
        ItemStackHandler bf = basicUp.getCapability(Capabilities.FEEDING_UPGRADE_CAPABILITY, null).getFilterItems();
        ItemStackHandler af = advUp.getCapability(Capabilities.ADVANCED_FEEDING_UPGRADE_CAPABILITY, null).getFilterItems();
        FoodFilterSlotSH sh = new FoodFilterSlotSH(new ModularSlot(new ItemStackHandler(1), 0));
        int okB = 0, okA = 0, okG = 0;
        for (Item it : evers) {
            ItemStack s = new ItemStack(it);
            if (bf.isItemValid(0, s)) okB++;
            if (af.isItemValid(0, s)) okA++;
            if (sh.isItemValid(s)) okG++;
        }
        check("1a basic filter slot accepts all everlasting", okB == evers.size(), okB + "/" + evers.size());
        check("1b advanced filter slot accepts all everlasting", okA == evers.size(), okA + "/" + evers.size());
        check("1c GUI filter slot accepts all everlasting", okG == evers.size(), okG + "/" + evers.size());
        check("1d insertItem into basic filter", bf.insertItem(0, st(PORK, 1), false).func_190926_b() && bf.getStackInSlot(0).func_77973_b() == item(PORK), "slot0=" + bf.getStackInSlot(0));
        check("1e bread still accepted, dirt rejected", bf.isItemValid(1, st("minecraft:bread", 1)) && !bf.isItemValid(1, st("minecraft:dirt", 1)), "");

        // 2. basic upgrade eats everlasting, it is not used up
        ItemStack bp = newBackpack("retro_sophisticated_backpacks:feeding_upgrade", new ItemStack[]{st(PORK, 1)}, new ItemStack[]{st(PORK, 1)});
        setFood(6); tick(bp);
        check("2 basic upgrade feeds from everlasting porkchop", food() == 14 && inv(bp, 0).func_77973_b() == item(PORK) && inv(bp, 0).func_190916_E() == 1, "food 6->" + food() + ", slot0=" + inv(bp, 0));
        setFood(6); tick(bp); tick(bp);
        check("2b eats again (not used up), stops when no waste possible", food() == 14 && inv(bp, 0).func_190916_E() == 1, "food 6->" + food());

        // 3. priority: everlasting before bread
        bp = newBackpack("retro_sophisticated_backpacks:feeding_upgrade", new ItemStack[]{st(PORK, 1), st("minecraft:bread", 1)}, new ItemStack[]{st("minecraft:bread", 5), st(PORK, 1)});
        setFood(6); tick(bp);
        check("3 everlasting eaten before bread", food() == 14 && inv(bp, 0).func_190916_E() == 5 && inv(bp, 1).func_190916_E() == 1, "food=" + food() + " bread=" + inv(bp, 0).func_190916_E());

        // 4. filter survives save/load (BackpackDataFixer runs on load)
        NBTTagCompound tag = bp.func_77955_b(new NBTTagCompound());
        ItemStack bp2 = new ItemStack(tag);
        ItemStack f0 = filterOf(bp2.getCapability(Capabilities.BACKPACK_CAPABILITY, null)).getStackInSlot(0);
        check("4a everlasting stays in filter after save/load (backpack)", f0.func_77973_b() == item(PORK), "filter0=" + f0);
        FeedingUpgradeWrapper w1 = basicUp.getCapability(Capabilities.FEEDING_UPGRADE_CAPABILITY, null);
        NBTTagCompound wt = w1.serializeNBT();
        FeedingUpgradeWrapper w2 = st("retro_sophisticated_backpacks:feeding_upgrade", 1).getCapability(Capabilities.FEEDING_UPGRADE_CAPABILITY, null);
        w2.deserializeNBT(wt);
        check("4b everlasting stays in filter after upgrade deserialize", w2.getFilterItems().getStackInSlot(0).func_77973_b() == item(PORK), "filter0=" + w2.getFilterItems().getStackInSlot(0));
        setFood(6); tick(bp2);
        check("4c reloaded backpack still feeds", food() == 14, "food 6->" + food());

        // 5. advanced: eat when hurt
        bp = newBackpack("retro_sophisticated_backpacks:advanced_feeding_upgrade", new ItemStack[]{st(PORK, 1)}, new ItemStack[]{st(PORK, 1)});
        AdvancedFeedingUpgradeWrapper adv = bp.getCapability(Capabilities.BACKPACK_CAPABILITY, null).getUpgradeItemStackHandler().getStackInSlot(0).getCapability(Capabilities.ADVANCED_FEEDING_UPGRADE_CAPABILITY, null);
        adv.setHungerFeedingStrategy(AdvancedFeedingUpgradeWrapper.FeedingStrategy.Hunger.FULL);
        adv.setHealthFeedingStrategy(AdvancedFeedingUpgradeWrapper.FeedingStrategy.HEALTH.IGNORE);
        player.func_70606_j(5f); setFood(19); tick(bp);
        check("5a advanced FULL + health IGNORE, hurt, food 19: does not eat (would waste)", food() == 19, "food=" + food());
        adv.setHealthFeedingStrategy(AdvancedFeedingUpgradeWrapper.FeedingStrategy.HEALTH.ALWAYS);
        setFood(19); tick(bp);
        check("5b advanced health ALWAYS, hurt: eats everlasting", food() == 20 && inv(bp, 0).func_190916_E() == 1, "food 19->" + food());
        player.func_70606_j(20f);
        setFood(6); adv.setHealthFeedingStrategy(AdvancedFeedingUpgradeWrapper.FeedingStrategy.HEALTH.IGNORE); tick(bp);
        check("5c advanced FULL, food 6: eats", food() == 14, "food 6->" + food());

        // 6. regression: normal food, option off
        bp = newBackpack("retro_sophisticated_backpacks:feeding_upgrade", new ItemStack[]{st("minecraft:bread", 1)}, new ItemStack[]{st("minecraft:bread", 5), st(PORK, 1)});
        setFood(6); tick(bp);
        check("6a bread-only filter: eats bread, ignores everlasting not in filter", food() == 11 && inv(bp, 0).func_190916_E() == 4, "food 6->" + food() + " bread=" + inv(bp, 0).func_190916_E());
        Class<?> fix = Class.forName("packfixes.BackpackFoodFix");
        fix.getField("enabled").setBoolean(null, false);
        ItemStackHandler bf2 = st("retro_sophisticated_backpacks:feeding_upgrade", 1).getCapability(Capabilities.FEEDING_UPGRADE_CAPABILITY, null).getFilterItems();
        check("6b option off: filter rejects everlasting", !bf2.isItemValid(0, st(PORK, 1)) && bf2.isItemValid(0, st("minecraft:bread", 1)), "");
        ItemStack bpOff = new ItemStack(tag);
        setFood(6); tick(bpOff);
        check("6c option off: bread eaten instead of everlasting", food() == 11, "food 6->" + food());
        fix.getField("enabled").setBoolean(null, true);
    }
}
