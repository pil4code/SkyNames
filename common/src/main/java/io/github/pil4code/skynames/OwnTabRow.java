package io.github.pil4code.skynames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.PlayerTeam;

public final class OwnTabRow {
    private static ClientLevel lastLevel;
    private static Component cachedRow;
    private static long lastRead;

    private OwnTabRow() {}

    public static Component current(Minecraft client) {
        long now = System.nanoTime();
        if (lastLevel != client.level || now - lastRead >= 1_000_000_000L) {
            lastLevel = client.level;
            lastRead = now;
            cachedRow = find(client, client.getUser().getName());
        }
        return cachedRow;
    }

    static Component find(Minecraft client, String username) {
        var connection = client.getConnection();
        if (connection == null) {
            return null;
        }
        for (PlayerInfo info : connection.getListedOnlinePlayers()) {
            Component row = info.getTabListDisplayName();
            if (row == null && info.getProfile().name().equalsIgnoreCase(username)) {
                row = PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(info.getProfile().name()));
            }
            if (row != null && PersonalStyle.levelInLabel(row, username) >= 0) {
                return row;
            }
        }
        return null;
    }
}
