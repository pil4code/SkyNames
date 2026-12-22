package io.github.pil4code.skynames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class ScreenshotMode {
    private static ClientLevel world;
    private static long time;

    private ScreenshotMode() {}

    static boolean update(Minecraft client, boolean toggle) {
        boolean wasActive = active();
        if (world != null && world != client.level) {
            world = null;
        }
        if (toggle && PersonalStyle.isSkyBlock(client)) {
            world = world == null ? client.level : null;
            time = System.currentTimeMillis();
            Compat.overlayMessage(client, net.minecraft.network.chat.Component.literal(
                    active() ? "SkyNames screenshot mode on" : "SkyNames screenshot mode off"));
        }
        return wasActive != active();
    }

    public static boolean active() { return world != null; }
    static long styleTime(long current) { return active() ? time : current; }
}
