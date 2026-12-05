package com.yourname.levelcolors.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yourname.levelcolors.PersonalStyle;
import com.yourname.levelcolors.PlayerOverrides;
import com.yourname.levelcolors.ChatNameClick;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
    @WrapOperation(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"))
    private List<FormattedCharSequence> skynames$styleChatLines(
            GuiMessage message, Font font, int width, Operation<List<FormattedCharSequence>> split) {
        if (message.source() != GuiMessageSource.SYSTEM_SERVER) {
            return split.call(message, font, width).stream().map(PersonalStyle::animateChat).toList();
        }
        if (!PersonalStyle.isSkyBlock(Minecraft.getInstance())) {
            return split.call(message, font, width);
        }
        Map<String, String> insertions = new HashMap<>();
        Component marked = PersonalStyle.markChatName(message.content(), (name, style) -> {
            String marker = ChatNameClick.PREFIX + name + ":" + insertions.size();
            insertions.put(marker, style.getInsertion());
            return style.withInsertion(marker);
        });
        if (marked == message.content()) {
            return split.call(message, font, width);
        }
        Component styled = PlayerOverrides.styleChat(marked);
        GuiMessage display = new GuiMessage(message.addedTime(), styled, message.signature(), message.source(), message.tag());
        return split.call(display, font, width).stream().map(PersonalStyle::animateChat)
                .<FormattedCharSequence>map(line -> sink -> line.accept((index, style, codePoint) -> {
                    String insertion = style.getInsertion();
                    if (insertions.containsKey(insertion) && !ChatNameClick.picking) {
                        style = style.withInsertion(insertions.get(insertion));
                    }
                    return sink.accept(index, style, codePoint);
                })).toList();
    }
}
