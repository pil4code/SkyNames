package io.github.pil4code.skynames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Everything in the mod that differs between Minecraft versions, apart from two mixins. This is the 26.1.2 copy. */
public final class Compat {
    private Compat() {}

    public static ChatComponent chat(Minecraft client) { return client.gui.getChat(); }
    public static int guiTicks(Minecraft client) { return client.gui.getGuiTicks(); }
    public static Screen screen(Minecraft client) { return client.screen; }
    public static boolean hudHidden(Minecraft client) { return !Minecraft.renderNames(); }
    public static void overlayMessage(Minecraft client, Component message) { client.gui.setOverlayMessage(message, false); }
}
