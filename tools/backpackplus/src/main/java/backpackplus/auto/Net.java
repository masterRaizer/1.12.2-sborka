package backpackplus.auto;

import backpackplus.BackpackPlus;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fluids.Fluid;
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
    private static final int MAX_LINES = 200, MAX_HINTS = 64, MAX_WAYS = 40, MAX_PARTS = 16, MAX_KINDS = 16;
    /** How a row is made. */
    public static final int TABLE = 0, FURNACE = 1, MACHINE = 2;

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(BackpackPlus.ID);

    private Net() {}

    public static void register() {
        CHANNEL.registerMessage(AskHandler.class, Ask.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ReplyHandler.class, Reply.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(HintsHandler.class, Hints.class, 2, Side.SERVER);
    }

    /** The fluid this stack stands for, counted in millibuckets; null = an item. */
    public static Fluid fluidOf(ItemStack stack) {
        return Machines.fluidOf(stack);
    }

    /** Backpacks carry capabilities that differ on the two sides, so only the type and NBT count. */
    public static boolean same(ItemStack a, ItemStack b) {
        return a.getItem() == b.getItem() && a.getMetadata() == b.getMetadata() && Objects.equals(a.getTagCompound(), b.getTagCompound());
    }

    public static void tell(List<Hint> hints) {
        Hints message = new Hints();
        message.hints.addAll(hints);
        CHANNEL.sendToServer(message);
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

    /** The plain way: the usual one adds to a backpack things that the recipe result does not have. */
    private static void writeStack(ByteBuf buf, ItemStack stack) {
        buf.writeInt(stack.isEmpty() ? -1 : Item.getIdFromItem(stack.getItem()));
        if (!stack.isEmpty()) {
            buf.writeShort(stack.getMetadata());
            ByteBufUtils.writeTag(buf, stack.getTagCompound());
        }
    }

    private static ItemStack readStack(ByteBuf buf) {
        int id = buf.readInt();
        if (id < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(Item.getItemById(id), 1, buf.readShort());
        stack.setTagCompound(ByteBufUtils.readTag(buf));
        return stack;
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
            this.target = readStack(buf);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.slot);
            buf.writeByte(this.action);
            buf.writeInt(this.count);
            buf.writeInt(this.choice);
            writeStack(buf, this.target);
        }
    }

    /** One row of a list. */
    public static final class Line {
        public final ItemStack stack;
        /** For a missing item: how many to get and how many are there already. */
        public final long count, have;
        public final int kind;

        Line(ItemStack stack, long count, long have, int kind) {
            this.stack = stack;
            this.count = count;
            this.have = have;
            this.kind = kind;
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
            this.target = readStack(buf);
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
            writeStack(buf, this.target);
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
                ItemStack stack = readStack(buf);
                PacketBuffer numbers = new PacketBuffer(buf);
                lines.add(new Line(stack, numbers.readVarLong(), numbers.readVarLong(), buf.readUnsignedByte()));
            }
        }

        private static void write(ByteBuf buf, List<Line> lines) {
            int n = Math.min(lines.size(), MAX_LINES);
            buf.writeByte(n);
            for (Line line : lines.subList(0, n)) {
                writeStack(buf, line.stack);
                new PacketBuffer(buf).writeVarLong(line.count).writeVarLong(line.have);
                buf.writeByte(line.kind);
            }
        }
    }

    /** A slot of a machine recipe: any of the stacks. */
    public static final class Part {
        public final List<ItemStack> stacks = new ArrayList<>();
        public int amount = 1;
    }

    public static final class Way {
        public int count = 1;
        public final List<Part> parts = new ArrayList<>();

        @Override
        public String toString() {
            StringBuilder text = new StringBuilder().append(this.count).append(":");
            for (Part part : this.parts) {
                ItemStack first = part.stacks.get(0);
                text.append(" ").append(part.amount).append(" ").append(first.getItem().getRegistryName()).append("@").append(first.getMetadata())
                    .append(first.hasTagCompound() ? first.getTagCompound() : "");
            }
            return text.toString();
        }
    }

    /** All ways to make an item in machines; none = the client knows no source of it. */
    public static final class Hint {
        public final ItemStack out;
        public final List<Way> ways = new ArrayList<>();

        public Hint(ItemStack out) {
            this.out = out;
        }

        public static ItemStack fluid(Fluid fluid) {
            return Machines.fluid(fluid);
        }

        @Override
        public String toString() {
            return this.out + (this.out.hasTagCompound() ? this.out.getTagCompound().toString() : "") + " <- " + this.ways;
        }

        public void write(ByteBuf buf) {
            writeStack(buf, this.out);
            buf.writeByte(Math.min(MAX_WAYS, this.ways.size()));
            for (Way way : this.ways.subList(0, Math.min(MAX_WAYS, this.ways.size()))) {
                buf.writeInt(way.count);
                buf.writeByte(way.parts.size());
                for (Part part : way.parts) {
                    buf.writeInt(part.amount);
                    int kinds = Math.min(MAX_KINDS, part.stacks.size());
                    buf.writeByte(kinds);
                    part.stacks.subList(0, kinds).forEach(stack -> writeStack(buf, stack));
                }
            }
        }

        private static Hint read(ByteBuf buf) {
            Hint hint = new Hint(readStack(buf));
            for (int n = limit(buf, MAX_WAYS); n > 0; n--) {
                Way way = new Way();
                way.count = buf.readInt();
                for (int p = limit(buf, MAX_PARTS); p > 0; p--) {
                    Part part = new Part();
                    part.amount = Math.min(1_000_000, buf.readInt());
                    for (int k = limit(buf, MAX_KINDS); k > 0; k--) {
                        part.stacks.add(readStack(buf));
                    }
                    way.parts.add(part);
                }
                hint.ways.add(way);
            }
            return hint;
        }

        private static int limit(ByteBuf buf, int max) {
            int n = buf.readUnsignedByte();
            if (n > max) {
                throw new DecoderException("Too long list in a machine recipe: " + n);
            }
            return n;
        }
    }

    /** Machine recipes for the missing items of the last answer. */
    public static final class Hints implements IMessage {
        final List<Hint> hints = new ArrayList<>();

        @Override
        public void fromBytes(ByteBuf buf) {
            for (int n = Hint.limit(buf, MAX_HINTS); n > 0; n--) {
                this.hints.add(Hint.read(buf));
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.hints.size());
            this.hints.forEach(hint -> hint.write(buf));
        }
    }

    public static final class HintsHandler implements IMessageHandler<Hints, IMessage> {
        @Override
        public IMessage onMessage(Hints message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> AutoServer.hints(player, message.hints));
            return null;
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
