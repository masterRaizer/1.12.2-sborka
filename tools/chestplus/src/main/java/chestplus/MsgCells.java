package chestplus;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.items.ItemHandlerHelper;

/** Changed cells of the open chest with their full counts. */
public class MsgCells implements IMessage {
    public int window;
    public int[] slots;
    public ItemStack[] stacks;

    public MsgCells() {}

    MsgCells(int window, List<Integer> cells, NonNullList<ItemStack> all) {
        this.window = window;
        this.slots = new int[cells.size()];
        this.stacks = new ItemStack[cells.size()];
        for (int i = 0; i < this.slots.length; i++) {
            this.slots[i] = cells.get(i);
            this.stacks[i] = all.get(this.slots[i]).copy();
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.window);
        buf.writeShort(this.slots.length);
        for (int i = 0; i < this.slots.length; i++) {
            ItemStack one = this.stacks[i];
            buf.writeShort(this.slots[i]);
            buf.writeInt(one.getCount());
            if (!one.isEmpty()) {
                // the vanilla writer keeps only a byte of the count, and one message may be written twice
                ByteBufUtils.writeItemStack(buf, ItemHandlerHelper.copyStackWithSize(one, 1));
            }
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.window = buf.readInt();
        this.slots = new int[buf.readUnsignedShort()];
        this.stacks = new ItemStack[this.slots.length];
        for (int i = 0; i < this.slots.length; i++) {
            this.slots[i] = buf.readUnsignedShort();
            int count = buf.readInt();
            this.stacks[i] = ItemStack.EMPTY;
            if (count > 0) {
                this.stacks[i] = ByteBufUtils.readItemStack(buf);
                this.stacks[i].setCount(count);
            }
        }
    }

    public static class Handler implements IMessageHandler<MsgCells, IMessage> {
        @Override
        public IMessage onMessage(MsgCells msg, MessageContext ctx) {
            ChestPlus.proxy.cells(msg);
            return null;
        }
    }
}
