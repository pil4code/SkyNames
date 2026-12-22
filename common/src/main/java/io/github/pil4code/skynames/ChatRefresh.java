package io.github.pil4code.skynames;

import io.github.pil4code.skynames.mixin.ChatScrollAccessor;
import net.minecraft.client.Minecraft;

/** Restyles chat that is already on screen without moving the scroll position. */
final class ChatRefresh {
    private ChatRefresh() {}

    static void now(Minecraft client) {
        var chat = Compat.chat(client);
        int scroll = ((ChatScrollAccessor) chat).skynames$getChatScrollbarPos();
        chat.rescaleChat();
        chat.scrollChat(scroll);
    }
}
