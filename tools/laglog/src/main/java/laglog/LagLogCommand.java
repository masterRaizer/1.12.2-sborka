package laglog;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

/** /laglog: the causes since the server start, for operators and the console. */
final class LagLogCommand extends CommandBase {
    private final LagLog mod;

    LagLogCommand(LagLog mod) {
        this.mod = mod;
    }

    @Override
    public String getName() {
        return LagLog.ID;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/laglog";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        Watcher watcher = mod.watcher();
        if (watcher == null) return;
        for (String line : watcher.total().split("\n")) sender.sendMessage(new TextComponentString(line));
    }
}
