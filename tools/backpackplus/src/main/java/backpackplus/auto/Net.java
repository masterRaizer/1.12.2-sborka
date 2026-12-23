package backpackplus.auto;

import backpackplus.BackpackPlus;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Messages between the autocrafter tab and the server. */
public final class Net {
    /** VIEW without an item shows the goal. */
    public static final int VIEW = 0, CRAFT = 1, GOAL = 2, CLEAR = 3, HUD = 4;
    /** Reply states. */
    public static final int NOTHING = 0, READING = 1, PLAN = 2, FAILED = 3;
    /** What came out of the last press of «Скрафтить». */
    public static final int NO_RESULT = 0, DONE = 1, NO_ROOM = 2, CHANGED = 3, TOO_BIG = 4;
    public static final int MAX_COUNT = 10_000;
    private static final int MAX_LINES = 200;

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(BackpackPlus.ID);

    private Net() {}

    public static void register() {
        CHANNEL.registerMessage(AskHandler.class, Ask.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ReplyHandler.class, Reply.class, 1, Side.CLIENT);
    }

    public static void ask(int slot, int action, ItemStack target, int count, int choice) {
        Ask ask = new Ask();
        ask.slot = slot;
        ask.action = action;
        ask.target = target;
        ask.count = count;
        ask.choice = choice;
        CHANNEL.sendToServer(ask);
    }

    static void send(EntityPlayerMP player, Reply reply) {
        CHANNEL.sendTo(reply, player);
    }

    public static final class Ask implements IMessage {
        public int slot, action, count, choice;
        public ItemStack target = ItemStack.EMPTY;

        @Override
        public void fromBytes(ByteBuf buf) {
            this.slot = buf.readUnsignedByte();
            this.action = buf.readUnsignedByte();
            this.count = buf.readInt();
            this.choice = buf.readInt();
            this.target = ByteBufUtils.readItemStack(buf);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.slot);
            buf.writeByte(this.action);
            buf.writeInt(this.count);
            buf.writeInt(this.choice);
            ByteBufUtils.writeItemStack(buf, this.target);
        }
    }

    /** One row of a list. */
    public static final class Line {
        public final ItemStack stack;
        public final long count;
        public final boolean smelt;

        Line(ItemStack stack, long count, boolean smelt) {
            this.stack = stack;
            this.count = count;
            this.smelt = smelt;
        }
    }

    public static final class Reply implements IMessage {
        public int state, percent, result;
        /** The upgrade place in the open window, -1 = no window. */
        public int slot = -1;
        /** This is the kept goal; show it on the screen too. */
        public boolean goal, hud, enough, rough;
        public ItemStack target = ItemStack.EMPTY;
        public int count = 1, recipe, recipes;
        public final List<Line> parts = new ArrayList<>(), missing = new ArrayList<>(), steps = new ArrayList<>(), fuel = new ArrayList<>();

        @Override
        public void fromBytes(ByteBuf buf) {
            this.state = buf.readUnsignedByte();
            this.percent = buf.readUnsignedByte();
            this.result = buf.readUnsignedByte();
            this.slot = buf.readByte();
            int flags = buf.readUnsignedByte();
            this.goal = (flags & 1) != 0;
            this.hud = (flags & 2) != 0;
            this.enough = (flags & 4) != 0;
            this.rough = (flags & 8) != 0;
            this.target = ByteBufUtils.readItemStack(buf);
            this.count = buf.readInt();
            this.recipe = buf.readInt();
            this.recipes = buf.readInt();
            read(buf, this.parts);
            read(buf, this.missing);
            read(buf, this.steps);
            read(buf, this.fuel);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.state);
            buf.writeByte(this.percent);
            buf.writeByte(this.result);
            buf.writeByte(this.slot);
            buf.writeByte((this.goal ? 1 : 0) | (this.hud ? 2 : 0) | (this.enough ? 4 : 0) | (this.rough ? 8 : 0));
            ByteBufUtils.writeItemStack(buf, this.target);
            buf.writeInt(this.count);
            buf.writeInt(this.recipe);
            buf.writeInt(this.recipes);
            write(buf, this.parts);
            write(buf, this.missing);
            write(buf, this.steps);
            write(buf, this.fuel);
        }

        private static void read(ByteBuf buf, List<Line> lines) {
            for (int n = buf.readUnsignedByte(); n > 0; n--) {
                ItemStack stack = ByteBufUtils.readItemStack(buf);
                lines.add(new Line(stack, new PacketBuffer(buf).readVarLong(), buf.readBoolean()));
            }
        }

        private static void write(ByteBuf buf, List<Line> lines) {
            int n = Math.min(lines.size(), MAX_LINES);
            buf.writeByte(n);
            for (Line line : lines.subList(0, n)) {
                ByteBufUtils.writeItemStack(buf, line.stack);
                new PacketBuffer(buf).writeVarLong(line.count);
                buf.writeBoolean(line.smelt);
            }
        }
    }

    public static final class AskHandler implements IMessageHandler<Ask, IMessage> {
        @Override
        public IMessage onMessage(Ask message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> AutoServer.ask(player, message));
            return null;
        }
    }

    public static final class ReplyHandler implements IMessageHandler<Reply, IMessage> {
        @Override
        public IMessage onMessage(Reply message, MessageContext context) {
            FMLCommonHandler.instance().getWorldThread(context.netHandler).addScheduledTask(() -> AutoClient.accept(message));
            return null;
        }
    }
}
