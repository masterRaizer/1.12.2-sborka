package chestplus;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;

/** The new chests. No ticking: the lid is computed from the time of the last change. */
public class TileBigChest extends TileEntity implements IBigStore {
    private static final float LID_SPEED = 0.1F;
    private NonNullList<ItemStack> cells;
    private UpgradeInv upgrades;
    private final StoreHandler handler = new StoreHandler(this);
    private EnumFacing facing = EnumFacing.NORTH;
    private String name = "";
    private boolean packed;
    private String loadedFrom;
    private int users;
    private float lidFrom;
    private long lidSince;

    public TileBigChest() {
        this(Tier.NETHERITE);
    }

    public TileBigChest(Tier tier) {
        this.setTier(tier);
    }

    private void setTier(Tier tier) {
        this.cells = NonNullList.withSize(tier.cells, ItemStack.EMPTY);
        this.upgrades = new UpgradeInv(this, tier.upgrades);
    }

    public Tier tier() {
        for (Tier tier : Tier.VALUES) {
            if (tier.cells == this.cells.size()) {
                return tier;
            }
        }
        return Tier.NETHERITE;
    }

    // --- store ---

    @Override
    public NonNullList<ItemStack> cpCells() {
        return this.cells;
    }

    @Override
    public UpgradeInv cpUpgrades() {
        return this.upgrades;
    }

    @Override
    public boolean cpKeepsContents() {
        return !this.isEmpty() || !this.upgrades.isEmpty();
    }

    @Override
    public boolean cpPacked() {
        return this.packed;
    }

    @Override
    public void cpSetPacked(boolean packed) {
        this.packed = packed;
    }

    @Override
    public String cpLoadedFrom() {
        return this.loadedFrom;
    }

    @Override
    public void cpSetLoadedFrom(String id) {
        this.loadedFrom = id;
    }

    // --- saving ---

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        this.writeLook(tag);
        Cells.write(tag, "Cells", this.cells);
        this.upgrades.write(tag);
        return tag;
    }

    private NBTTagCompound writeLook(NBTTagCompound tag) {
        tag.setByte("tier", (byte) this.tier().ordinal());
        tag.setByte("facing", (byte) this.facing.getIndex());
        if (!this.name.isEmpty()) {
            tag.setString("CustomName", this.name);
        }
        return tag;
    }

    private void readLook(NBTTagCompound tag) {
        this.facing = EnumFacing.byIndex(tag.getByte("facing"));
        this.name = tag.getString("CustomName");
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        Tier tier = Tier.of(tag.getByte("tier"));
        if (tier != this.tier()) {
            this.setTier(tier);
        }
        this.readLook(tag);
        if (!Cells.read(tag, "Cells", this.cells)) {
            ChestPlus.LOG.error("Broken chest data at {}: {}", this.pos, tag);
        }
        this.upgrades.read(tag);
        Packing.readSlim(this, tag);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return this.writeLook(super.getUpdateTag());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        this.readFromNBT(tag);
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.writeLook(new NBTTagCompound()));
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        this.readLook(packet.getNbtCompound());
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState before, IBlockState after) {
        return before.getBlock() != after.getBlock();
    }

    // --- look ---

    public EnumFacing facing() {
        return this.facing;
    }

    public void setFacing(EnumFacing facing) {
        this.facing = facing;
        this.markDirty();
        if (this.world != null && !this.world.isRemote) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
        }
    }

    public void setCustomName(String name) {
        this.name = name;
    }

    public float lid(float partialTicks) {
        if (this.world == null) {
            return 0;
        }
        float moved = (this.world.getTotalWorldTime() - this.lidSince + partialTicks) * LID_SPEED;
        return MathHelper.clamp(this.users > 0 ? this.lidFrom + moved : this.lidFrom - moved, 0F, 1F);
    }

    @Override
    public boolean receiveClientEvent(int id, int value) {
        if (id != 1) {
            return super.receiveClientEvent(id, value);
        }
        if (value > 0 != this.users > 0) {
            this.lidFrom = this.lid(0);
            this.lidSince = this.world.getTotalWorldTime();
        }
        this.users = value;
        return true;
    }

    private void users(int change, SoundEvent sound) {
        int before = this.users;
        this.users = Math.max(0, before + change);
        this.world.addBlockEvent(this.pos, this.getBlockType(), 1, this.users);
        if (before > 0 != this.users > 0) {
            this.world.playSound(null, this.pos, sound, SoundCategory.BLOCKS, 0.5F, this.world.rand.nextFloat() * 0.1F + 0.9F);
        }
    }

    @Override
    public void openInventory(EntityPlayer player) {
        if (!player.isSpectator() && !this.world.isRemote) {
            this.users(1, SoundEvents.BLOCK_CHEST_OPEN);
        }
    }

    @Override
    public void closeInventory(EntityPlayer player) {
        if (!player.isSpectator() && !this.world.isRemote && !this.isInvalid()) {
            this.users(-1, SoundEvents.BLOCK_CHEST_CLOSE);
        }
    }

    // --- inventory ---

    @Override
    public int getSizeInventory() {
        return this.cells.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack cell : this.cells) {
            if (!cell.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return this.cells.get(index);
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack out = ItemStackHelper.getAndSplit(this.cells, index, count);
        if (!out.isEmpty()) {
            this.markDirty();
        }
        return out;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        this.markDirty();
        return ItemStackHelper.getAndRemove(this.cells, index);
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        this.cells.set(index, stack);
        this.markDirty();
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUsableByPlayer(EntityPlayer player) {
        return this.world.getTileEntity(this.pos) == this && player.getDistanceSqToCenter(this.pos) <= 64;
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return !Packing.isPacked(stack);
    }

    @Override
    public int getField(int id) {
        return 0;
    }

    @Override
    public void setField(int id, int value) {}

    @Override
    public int getFieldCount() {
        return 0;
    }

    @Override
    public void clear() {
        this.cells.clear();
        this.markDirty();
    }

    @Override
    public String getName() {
        return this.hasCustomName() ? this.name : "tile.chestplus." + this.tier().name + ".name";
    }

    @Override
    public boolean hasCustomName() {
        return !this.name.isEmpty();
    }

    @Override
    public ITextComponent getDisplayName() {
        return this.hasCustomName() ? new TextComponentString(this.name) : new TextComponentTranslation(this.getName());
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, side);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
            ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.handler) : super.getCapability(capability, side);
    }
}
