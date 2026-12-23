package treecheck;

import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.util.SafeChunkBounds;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import slimeknights.tconstruct.library.TinkerRegistry;
import slimeknights.tconstruct.library.materials.Material;
import slimeknights.tconstruct.library.tools.ToolCore;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.harvest.TinkerHarvestTools;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Dev-only cloud check of packfixes 0.7.0 (Luck on Tinkers axes = more logs), compiled against SRG names.
 * -Dtreecheck.off=true: expectations with dynamicTreesFellThemselves and tinkersLuckMoreLogs turned off.
 * Fells trees through the real left click and block break, waits for falling trees to land, counts the dropped logs.
 */
@Mod(modid = "treecheck", name = "treecheck", version = "1", acceptableRemoteVersions = "*",
        dependencies = "after:treechopper;after:tconstruct;after:dynamictrees")
public class LuckCheck {

    private static final int WAIT_TICKS = 300;
    private WorldServer world;
    private int ticks = -1, count, pass, fail;
    private final List<Case> cases = new ArrayList<>();

    private enum Tree { LEAVES, PLACED_LEAVES, PILLAR, DYNAMIC }

    private static class Case { String name; BlockPos base; int logs; }

    private static ItemStack tinkers(ToolCore tool, int parts, int luck) {
        List<Material> materials = new ArrayList<>();
        for (int i = 0; i < parts; i++) materials.add(TinkerRegistry.getMaterial(i == 0 ? "wood" : "iron"));
        return enchanted(tool.buildItem(materials), luck);
    }

    private static ItemStack enchanted(ItemStack stack, int luck) {
        if (luck > 0) stack.func_77966_a(Enchantments.field_185308_t, luck);
        return stack;
    }

