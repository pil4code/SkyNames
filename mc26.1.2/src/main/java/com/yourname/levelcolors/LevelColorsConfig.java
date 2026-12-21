package com.yourname.levelcolors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads/saves LevelColorUtil's tier list to config/skyblock-level-colors.json.
 *
 * FabricLoader.getInstance().getConfigDir() is a long-standing, stable
 * fabric-loader API (unlike some of the game-side classes we've had to
 * chase renames for elsewhere in this project) - loader-level APIs like
 * this one don't move around the way Minecraft's own internal names do.
 */
public final class LevelColorsConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "skyblock-level-colors.json";
    static StyleLibrary library=StyleLibrary.EMPTY;
    private static PersonalStyle personalStyle = PersonalStyle.DEFAULT;
    private static boolean showOwnNametag = true;
    private static boolean hideEditorPreview;
    private static EditorTheme theme = EditorTheme.DARK;
    private static boolean compactEditor;
    private static boolean tourSeen, reducedMotion;
    private static LobbyAlerts.Mode lobbyAlerts = LobbyAlerts.Mode.OFF;
    private static AlertOptions alertOptions = AlertOptions.DEFAULT;
    private static Map<String, ArrivalPreference> arrivalPreferences = Map.of();
    private static int cheeseProtocolBest;
    private static GlobalStyling globalStyling = GlobalStyling.DEFAULT;
    private static CameraPreferences camera = CameraPreferences.DEFAULT;
    private static PreviewPreferences preview = PreviewPreferences.DEFAULT;
    private static Map<String, PersonalStyle> playerStyles = Map.of();
    // Round-trip older gradient presets so upgrading does not erase configuration data.
    private static Map<String, TextGradient> legacyGradientPresets = Map.of();
    private static Map<String, DesignPreset> designPresets = Map.of();

    private LevelColorsConfig() {}

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /** Call once during mod init. Loads from disk if present and valid; otherwise keeps the built-in defaults and writes them out so the file exists next time. */
    public static void load() {
        Path path = configPath();

        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                Data data = GSON.fromJson(reader, Data.class);
                if (data != null && data.tiers != null) {
                    library=data.library==null?StyleLibrary.EMPTY:data.library;
                    showOwnNametag = data.showOwnNametag;
                    hideEditorPreview = data.hideEditorPreview;
                    theme = data.theme == null ? EditorTheme.DARK : data.theme;
                    compactEditor = data.compactEditor;
                    tourSeen = data.tourSeen;
                    reducedMotion = data.reducedMotion;
                    lobbyAlerts = data.lobbyAlerts == null ? LobbyAlerts.Mode.OFF : data.lobbyAlerts;
                    alertOptions = data.alertOptions == null ? AlertOptions.DEFAULT : data.alertOptions;
                    cheeseProtocolBest = Math.max(0, data.cheeseProtocolBest);
                    globalStyling = data.globalStyling == null ? GlobalStyling.DEFAULT : data.globalStyling;
                    camera = data.camera == null ? CameraPreferences.DEFAULT : data.camera;
                    preview = data.preview == null ? PreviewPreferences.DEFAULT : data.preview;
                    personalStyle = data.personalStyle == null ? PersonalStyle.DEFAULT : data.personalStyle;
                    Map<String, PersonalStyle> loaded = new LinkedHashMap<>();
                    if (data.playerStyles != null) {
                        data.playerStyles.forEach((id, style) -> {
                            String key = PlayerOverrides.key(id);
                            if (key != null && style != null) {
                                loaded.put(key, style);
                            }
                        });
                    }
                    playerStyles = Collections.unmodifiableMap(loaded);
                    linkedPlayers=library.resolve(playerStyles);
                    arrivalPreferences = arrivalsFor(loaded, data.arrivalPreferences == null ? Map.of() : data.arrivalPreferences);
                    Map<String, TextGradient> presets = new LinkedHashMap<>();
                    if (data.gradientPresets != null) {
                        data.gradientPresets.forEach((name, gradient) -> {
                            if (name != null && !name.isBlank() && gradient != null && gradient.isValid()) {
                                presets.put(name, gradient);
                            }
                        });
                    }
                    legacyGradientPresets = Collections.unmodifiableMap(presets);
                    Map<String, DesignPreset> designs = new LinkedHashMap<>();
                    if (data.designPresets != null) {
                        data.designPresets.forEach((name, preset) -> {
                            if (name != null && !name.isBlank() && preset != null
                                    && preset.scope() != null && preset.design() != null) {
                                designs.put(name, preset);
                            }
                        });
                    }
                    designPresets = Collections.unmodifiableMap(designs);
                    data.tiers.removeIf(tier -> tier == null);
                    for (LevelColorUtil.Tier t : data.tiers) {
                        // Migration: configs saved before endLevel existed will
                        // deserialize it as 0. Treat that as "not set" and fall
                        // back to a 20-level band starting at startLevel, rather
                        // than silently producing an invalid/empty range.
                        if (t.endLevel < t.startLevel) {
                            t.endLevel = t.startLevel + 19;
                        }
                    }
                    LevelColorUtil.setTiers(data.tiers);
                    return;
                }
                System.err.println("[SkyBlockLevelColors] Config file was empty/invalid, using defaults.");
            } catch (IOException | JsonParseException e) {
                System.err.println("[SkyBlockLevelColors] Failed to read config, using defaults: " + e.getMessage());
            }
            return;
        }

        save();
    }

    /** Writes the current live tier list to disk. Call this after the config screen commits a change. */
    public static void save() {
        write(personalStyle, playerStyles);
    }

    private static boolean write(PersonalStyle own, Map<String, PersonalStyle> others) {
        return write(own, others, LevelColorUtil.getTiers());
    }

    private static boolean write(PersonalStyle own, Map<String, PersonalStyle> others,
                                 List<LevelColorUtil.Tier> tiers) {
        return write(own, others, tiers, designPresets);
    }

    private static boolean write(PersonalStyle own, Map<String, PersonalStyle> others,
                                 List<LevelColorUtil.Tier> tiers, Map<String, DesignPreset> designs) {
        Path path = configPath();
        Data data = new Data();
        data.library=library;
        data.tiers = tiers;
        data.personalStyle = own;
        data.showOwnNametag = showOwnNametag;
        data.hideEditorPreview = hideEditorPreview;
        data.theme = theme;
        data.compactEditor = compactEditor;
        data.tourSeen = tourSeen;
        data.reducedMotion = reducedMotion;
        data.lobbyAlerts = lobbyAlerts;
        data.alertOptions = alertOptions;
        data.cheeseProtocolBest = cheeseProtocolBest;
        data.globalStyling = globalStyling;
        data.camera = camera;
        data.preview = preview;
        data.playerStyles = others;
        data.arrivalPreferences = arrivalPreferences;
        data.gradientPresets = legacyGradientPresets;
        data.designPresets = designs;
        return writeData(path, data);
    }

    private static boolean writeData(Path path, Data data) {
        Path temporary = null;
        try {
            Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), "skynames-", ".json.tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            System.err.println("[SkyBlockLevelColors] Failed to save config: " + e.getMessage());
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException e) {
                    System.err.println("[SkyBlockLevelColors] Failed to clean up temporary config: " + e.getMessage());
                }
            }
        }
    }

    public static PersonalStyle getPersonalStyle() {
        return personalStyle;
    }

    static boolean previewExpanded() { return !hideEditorPreview; }

     static boolean setPreviewExpanded(boolean expanded) {
         boolean previous = hideEditorPreview;
         hideEditorPreview = !expanded;
         if (write(personalStyle, playerStyles)) return true;
         hideEditorPreview = previous;
         return false;
     }

     public static boolean showOwnNametag() {
        return showOwnNametag;
    }

    static EditorTheme theme() { return theme; }
    static boolean tourSeen() { return tourSeen; }
     static boolean reducedMotion() { return reducedMotion; }
     static boolean saveEditorPreferences(boolean seen, boolean reduce) {
         boolean oldSeen=tourSeen, oldReduce=reducedMotion;
         tourSeen=seen;
         reducedMotion=reduce;
         if(write(personalStyle,playerStyles)) return true;
         tourSeen=oldSeen;
         reducedMotion=oldReduce;
         return false;
     }
     static boolean compactEditor() { return compactEditor; }

    static LobbyAlerts.Mode lobbyAlerts() { return lobbyAlerts; }
    static AlertOptions alertOptions() { return alertOptions; }

    static boolean saveLobbyAlerts(LobbyAlerts.Mode mode, AlertOptions options) {
        LobbyAlerts.Mode previous = lobbyAlerts;
        AlertOptions previousOptions = alertOptions;
        lobbyAlerts = mode;
        alertOptions = options;
        if (write(personalStyle, playerStyles)) return true;
        lobbyAlerts = previous;
        alertOptions = previousOptions;
        return false;
    }

    static int cheeseProtocolBest() { return cheeseProtocolBest; }

    static boolean saveCheeseProtocolBest(int score) {
        if (score <= cheeseProtocolBest) return true;
        int previous = cheeseProtocolBest;
        cheeseProtocolBest = score;
        if (write(personalStyle, playerStyles)) return true;
        cheeseProtocolBest = previous;
        return false;
    }
    static GlobalStyling globalStyling() { return globalStyling; }
    public static CameraPreferences camera() { return camera; }
    static PreviewPreferences preview() { return preview; }

    static boolean savePreview(PreviewPreferences value) {
        PreviewPreferences previous = preview;
        preview = value;
        if (write(personalStyle, playerStyles)) return true;
        preview = previous;
        return false;
    }

    static boolean saveCamera(CameraPreferences value) {
        CameraPreferences previous = camera;
        camera = value;
        if (write(personalStyle, playerStyles)) return true;
        camera = previous;
        return false;
    }

    static String exportBackup() throws IOException {
        return Files.readString(configPath(), StandardCharsets.UTF_8);
    }

    static boolean restoreBackup(String json) {
        if (json == null || json.length() > 2_000_000) return false;
        try {
            var root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("tiers") || !root.has("personalStyle") || !root.has("playerStyles")
                    || !root.has("designPresets")) return false;
            Data candidate = GSON.fromJson(root, Data.class);
            if (candidate == null || candidate.tiers == null || candidate.personalStyle == null
                    || candidate.playerStyles == null || candidate.designPresets == null) return false;
            Data previous = GSON.fromJson(exportBackup(), Data.class);
            if (previous == null || !writeData(configPath().resolveSibling("skynames-before-restore.json"), previous)
                    || !writeData(configPath(), candidate)) return false;
            load();
            return true;
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    static boolean saveGlobalStyling(GlobalStyling settings) {
        GlobalStyling previous = globalStyling;
        globalStyling = settings;
        if (write(personalStyle, playerStyles)) {
            return true;
        }
        globalStyling = previous;
        return false;
    }

    static boolean saveAppearance(EditorTheme newTheme, boolean compact) {
        EditorTheme previousTheme = theme;
        boolean previousCompact = compactEditor;
        theme = newTheme;
        compactEditor = compact;
        if (write(personalStyle, playerStyles)) {
            return true;
        }
        theme = previousTheme;
        compactEditor = previousCompact;
        return false;
    }

    static boolean setShowOwnNametag(boolean enabled) {
        boolean previous = showOwnNametag;
        showOwnNametag = enabled;
        if (write(personalStyle, playerStyles)) {
            return true;
        }
        showOwnNametag = previous;
        return false;
    }

    private static Map<String,PersonalStyle> linkedPlayers=Map.of();
    public static Map<String, PersonalStyle> getPlayerStyles() {return linkedPlayers;}
    static Map<String, PersonalStyle> individualStyles() {
        return playerStyles;
    }

    static Map<String, DesignPreset> getDesignPresets() {
        return designPresets;
    }

    static boolean addDesignPreset(String name, DesignPreset preset) {
        if (!DesignShare.validName(name) || designNameInUse(name, null)) {
            return false;
        }
        Map<String, DesignPreset> updated = new LinkedHashMap<>(designPresets);
        updated.put(name, preset);
        return saveDesigns(updated);
    }

    static boolean designNameInUse(String name, String except) {
        return designPresets.keySet().stream().anyMatch(key -> !key.equals(except) && key.equalsIgnoreCase(name));
    }

    static boolean renameDesignPreset(String oldName, String name) {
        if (!designPresets.containsKey(oldName) || !DesignShare.validName(name) || designNameInUse(name, oldName)) {
            return false;
        }
        Map<String, DesignPreset> updated = new LinkedHashMap<>();
        designPresets.forEach((key, preset) -> updated.put(key.equals(oldName) ? name : key, preset));
        return saveDesigns(updated);
    }

    static boolean updateDesignPreset(String name, PersonalStyle style) {
        DesignPreset old = designPresets.get(name);
        if (old == null) {
            return false;
        }
        Map<String, DesignPreset> updated = new LinkedHashMap<>(designPresets);
        updated.put(name, new DesignPreset(old.scope(), style));
        return saveDesigns(updated);
    }

    static boolean deleteDesignPreset(String name) {
        Map<String, DesignPreset> updated = new LinkedHashMap<>(designPresets);
        return updated.remove(name) != null && saveDesigns(updated);
    }

    private static boolean saveDesigns(Map<String, DesignPreset> updated) {
        if (!write(personalStyle, playerStyles, LevelColorUtil.getTiers(), updated)) {
            return false;
        }
        designPresets = Collections.unmodifiableMap(updated);
        return true;
    }

    public static boolean saveRanges(List<LevelColorUtil.Tier> ranges) {
        if (!write(personalStyle, playerStyles, ranges)) {
            return false;
        }
        LevelColorUtil.setTiers(ranges);
        return true;
    }

    public static boolean saveProfiles(PersonalStyle own, Map<String, PersonalStyle> others) {
        return saveProfiles(own, others, arrivalPreferences);
    }

    static Map<String, ArrivalPreference> arrivalPreferences() { return arrivalPreferences; }

    static boolean saveProfiles(PersonalStyle own, Map<String, PersonalStyle> others, Map<String, ArrivalPreference> arrivals) {
        var previous = arrivalPreferences;
        arrivalPreferences = arrivalsFor(others, arrivals);
        if (!write(own, others)) {
            arrivalPreferences = previous;
            return false;
        }
        personalStyle = own;
        playerStyles = Collections.unmodifiableMap(new LinkedHashMap<>(others));
        linkedPlayers=library.resolve(playerStyles);
        return true;
    }

    private static Map<String, ArrivalPreference> arrivalsFor(Map<String, PersonalStyle> profiles,
                                                              Map<String, ArrivalPreference> arrivals) {
        Map<String, ArrivalPreference> matching = new LinkedHashMap<>();
        arrivals.forEach((key, value) -> {
            if (key != null && profiles.containsKey(key) && value != null && !value.equals(ArrivalPreference.DEFAULT)) {
                matching.put(key, value);
            }
        });
        return Map.copyOf(matching);
    }

    private static class Data {
        boolean showOwnNametag = true;
        boolean hideEditorPreview;
        EditorTheme theme;
        boolean compactEditor;
        boolean tourSeen, reducedMotion;
        LobbyAlerts.Mode lobbyAlerts;
        AlertOptions alertOptions;
        int cheeseProtocolBest;
        GlobalStyling globalStyling;
        StyleLibrary library;
        CameraPreferences camera;
        PreviewPreferences preview;
        List<LevelColorUtil.Tier> tiers = new ArrayList<>();
        PersonalStyle personalStyle = PersonalStyle.DEFAULT;
        Map<String, PersonalStyle> playerStyles = new LinkedHashMap<>();
        Map<String, ArrivalPreference> arrivalPreferences;
        Map<String, TextGradient> gradientPresets = new LinkedHashMap<>();
        Map<String, DesignPreset> designPresets = new LinkedHashMap<>();
    }
}
