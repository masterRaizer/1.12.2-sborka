package chestplus;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public class BlockBigChest extends Block {
    public static final PropertyEnum<Tier> TIER = PropertyEnum.create("tier", Tier.class);
    private static final AxisAlignedBB BOX = new AxisAlignedBB(0.0625, 0, 0.0625, 0.9375, 0.875, 0.9375);

    public BlockBigChest() {
        super(Material.IRON);
        this.setRegistryName(ChestPlus.ID, "big_chest");
        this.setTranslationKey("chestplus.big_chest");
        this.setHardness(3F);
        this.setSoundType(SoundType.METAL);
        this.setDefaultState(this.blockState.getBaseState().withProperty(TIER, Tier.NETHERITE));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, TIER);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(TIER, Tier.of(meta));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(TIER).ordinal();
    }

    @Override
    public int damageDropped(IBlockState state) {
        return this.getMetaFromState(state);
    }

    @Override
    public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> list) {
        for (Tier tier : Tier.VALUES) {
            list.add(new ItemStack(this, 1, tier.ordinal()));
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOX;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileBigChest(state.getValue(TIER));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
        EnumFacing side, float x, float y, float z) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof TileBigChest && !world.isSideSolid(pos.up(), EnumFacing.DOWN)) {
            player.openGui(ChestPlus.instance, 0, world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileBigChest) {
            if (stack.hasDisplayName()) {
                ((TileBigChest) te).setCustomName(stack.getDisplayName());
            }
            ((TileBigChest) te).setFacing(placer.getHorizontalFacing().getOpposite());
            Packing.onPlaced(world, te, placer, stack);
        }
    }

    private ItemStack chest(IBlockState state) {
        return new ItemStack(this, 1, this.getMetaFromState(state));
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileBigChest) {
            Packing.onBreak(world, pos, (TileBigChest) te, this.chest(state));
            world.updateComparatorOutputLevel(pos, this);
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        TileEntity te = world.getTileEntity(pos);
        if (!Packing.noUsualDrop(world, pos, te)) {
            drops.add(named(this.chest(state), te));
        }
    }

    private static ItemStack named(ItemStack stack, @Nullable TileEntity te) {
        if (te instanceof TileBigChest && ((TileBigChest) te).hasCustomName()) {
            stack.setStackDisplayName(((TileBigChest) te).getName());
        }
        return stack;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack tool) {
        if (te instanceof TileBigChest && (((TileBigChest) te).cpPacked() || ((TileBigChest) te).hasCustomName())) {
            player.addStat(StatList.getBlockStats(this));
            player.addExhaustion(0.005F);
            if (!((TileBigChest) te).cpPacked()) {
                spawnAsEntity(world, pos, named(this.chest(state), te));
            }
            return;
        }
        super.harvestBlock(world, player, pos, state, te, tool);
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
        TileEntity te = world.getTileEntity(pos);
        return te != null && te.receiveClientEvent(id, param);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileBigChest ? Cells.comparator((TileBigChest) te) : 0;
    }

    @Override
    public EnumFacing[] getValidRotations(World world, BlockPos pos) {
        return EnumFacing.HORIZONTALS;
    }

    @Override
    public boolean rotateBlock(World world, BlockPos pos, EnumFacing axis) {
        TileEntity te = world.getTileEntity(pos);
        if (world.isRemote || axis.getAxis() != EnumFacing.Axis.Y || !(te instanceof TileBigChest)) {
            return false;
        }
        ((TileBigChest) te).setFacing(((TileBigChest) te).facing().rotateY());
        return true;
    }
}
