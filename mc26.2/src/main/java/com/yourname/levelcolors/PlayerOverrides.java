package com.yourname.levelcolors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import com.yourname.levelcolors.DisplaySurfaces.Surface;

public final class PlayerOverrides {
    private static final Pattern IGN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern UUID_HEX = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern UUID_DASHED = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private PlayerOverrides() {}

    public static String key(String input) {
        String value = input.strip().toLowerCase(Locale.ROOT);
        if (IGN.matcher(value).matches() || UUID_DASHED.matcher(value).matches()) {
            return value;
        }
        if (UUID_HEX.matcher(value).matches()) {
            return value.substring(0, 8) + "-" + value.substring(8, 12) + "-" + value.substring(12, 16)
                    + "-" + value.substring(16, 20) + "-" + value.substring(20);
        }
        return null;
    }

    static boolean isUuid(String key) {
        return key.length() == 36;
    }

    static String knownName(Minecraft client, String key) {
        if (!isUuid(key)) {
            return key;
        }
        var connection = client.getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(UUID.fromString(key));
        return info == null ? null : info.getProfile().name();
    }

    static PersonalStyle find(Map<String, PersonalStyle> styles, String username, UUID id) {
        PersonalStyle byId = id == null ? null : styles.get(id.toString());
        return byId == null ? styles.get(username.toLowerCase(Locale.ROOT)) : byId;
    }

    public static Component styleTab(Component original, PlayerInfo rowInfo) {
        return styleTab(original, rowInfo, null);
    }

    public static Component styleTab(Component original, PlayerInfo rowInfo, String renderer) {
        return styleFromLabel(original, rowInfo, Surface.TAB, renderer);
    }

    public static Component styleChat(Component original) {
        return styleFromLabel(original, null, Surface.CHAT, "Chat");
    }

    public static Component styleNameTag(Component original, Player player) {
        if (original == null) {
            return null;
        }
        Minecraft client = Minecraft.getInstance();
        if (!PersonalStyle.isSkyBlock(client)) {
            return original;
        }
        var profile = player.getGameProfile();
        return styleForPlayer(original, client, profile.name(), profile.id(), Surface.OVERHEAD, "Overhead");
    }

    private static Component styleFromLabel(Component original, PlayerInfo rowInfo, Surface surface, String renderer) {
        if (original == null) {
            return null;
        }
        Minecraft client = Minecraft.getInstance();
        if (!PersonalStyle.isSkyBlock(client)) {
            return original;
        }
        String name = PersonalStyle.usernameInLabel(original, surface == Surface.CHAT);
        if (name == null) {
            return original;
        }

        var connection = client.getConnection();
        PlayerInfo info = connection == null || LevelColorsConfig.getPlayerStyles().isEmpty()
                ? null : connection.getPlayerInfo(name);
        if (info == null && rowInfo != null && name.equalsIgnoreCase(rowInfo.getProfile().name())) {
            info = rowInfo;
        }
        return styleForPlayer(original, client, name, info == null ? null : info.getProfile().id(), surface, renderer);
    }

    private static Component styleForPlayer(Component original, Minecraft client, String name, UUID id,
                                            Surface surface, String renderer) {
        boolean own = name.equalsIgnoreCase(client.getUser().getName()) || client.getUser().getProfileId().equals(id);
        boolean forcedOverhead = own && ScreenshotMode.active() && surface == Surface.OVERHEAD;
        if (LevelColorsClient.revealingOriginals || (ScreenshotMode.active() && !own)
                || (!forcedOverhead && !LevelColorsConfig.globalStyling().allows(surface))) {
            StylingDiagnostics.observe(name, surface, renderer, "Original · styling bypassed");
            return original;
        }
        PersonalStyle saved = own ? null : find(LevelColorsConfig.getPlayerStyles(), name, id);
        PersonalStyle style = own ? LevelColorsConfig.getPersonalStyle() : saved == null ? PersonalStyle.DEFAULT : saved;
        boolean animates = LevelColorsConfig.globalStyling().chroma().animates(own, saved != null);
        long now = animates ? ScreenshotMode.styleTime(System.currentTimeMillis()) : 0L;
        Component styled = forcedOverhead ? style.variant(surface).styleLabel(original, name, false, now, false)
                : styleOnSurface(original, name, style, surface, now, animates && !ScreenshotMode.active());
        if (StylingDiagnostics.enabled && renderer != null) {
            int level = PersonalStyle.levelInLabel(original, name, surface == Surface.CHAT);
            LevelColorUtil.Tier range = level < 0 ? null : LevelColorUtil.tierForLevel(level);
            String rule = styled == original ? "Original" : own ? "My profile" : saved != null ? "Saved profile" : "No profile";
            if (styled != original && level >= 0) {
                if (style.levelAppearance().enabled()) rule += " · profile level";
                else if (range != null) rule += " · range " + range.startLevel + "–" + range.endLevel;
            }
            StylingDiagnostics.observe(name, surface, renderer, rule);
        }
        return styled;
    }

    static Component stylePlayer(Component original, Map<String, PersonalStyle> overrides, String name,
                                 UUID id, Surface surface, long now) {
        PersonalStyle style = find(overrides, name, id);
        return styleOnSurface(original, name, style == null ? PersonalStyle.DEFAULT : style, surface, now, true);
    }

    private static Component styleOnSurface(Component original, String name, PersonalStyle style, Surface surface,
                                            long now, boolean animate) {
        return style.surfaces().allows(surface) ? style.variant(surface).styleLabel(original, name, surface == Surface.CHAT, now, animate) : original;
    }
}
