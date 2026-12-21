package com.yourname.levelcolors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class LobbyAlerts {
    enum Mode {
        OFF("Off"), HUD("On screen"), CHAT("Chat"), BOTH("Both");
        final String label;
        Mode(String label) { this.label = label; }
        Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private ClientLevel world;
    private ClientPacketListener connection;
    private Mode mode = Mode.OFF;
    private final Set<UUID> previous = new HashSet<>();
    private final HashMap<UUID, Long> lastAlert = new HashMap<>();
    private ClientLevel overlayWorld;
    private int warmup;
    private int ticks;
    private record Arrival(String name, PersonalStyle style, Component message, boolean custom) {}

    void tick(Minecraft client) {
        Mode selected = LevelColorsConfig.lobbyAlerts();
        var currentConnection = client.getConnection();
        if (overlayWorld != client.level) {
            overlayWorld = client.level;
            AlertDisplay.clear();
        }
        if (connection != currentConnection) lastAlert.clear();
        var preferences = LevelColorsConfig.arrivalPreferences();
        boolean hasOverrides = preferences.values().stream().anyMatch(value -> value.mode(Mode.OFF) != Mode.OFF);
        if ((selected == Mode.OFF && !hasOverrides) || currentConnection == null || !PersonalStyle.isSkyBlock(client)) {
            world = null;
            connection = currentConnection;
            previous.clear();
            return;
        }
        if (world != client.level || connection != currentConnection || mode != selected) {
            world = client.level;
            connection = currentConnection;
            mode = selected;
            previous.clear();
            warmup = 3;
            ticks = 0;
        }
        if (++ticks < 20) return;
        ticks = 0;
        Set<UUID> current = new HashSet<>();
        var overlays = new ArrayList<Arrival>();
        var options = LevelColorsConfig.alertOptions();
        boolean initialScan = warmup == 1;
        int chatCount = 0, overlayCount = 0;
        boolean notified = false;
        long now = System.nanoTime();
        lastAlert.values().removeIf(previous -> now - previous > 300_000_000_000L);
        var styles = LevelColorsConfig.getPlayerStyles();
        UUID ownId = client.getUser().getProfileId();
        for (var player : connection.getListedOnlinePlayers()) {
            var profile = player.getProfile();
            if (current.add(profile.id()) && !profile.id().equals(ownId)
                    && (initialScan || (warmup == 0 && !previous.contains(profile.id())))) {
                String key = profile.id().toString();
                if (!styles.containsKey(key)) key = profile.name().toLowerCase(Locale.ROOT);
                if (!styles.containsKey(key)) continue;
                ArrivalPreference preference = preferences.getOrDefault(key, ArrivalPreference.DEFAULT);
                Mode output = preference.mode(mode);
                if (output == Mode.OFF) continue;
                boolean chat = output == Mode.CHAT || output == Mode.BOTH;
                boolean hud = output == Mode.HUD || output == Mode.BOTH;
                boolean custom = preference.hasCustomMessage();
                if (initialScan) {
                    if (options.summary()) {
                        if (chat) chatCount++;
                        if (hud) overlayCount++;
                    }
                    if (!custom && preference.channel() == ArrivalPreference.Channel.INHERIT) continue;
                }
                int cooldown = preference.cooldown() == null ? options.cooldown() : preference.cooldown();
                Long last = lastAlert.get(profile.id());
                if (last != null && now - last < cooldown * 1_000_000_000L) continue;
                lastAlert.put(profile.id(), now);
                Component message = AlertDisplay.animatedMessage(preference, profile.name(), styles.get(key), options);
                if (chat) sendChat(client, message);
                if (hud) overlays.add(new Arrival(profile.name(), styles.get(key), message, custom));
                notified = true;
            }
        }
        previous.clear();
        previous.addAll(current);
        if (warmup > 0) warmup--;
        // The fixed group sentence would discard an inherited custom template or design.
        if (options.grouped() && !options.messageStyle().hasCustomMessage()) {
            var standard = overlays.stream().filter(alert -> !alert.custom()).toList();
            if (standard.size() > 1) {
                AlertDisplay.overlay(prefix(group(standard, options)), options);
                overlays.removeIf(alert -> !alert.custom());
            }
        }
        overlays.forEach(alert -> AlertDisplay.overlay(prefix(alert.message()), options));
        if (chatCount > 0) sendChat(client, summary(chatCount));
        if (overlayCount > 0) AlertDisplay.overlay(prefix(summary(overlayCount)), options);
        if (notified || chatCount > 0 || overlayCount > 0) AlertDisplay.playSound(client, options);
    }

    private static Component summary(int count) {
        return Component.literal(count + (count == 1 ? " styled player is already here" : " styled players are already here"));
    }

    private static Component group(List<Arrival> overlays, AlertOptions options) {
        var text = Component.empty();
        int names = Math.min(3, overlays.size());
        for (int index = 0; index < names; index++) {
            var alert = overlays.get(index);
            if (index > 0) text.append(index == names - 1 && names == overlays.size() ? " and " : ", ");
            text.append(options.styledNames() ? alert.style().decorateAlertName(alert.name(), System.currentTimeMillis())
                    : Component.literal(alert.name()));
        }
        if (overlays.size() > names) text.append(" and " + (overlays.size() - names) + " others");
        return text.append(" appeared in the lobby");
    }

    static void test(Minecraft client, Mode mode, Component message, AlertOptions options) {
        if (mode == Mode.CHAT || mode == Mode.BOTH) sendChat(client, message);
        if (mode != Mode.CHAT) AlertDisplay.overlay(prefix(message), options);
        AlertDisplay.playSound(client, options);
    }

    private static Component prefix(Component message) { return Component.literal("SkyNames • ").append(message); }

    private static void sendChat(Minecraft client, Component message) {
        client.gui.hud.getChat().addClientSystemMessage(prefix(message));
    }
}
