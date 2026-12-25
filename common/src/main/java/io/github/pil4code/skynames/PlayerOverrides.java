package io.github.pil4code.skynames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import io.github.pil4code.skynames.DisplaySurfaces.Surface;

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
        String id = isUuid(key) ? key : LevelColorsConfig.playerIds().get(key);
        var connection = client.getConnection();
        PlayerInfo info = connection == null || id == null ? null : connection.getPlayerInfo(UUID.fromString(id));
        if (info != null) {
            LevelColorsConfig.noteName(key, info.getProfile().name());
            return info.getProfile().name();
        }
        return LevelColorsConfig.casedName(key);
    }

    static PersonalStyle find(Map<String, PersonalStyle> styles, String username, UUID id) {
        String key = findKey(styles, LevelColorsConfig.playerIds(), username, id);
        return key == null ? null : styles.get(key);
    }

    /** A profile follows its player's account, so it survives a name change and is not passed to the name's next owner. */
    static String findKey(Map<String, PersonalStyle> styles, Map<String, String> ids, String username, UUID id) {
        String name = username.toLowerCase(Locale.ROOT);
        if (id != null) {
            String account = id.toString();
            if (styles.containsKey(account)) return account;
            if (account.equals(ids.get(name)) && styles.containsKey(name)) return name;
            for (var entry : ids.entrySet()) {
                if (entry.getValue().equals(account) && styles.containsKey(entry.getKey())) return entry.getKey();
            }
            if (isAccount(id) && ids.containsKey(name)) return null;
        }
        return styles.containsKey(name) ? name : null;
    }

    /** Where to save someone new: normally by name, but by account if the name still belongs to an earlier owner's profile. */
    static String newKey(Map<String, String> ids, String key, PlayerInfo info) {
        if (info == null || !isAccount(info.getProfile().id())) return key;
        String account = info.getProfile().id().toString(), owner = ids.get(key);
        return owner == null || owner.equals(account) ? key : account;
    }

    /** Hypixel's NPCs and fake Tab rows do not use version 4 UUIDs. */
    static boolean isAccount(UUID id) { return id.version() == 4; }

    /** Remembers the account behind each profile that was saved by name. */
    static void linkAccounts(Minecraft client) {
        Map<String, String> found = new java.util.HashMap<>();
        for (String key : LevelColorsConfig.individualStyles().keySet()) {
            if (isUuid(key) || LevelColorsConfig.playerIds().containsKey(key)) continue;
            PlayerInfo info = SkyBlock.online(client, key);
            if (info != null && isAccount(info.getProfile().id())) found.put(key, info.getProfile().id().toString());
        }
        if (!found.isEmpty()) LevelColorsConfig.addPlayerIds(found);
    }

    /** Remembers the level last seen next to each saved player, for previews while they are away. */
    static void noteLevels(Minecraft client) {
        var connection = client.getConnection();
        if (connection == null || LevelColorsConfig.individualStyles().isEmpty()) return;
        Map<String, Integer> seen = new java.util.HashMap<>();
        for (PlayerInfo row : connection.getListedOnlinePlayers()) {
            Component label = row.getTabListDisplayName();
            String name = label == null ? null : PersonalStyle.usernameInLabel(label, false);
            if (name == null) continue;
            int level = PersonalStyle.levelInLabel(label, name);
            if (level < 0) continue;
            PlayerInfo info = SkyBlock.online(client, name);
            String key = findKey(LevelColorsConfig.individualStyles(), LevelColorsConfig.playerIds(), name, info == null ? null : info.getProfile().id());
            if (key != null) seen.put(key, level);
        }
        LevelColorsConfig.noteLevels(seen);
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
            return surface == Surface.CHAT ? Mentions.inMessage(original) : original;
        }

        PlayerInfo info = rowInfo != null && name.equalsIgnoreCase(rowInfo.getProfile().name()) ? rowInfo
                : LevelColorsConfig.getPlayerStyles().isEmpty() ? null : SkyBlock.online(client, name);
        return styleForPlayer(original, client, name, info == null ? null : info.getProfile().id(), surface, renderer);
    }

    /** "Everyone left the party" is written like a line about someone called Everyone. */
    private static final java.util.Set<String> NOT_NAMES = java.util.Set.of("you", "everyone", "everybody", "someone", "somebody", "nobody",
            "they", "he", "she", "it", "who", "player", "players", "party", "guild", "leader", "all", "note");

    static Component styleMention(Component line, String raw, int start, int end, Minecraft client, boolean live,
                                  boolean strangers) {
        String name = raw.substring(start, end);
        boolean own = name.equalsIgnoreCase(client.getUser().getName());
        if (LevelColorsClient.revealingOriginals || ScreenshotMode.active() && !own
                || !LevelColorsConfig.globalStyling().allows(Surface.CHAT)) return line;
        PersonalStyle style = LevelColorsConfig.getPersonalStyle();
        if (!own) {
            PlayerInfo info = SkyBlock.online(client, name);
            style = find(LevelColorsConfig.getPlayerStyles(), name, info == null ? null : info.getProfile().id());
        }
        Season season = Season.worn();
        if (style == null && season != null && strangers && !NOT_NAMES.contains(name.toLowerCase(Locale.ROOT))) style = PersonalStyle.DEFAULT;
        if (style == null || !style.surfaces().allows(Surface.CHAT)) return line;
        boolean saved = style != PersonalStyle.DEFAULT;
        style = style.variant(Surface.CHAT);
        if (season != null) style = season.dress(style, name, -1);
        boolean animates = LevelColorsConfig.globalStyling().chroma().animates(own, saved);
        long now = animates ? ScreenshotMode.styleTime(System.currentTimeMillis()) : 0L;
        return style.styleMention(line, raw, start, end, now, live && animates && !ScreenshotMode.active());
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
        Season season = Season.worn();
        if (season != null && (own || saved != null || isPlayer(original, client, name, id, surface))) {
            PersonalStyle whole = style;
            style = season.dress(whole.variant(surface), name, PersonalStyle.levelInLabel(original, name, surface == Surface.CHAT), surface == Surface.OVERHEAD);
            // The look for one place has its own copy of these. Copying is slow, and strangers have nothing to copy.
            if (whole != PersonalStyle.DEFAULT) style = style.withSurfaces(whole.surfaces()).variants(Map.of());
        } else season = null;
        boolean animates = LevelColorsConfig.globalStyling().chroma().animates(own, saved != null);
        long now = animates ? ScreenshotMode.styleTime(System.currentTimeMillis()) : 0L;
        Component styled = forcedOverhead ? style.variant(surface).styleLabel(original, name, false, now, false)
                : styleOnSurface(original, name, style, surface, now, animates && !ScreenshotMode.active());
        if (StylingDiagnostics.enabled && renderer != null) {
            int level = PersonalStyle.levelInLabel(original, name, surface == Surface.CHAT);
            LevelColorUtil.Tier range = level < 0 ? null : LevelColorUtil.tierForLevel(level);
            String rule = styled == original ? "Original" : own ? "My profile" : saved != null ? "Saved profile" : "No profile";
            if (styled != original && level >= 0) {
                if (season != null) rule += " · " + season.label + " look";
                else if (style.levelAppearance().enabled()) rule += " · profile level";
                else if (range != null) rule += " · range " + range.startLevel + "–" + range.endLevel;
            }
            StylingDiagnostics.observe(name, surface, renderer, rule);
        }
        return styled;
    }

    /** Tab and chat have rows such as "Info" that look like names. Accounts of real players have version 4, those of NPCs do not. */
    private static boolean isPlayer(Component original, Minecraft client, String name, UUID id, Surface surface) {
        if (PersonalStyle.namesPlayer(original, surface == Surface.CHAT)) return true;
        if (surface == Surface.OVERHEAD) return id != null && id.version() == 4;
        // Every player in Tab has a level, and "Cookie Buff" must not count as the player Cookie.
        if (surface == Surface.TAB) return false;
        PlayerInfo info = SkyBlock.online(client, name);
        return info != null && info.getProfile().id().version() == 4;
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
