package io.github.pil4code.skynames;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.scores.Objective;

/** Answers the questions styling asks for every line and tag, at most a few times per second. */
final class SkyBlock {
    private static final long REFRESH = 250_000_000L;
    private static ClientLevel level;
    private static long checked;
    private static boolean active;
    private static Map<String, PlayerInfo> online = Map.of();

    private SkyBlock() {}

    static boolean active(Minecraft client) {
        refresh(client);
        return active;
    }

    static PlayerInfo online(Minecraft client, String name) {
        refresh(client);
        return online.get(name.toLowerCase(Locale.ROOT));
    }

    private static void refresh(Minecraft client) {
        long now = System.nanoTime();
        if (client.level == level && now - checked < REFRESH) return;
        level = client.level;
        checked = now;
        active = detect(client);
        var connection = client.getConnection();
        if (!active || connection == null) {
            online = Map.of();
            return;
        }
        Map<String, PlayerInfo> names = new HashMap<>();
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            names.putIfAbsent(info.getProfile().name().toLowerCase(Locale.ROOT), info);
        }
        online = names;
    }

    private static boolean detect(Minecraft client) {
        var server = client.getCurrentServer();
        if (server == null || client.level == null) return false;
        String host = server.ip.strip().toLowerCase(Locale.ROOT).replaceFirst("\\.?(?::\\d+)?$", "");
        if (!host.equals("hypixel.net") && !host.endsWith(".hypixel.net")) return false;
        for (Objective objective : client.level.getScoreboard().getObjectives()) {
            String title = objective.getDisplayName().getString().replaceAll("§.", "");
            if (title.toUpperCase(Locale.ROOT).contains("SKYBLOCK")) return true;
        }
        return false;
    }
}
