package treecheck;

import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.blocks.BlockBranch;
import com.ferreusveritas.dynamictrees.trees.Species;
import com.ferreusveritas.dynamictrees.util.SafeChunkBounds;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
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
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import slimeknights.tconstruct.library.TinkerRegistry;
import slimeknights.tconstruct.library.materials.Material;
import slimeknights.tconstruct.library.tools.ToolCore;
import slimeknights.tconstruct.tools.harvest.TinkerHarvestTools;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Cloud check for packfixes tinkersAxesFullSpeed (SRG names: written for the cloud toolchain).
 * -Dtreecheck.expectSlow=true checks the opposite: TreeChopper alone, or the option switched off.
 */
@Mod(modid = "treecheck", name = "treecheck", version = "1", acceptableRemoteVersions = "*",
        dependencies = "after:packfixes;after:treechopper;after:tconstruct;after:dynamictrees")
public class TreeCheck {
    static final boolean SLOW = Boolean.getBoolean("treecheck.expectSlow");
    static int pass, fail;

    static void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        System.out.println("TREECHECK " + (ok ? "PASS " : "FAIL ") + name + " :: " + detail);
    }

    FakePlayer player;
    WorldServer world;

    static ItemStack tool(ToolCore core, String head, int parts) {
        List<Material> m = new ArrayList<>();
        for (int i = 0; i < parts; i++) m.add(TinkerRegistry.getMaterial(i == 0 ? "wood" : head));
        return core.buildItem(m);
    }

    /** What both the client and the server do on left click, then the per-tick mining progress. */
    float strength(ItemStack held, BlockPos pos, boolean sneak) {
        player.func_184611_a(EnumHand.MAIN_HAND, held);
        player.func_70095_a(sneak);
        ForgeHooks.onLeftClickBlock(player, pos, EnumFacing.NORTH, new Vec3d(0.5, 0.5, 0));
        IBlockState st = world.func_180495_p(pos);
        return st.func_185903_a(player, world, pos);
    }

    static int ticks(float perTick) { return perTick >= 1 ? 1 : (int) Math.ceil(1 / perTick); }

    int woods(BlockPos base) {
        int n = 0;
        for (BlockPos p : BlockPos.func_177980_a(base.func_177982_a(-8, 0, -8), base.func_177982_a(8, 20, 8)))
            if (world.func_180495_p(p).func_177230_c().isWood(world, p)) n++;
        return n;
    }

    void clear(BlockPos base) {
        for (BlockPos p : BlockPos.func_177980_a(base.func_177982_a(-9, 0, -9), base.func_177982_a(9, 22, 9)))
            world.func_180501_a(p, Blocks.field_150350_a.func_176223_P(), 2);
    }

    void vanillaTree(BlockPos base) {
        clear(base);
        for (int i = 0; i < 12; i++) world.func_180501_a(base.func_177981_b(i), Blocks.field_150364_r.func_176223_P(), 2);
    }

    boolean dynamicTree(BlockPos base) {
        clear(base);
        Species oak = TreeRegistry.findSpecies("dynamictrees:oak");
        world.func_180501_a(base.func_177977_b(), Blocks.field_150349_c.func_176223_P(), 2);
        oak.generate(world, base.func_177977_b(), world.func_180494_b(base), new Random(5), 8, SafeChunkBounds.ANY);
        return world.func_180495_p(base).func_177230_c() instanceof BlockBranch;
    }

    void compare(String tree, String name, ItemStack tool, BlockPos base, boolean expectSlow) {
        float sneak = strength(tool, base, true);
        float stand = strength(tool, base, false);
        boolean ok = expectSlow ? stand < sneak * 0.5f : Math.abs(stand - sneak) <= sneak * 1e-4f;
        check(tree + "/" + name, ok && sneak > 0, "logs=" + woods(base) + " sneaking=" + ticks(sneak)
                + " ticks, standing=" + ticks(stand) + " ticks (x" + String.format("%.2f", sneak / stand) + ")");
    }

    void run(String tree, BlockPos base) {
        compare(tree, "hatchet cobalt", tool(TinkerHarvestTools.hatchet, "cobalt", 3), base, SLOW);
        compare(tree, "hatchet iron", tool(TinkerHarvestTools.hatchet, "iron", 3), base, SLOW);
        compare(tree, "mattock cobalt", tool(TinkerHarvestTools.mattock, "cobalt", 3), base, SLOW);
        compare(tree, "lumberaxe cobalt", tool(TinkerHarvestTools.lumberAxe, "cobalt", 4), base, SLOW);
        // vanilla iron axe is handled by vanillaAxesFullSpeed; the diamond axe stays slowed by TreeChopper, except on
        // Dynamic Trees, which TreeChopper leaves alone since 0.7.0
        compare(tree, "vanilla iron axe", new ItemStack(Items.field_151036_c), base, false);
        compare(tree, "vanilla diamond axe", new ItemStack(Items.field_151056_x), base, !tree.startsWith("dynamic"));
    }

    void fell(String tree, BlockPos base, boolean sneak, boolean expectWhole) {
        ItemStack axe = tool(TinkerHarvestTools.hatchet, "cobalt", 3);
        int before = woods(base);
        strength(axe, base, sneak);
        player.field_71134_c.func_180237_b(base);
        int after = woods(base);
        check(tree + "/break " + (sneak ? "sneaking" : "standing"), expectWhole ? after == 0 : after == before - 1,
                "logs " + before + " -> " + after);
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent e) {
        try {
            world = FMLCommonHandler.instance().getMinecraftServerInstance().func_71218_a(0);
            player = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "treecheck"));
            // breaking a block sends a packet to the player: give the fake player an unconnected handler
            player.field_71135_a = new NetHandlerPlayServer(FMLCommonHandler.instance().getMinecraftServerInstance(),
                    new NetworkManager(EnumPacketDirection.SERVERBOUND), player);
            player.field_71134_c.func_73076_a(GameType.SURVIVAL);
            BlockPos base = new BlockPos(8, 150, 8);
            player.func_70107_b(8.5, 150, 6.5);
            player.field_70122_E = true;
            for (BlockPos p : BlockPos.func_177980_a(base.func_177982_a(-9, -3, -9), base.func_177982_a(9, -1, 9)))
                world.func_180501_a(p, Blocks.field_150346_d.func_176223_P(), 2);

            vanillaTree(base);
            run("log tree", base);
            fell("log tree", base, true, false);
            vanillaTree(base);
            fell("log tree", base, false, true);

            check("dynamic tree generated", dynamicTree(base), String.valueOf(world.func_180495_p(base)));
            run("dynamic tree", base);
            // felling of Dynamic Trees happens on a later tick: LuckCheck counts its logs
        } catch (Throwable t) {
            t.printStackTrace();
            fail++;
        }
        System.out.println("TREECHECK RESULT pass=" + pass + " fail=" + fail + " expectSlow=" + SLOW);
        FMLCommonHandler.instance().exitJava(fail == 0 ? 0 : 1, true);
    }
}
