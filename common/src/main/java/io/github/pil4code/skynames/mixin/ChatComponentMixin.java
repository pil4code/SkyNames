package io.github.pil4code.skynames.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.pil4code.skynames.PersonalStyle;
import io.github.pil4code.skynames.PlayerOverrides;
import io.github.pil4code.skynames.ChatNameClick;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
    /** Chat Patches brings back old server chat as messages of its own, and marks them. */
    @Unique
    private static boolean skynames$restored(GuiMessage message) {
        return message.tag() != null && "Restored".equals(message.tag().logTag());
    }

    @WrapOperation(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"))
    private List<FormattedCharSequence> skynames$styleChatLines(
            GuiMessage message, Font font, int width, Operation<List<FormattedCharSequence>> split) {
        if (message.source() != GuiMessageSource.SYSTEM_SERVER && !skynames$restored(message)) {
            return split.call(message, font, width).stream().map(PersonalStyle::animateChat).toList();
        }
        if (!PersonalStyle.isSkyBlock(Minecraft.getInstance())) {
            return split.call(message, font, width);
        }
        return ChatNameClick.lines(message.content(), PlayerOverrides::styleChat, text -> {
            if (text == message.content()) return split.call(message, font, width);
            var copy = new GuiMessage(message.addedTime(), text, message.signature(), message.source(), message.tag());
            return ChatNameClick.picking ? copy.splitLines(font, width) : split.call(copy, font, width);
        });
    }
}