    /** Luck put on with lapis, the way a player does it. */
    private static ItemStack lapis(ItemStack stack, int amount) throws Exception {
        for (int i = 0; i < amount; i++) TinkerModifiers.modLuck.apply(stack);
        return stack;
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) throws Exception {
        world = FMLCommonHandler.instance().getMinecraftServerInstance().func_71218_a(0);
        // Tinkers takes total world time 0 for "hands were switched" and moves the tool to the off hand
        world.func_72912_H().func_82572_b(1000);
        // entities only tick with loaded chunks 32 blocks around them; without players nothing else loads those
        BlockPos spawn = world.func_175694_M();
        for (int x = -10; x <= 9; x++) for (int z = -10; z <= 9; z++) {
            world.func_72964_e((spawn.func_177958_n() >> 4) + x, (spawn.func_177952_p() >> 4) + z);
        }
        ToolCore hatchet = TinkerHarvestTools.hatchet, lumber = TinkerHarvestTools.lumberAxe;
        boolean off = Boolean.getBoolean("treecheck.off");
        int[] levels = {0, 1, 3, 5, 30}, logs = {12, 15, 21, 27, 72}, dyn = {6, 8, 11, 15, 40};
        for (int i = 0; i < levels.length; i++) {
            int l = levels[i];
            fell("log tree, hatchet, luck " + l, Tree.LEAVES, tinkers(hatchet, 3, l), false, off ? 12 : logs[i]);
            fell("log tree, lumber axe, luck " + l, Tree.LEAVES, tinkers(lumber, 4, l), false, off ? 12 : logs[i]);
            fell("dynamic oak standing, lumber axe, luck " + l, Tree.DYNAMIC, tinkers(lumber, 4, l), false, off ? 0 : dyn[i]);
            fell("dynamic oak sneaking, lumber axe, luck " + l, Tree.DYNAMIC, tinkers(lumber, 4, l), true, off && l == 30 ? 58 : dyn[i]);
        }
        fell("log tree, hatchet, 360 lapis", Tree.LEAVES, lapis(tinkers(hatchet, 3, 0), 360), false, off ? 12 : 21);
        fell("dynamic oak standing, hatchet, luck 3", Tree.DYNAMIC, tinkers(hatchet, 3, 3), false, off ? 0 : 11);
        fell("dynamic oak standing, diamond axe", Tree.DYNAMIC, new ItemStack(Items.field_151056_x), false, off ? 0 : 6);
        fell("pillar without leaves, luck 5", Tree.PILLAR, tinkers(hatchet, 3, 5), false, 12);
        fell("pillar with placed leaves, luck 5", Tree.PLACED_LEAVES, tinkers(hatchet, 3, 5), false, 12);
        fell("log tree, diamond axe, fortune 3", Tree.LEAVES, enchanted(new ItemStack(Items.field_151056_x), 3), false, 12);
        fell("one log sneaking, hatchet, luck 4", Tree.LEAVES, tinkers(hatchet, 3, 4), true, off ? 1 : 2);
        fell("whole tree sneaking (Tinkers fells it), lumber axe, luck 4", Tree.LEAVES, tinkers(lumber, 4, 4), true, off ? 12 : 24);
        fell("one log sneaking, hatchet, luck 0", Tree.LEAVES, tinkers(hatchet, 3, 0), true, 1);
        fell("one log sneaking, pillar, luck 4", Tree.PILLAR, tinkers(hatchet, 3, 4), true, 1);
        ticks = 0;
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void fell(String name, Tree tree, ItemStack tool, boolean sneak, int logs) {
        BlockPos spawn = world.func_175694_M();
        BlockPos base = new BlockPos((spawn.func_177958_n() & ~15) - 88 + (count % 6) * 32,
                4, (spawn.func_177952_p() & ~15) - 88 + (count / 6) * 32);
        count++;
        // a flat world can have a village here: its houses and logs would change the count
        for (BlockPos pos : BlockPos.func_177980_a(base.func_177982_a(-15, 0, -15), base.func_177982_a(15, 24, 15))) {
            if (!world.func_175623_d(pos)) world.func_180501_a(pos, Blocks.field_150350_a.func_176223_P(), 2);
        }
        for (BlockPos pos : BlockPos.func_177980_a(base.func_177982_a(-15, -1, -15), base.func_177982_a(15, -1, 15))) {
            world.func_180501_a(pos, Blocks.field_150349_c.func_176223_P(), 2);
        }
        if (tree == Tree.DYNAMIC) {
            TreeRegistry.findSpecies("dynamictrees:oak").generate(world, base.func_177977_b(), world.func_180494_b(base),
                    new Random(5), 8, SafeChunkBounds.ANY);
        } else {
            for (int y = 0; y < 12; y++) world.func_180501_a(base.func_177981_b(y), Blocks.field_150364_r.func_176223_P(), 2);
            if (tree != Tree.PILLAR) {
                IBlockState leaves = Blocks.field_150362_t.func_176223_P()
                        .func_177226_a(BlockLeaves.field_176237_a, tree == Tree.LEAVES)
                        .func_177226_a(BlockLeaves.field_176236_b, false);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    for (int y = 11; y < 13; y++) {
                        BlockPos leaf = base.func_177982_a(x, y, z);
                        if (world.func_175623_d(leaf)) world.func_180501_a(leaf, leaves, 2);
                    }
                }
            }
        }
        FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "luck" + count));
        player.field_71135_a = new NetHandlerPlayServer(FMLCommonHandler.instance().getMinecraftServerInstance(),
                new NetworkManager(EnumPacketDirection.SERVERBOUND), player);
        player.field_71134_c.func_73076_a(GameType.SURVIVAL);
        player.func_70107_b(base.func_177958_n() + 0.5, 4, base.func_177952_p() - 1.5);
        player.func_184611_a(EnumHand.MAIN_HAND, tool);
        player.func_70095_a(sneak);
        int level = EnchantmentHelper.func_77506_a(Enchantments.field_185308_t, tool);
        ForgeHooks.onLeftClickBlock(player, base, EnumFacing.NORTH, new Vec3d(0.5, 0.5, 0));
        player.field_71134_c.func_180237_b(base);
        System.out.println("[LUCKCHECK] " + name + ": level " + level + ", tool after " + player.func_184614_ca()
                + " x" + player.func_184614_ca().func_190916_E() + ", offhand " + player.func_184592_cb());
        Case c = new Case();
        c.name = name;
        c.base = base;
        c.logs = logs;
        cases.add(c);
    }

    private int logsAround(BlockPos base) {
        int logs = 0;
        for (Entity entity : world.field_72996_f) {
            if (!(entity instanceof EntityItem) || Math.abs(entity.field_70165_t - base.func_177958_n()) > 15.5
                    || Math.abs(entity.field_70161_v - base.func_177952_p()) > 15.5) continue;
            ItemStack stack = ((EntityItem) entity).func_92059_d();
            if (Block.func_149634_a(stack.func_77973_b()) == Blocks.field_150364_r) logs += stack.func_190916_E();
        }
        return logs;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ticks < 0) return;
        world.func_82742_i(); // keep the world ticking without players
        if (++ticks < WAIT_TICKS) return;
        ticks = -1;
        for (Case c : cases) {
            int logs = logsAround(c.base);
            boolean ok = logs == c.logs;
            if (ok) pass++; else fail++;
            System.out.println("[LUCKCHECK] " + (ok ? "PASS " : "FAIL ") + c.name + ": " + logs + " logs, expected " + c.logs);
        }
        System.out.println("[LUCKCHECK] DONE pass=" + pass + " fail=" + fail);
        FMLCommonHandler.instance().exitJava(fail == 0 ? 0 : 1, true);
    }
}
