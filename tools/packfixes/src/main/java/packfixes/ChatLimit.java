package packfixes;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

import java.nio.charset.StandardCharsets;

/** Chat messages that do not fit into a packet are shortened instead of disconnecting the player. */
public final class ChatLimit {
    /** Server: config option longChatNoDisconnect. */
    public static volatile boolean enabled = true;
    /** Limit of PacketBuffer.writeString, in bytes. */
    static final int MAX_BYTES = 32767;
    private static final int SHOWN_CHARS = 1500;

    /** JSON of the message for the packet: unchanged when it fits. */
    public static String toJson(ITextComponent message) {
        String json = ITextComponent.Serializer.componentToJson(message);
        // a char takes at most 3 bytes in UTF-8, so normal messages are not encoded twice
        if (!enabled || json.length() <= MAX_BYTES / 3) return json;
        int bytes = json.getBytes(StandardCharsets.UTF_8).length;
        if (bytes <= MAX_BYTES) return json;

        String text = message.getUnformattedText();
        if (text.length() > SHOWN_CHARS) {
            int end = Character.isHighSurrogate(text.charAt(SHOWN_CHARS - 1)) ? SHOWN_CHARS - 1 : SHOWN_CHARS;
            text = text.substring(0, end) + "...";
        }
        ITextComponent note = new TextComponentString("\n[Сообщение слишком длинное для чата (" + bytes / 1024
                + " КБ), показано только начало]");
        note.getStyle().setColor(TextFormatting.YELLOW);
        PackFixes.LOG.warn("Shortened a chat message of {} bytes (limit {}), it would have disconnected the player",
                bytes, MAX_BYTES);
        return ITextComponent.Serializer.componentToJson(new TextComponentString(text).appendSibling(note));
    }

    private ChatLimit() {}
}
