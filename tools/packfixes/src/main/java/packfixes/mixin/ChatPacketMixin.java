package packfixes.mixin;

import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketChat;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import packfixes.ChatLimit;

/** A chat message over 32767 bytes (/ct nbt on a full backpack) no longer disconnects the player ("String too big"). */
@Mixin(SPacketChat.class)
public abstract class ChatPacketMixin {

    @Redirect(method = "writePacketData", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/PacketBuffer;writeTextComponent(Lnet/minecraft/util/text/ITextComponent;)Lnet/minecraft/network/PacketBuffer;"))
    private PacketBuffer packfixes$limit(PacketBuffer buf, ITextComponent message) {
        return buf.writeString(ChatLimit.toJson(message));
    }
}
