package io.github.pil4code.skynames;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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

/** Every saved setting, in config/skyblock-level-colors.json. Setters change nothing if the file can't be written. */
public final class LevelColorsConfig {

    private static final Gson GSON = new GsonBuilder().registerTypeAdapterFactory(Extras.COMPACT).setPrettyPrinting().create();
    private static final String FILE_NAME = "skyblock-level-colors.json";
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("SkyNames");
    private static StyleLibrary library=StyleLibrary.EMPTY;
    /** IGN profile key to account UUID, learned when the player is seen online. */
    private static Map<String, String> playerIds = Map.of();
    private static Map<String, Integer> levels = Map.of();
    private static long levelsSaved;
    private static List<Outfit> outfits = List.of();
    /** Index of the outfit being worn, or -1. */
    private static int wearing = -1;
    private static String loadProblem;
    private static boolean writeBlocked;
    private static PersonalStyle personalStyle = PersonalStyle.DEFAULT;
    private static boolean showOwnNametag = true;
    private static boolean hideEditorPreview;
    private static EditorTheme theme = EditorTheme.DARK;
    private static boolean compactEditor;
    private static boolean tourSeen, reducedMotion, seasonalLook;
    private static Season.Design christmasDesign = Season.Design.LIGHTS;
    private static Season.Blink christmasBlink = Season.Blink.NORMAL;
    private static LobbyAlerts.Mode lobbyAlerts = LobbyAlerts.Mode.OFF;
    private static AlertOptions alertOptions = AlertOptions.DEFAULT;
    private static Map<String, ArrivalPreference> arrivalPreferences = Map.of();
    private static int cheeseProtocolBest, squeakSkin;
    /** The newest changelog entry this player has seen. Empty until they see one. */
    private static String changelogSeen = "";
    /** Names as the player typed or saw them, by lowercase key, because keys lose their capitals. */
    private static final Map<String, String> names = new java.util.concurrent.ConcurrentHashMap<>();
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
        loadProblem = null;
        writeBlocked = false;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                var skipped = new ArrayList<String>();
                Data data = read(com.google.gson.JsonParser.parseReader(reader), skipped);
                if (data != null) {
                    if (data.tiers == null) data.tiers = new ArrayList<>();
                    library=data.library==null?StyleLibrary.EMPTY:data.library;
                    playerIds = validIds(data.playerIds);
                    levels = data.levels == null ? Map.of() : validLevels(data.levels);
                    outfits = data.outfits == null ? List.of() : data.outfits.stream()
                            .filter(outfit -> outfit != null && outfit.valid()).toList();
                    Outfit worn = data.wearing == null || data.outfits == null || data.wearing < 0 || data.wearing >= data.outfits.size()
                            ? null : data.outfits.get(data.wearing);
                    // Counted after damaged outfits are left out.
                    wearing = worn == null || !worn.valid() ? -1 : (int) data.outfits.subList(0, data.wearing).stream()
                            .filter(outfit -> outfit != null && outfit.valid()).count();
                    showOwnNametag = data.showOwnNametag;
                    hideEditorPreview = data.hideEditorPreview;
                    theme = data.theme == null ? EditorTheme.DARK : data.theme;
                    compactEditor = data.compactEditor;
                    tourSeen = data.tourSeen;
                    reducedMotion = data.reducedMotion;
                    seasonalLook = data.seasonalLook;
                    christmasDesign = data.christmasDesign == null ? Season.Design.LIGHTS : data.christmasDesign;
                    christmasBlink = data.christmasBlink == null ? Season.Blink.NORMAL : data.christmasBlink;
                    lobbyAlerts = data.lobbyAlerts == null ? LobbyAlerts.Mode.OFF : data.lobbyAlerts;
                    alertOptions = data.alertOptions == null ? AlertOptions.DEFAULT : data.alertOptions;
                    cheeseProtocolBest = Math.max(0, data.cheeseProtocolBest);
                    squeakSkin = data.squeakSkin;
                    changelogSeen = data.changelogSeen == null ? "" : data.changelogSeen;
                    names.clear();
                    if (data.names != null) data.names.forEach(LevelColorsConfig::noteName);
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
                    if (!skipped.isEmpty()) {
                        LOGGER.warn("Skipped damaged settings: {}", skipped);
                        keepBrokenFile(path);
                        if (!writeBlocked) loadProblem = "Part of the settings file was damaged and skipped. Copy kept.";
                    }
                    return;
                }
                LOGGER.error("The settings file has no settings in it");
            } catch (IOException | RuntimeException e) {
                LOGGER.error("Could not read the settings file", e);
            }
            keepBrokenFile(path);
            return;
        }

        save();
    }

    /** Reads everything that makes sense, and names what doesn't, so one bad value never costs the rest. */
    private static Data read(com.google.gson.JsonElement json, List<String> skipped) {
        try {
            return GSON.fromJson(json, Data.class);
        } catch (RuntimeException damaged) {
            if (!json.isJsonObject()) throw damaged;
        }
        var good = new com.google.gson.JsonObject();
        for (var field : json.getAsJsonObject().entrySet()) {
            var cleaned = clean(field.getValue(), field.getKey(), skipped, value -> {
                var alone = new com.google.gson.JsonObject();
                alone.add(field.getKey(), value);
                GSON.fromJson(alone, Data.class);
            }, 0);
            if (cleaned != null) good.add(field.getKey(), cleaned);
        }
        return GSON.fromJson(good, Data.class);
    }

    /** The value without the parts that can't be read, or null if nothing is left. */
    private static com.google.gson.JsonElement clean(com.google.gson.JsonElement value, String name, List<String> skipped,
                                                     java.util.function.Consumer<com.google.gson.JsonElement> reader, int depth) {
        try {
            reader.accept(value);
            return value;
        } catch (RuntimeException damaged) {
            if (depth < 6 && value.isJsonObject()) {
                var good = new com.google.gson.JsonObject();
                for (var entry : value.getAsJsonObject().entrySet()) {
                    var cleaned = clean(entry.getValue(), name + "." + entry.getKey(), skipped, part -> {
                        var alone = new com.google.gson.JsonObject();
                        alone.add(entry.getKey(), part);
                        reader.accept(alone);
                    }, depth + 1);
                    if (cleaned != null) good.add(entry.getKey(), cleaned);
                }
                return readable(good, name, skipped, reader);
            }
            if (depth < 6 && value.isJsonArray()) {
                var good = new com.google.gson.JsonArray();
                for (var item : value.getAsJsonArray()) {
                    var cleaned = clean(item, name + "[]", skipped, part -> {
                        var alone = new com.google.gson.JsonArray();
                        alone.add(part);
                        reader.accept(alone);
                    }, depth + 1);
                    // Keep the place, because other settings count positions.
                    good.add(cleaned == null ? com.google.gson.JsonNull.INSTANCE : cleaned);
                }
                return readable(good, name, skipped, reader);
            }
            skipped.add(name);
            return null;
        }
    }

    /** An emptied object can still be the wrong kind of value, like {} where a number belongs. */
    private static com.google.gson.JsonElement readable(com.google.gson.JsonElement value, String name, List<String> skipped,
                                                        java.util.function.Consumer<com.google.gson.JsonElement> reader) {
        try {
            reader.accept(value);
            return value;
        } catch (RuntimeException wrongKind) {
            skipped.add(name);
            return null;
        }
    }

    /** Defaults are in use now, and the next save would replace the file. Set the player's version aside first. */
    private static void keepBrokenFile(Path path) {
        String name = "skyblock-level-colors.broken-" + System.currentTimeMillis() + ".json";
        try {
            try (var files = Files.newDirectoryStream(path.getParent(), "skyblock-level-colors.broken-*.json")) {
                for (Path old : files) {
                    if (Files.mismatch(path, old) == -1) {
                        loadProblem = "Settings file was damaged. Copy kept: " + old.getFileName();
                        return;
                    }
                }
            }
            Files.copy(path, path.resolveSibling(name));
            loadProblem = "Settings file was damaged. Copy kept: " + name;
        } catch (IOException e) {
            writeBlocked = true;
            loadProblem = "Settings file can't be read. Saving is off.";
            LOGGER.error("Could not copy the damaged settings file, so nothing will be saved over it", e);
        }
    }

    static String loadProblem() { return loadProblem; }
    static StyleLibrary library() { return library; }
    static Map<String, String> playerIds() { return playerIds; }

    private static Map<String, Integer> validLevels(Map<String, Integer> found) {
        var valid = new LinkedHashMap<String, Integer>();
        found.forEach((key, level) -> { if (key != null && level != null && level >= 0 && level <= 9999) valid.put(key, level); });
        return Map.copyOf(valid);
    }
    /** The level last seen for a saved player, or -1. */
    static int lastLevel(String key) { return levels.getOrDefault(key, -1); }
    static void noteLevels(Map<String, Integer> seen) {
        var merged = new LinkedHashMap<>(levels);
        merged.putAll(seen);
        if (merged.equals(levels)) return;
        levels = Map.copyOf(merged);
        // Not worth a write each time someone walks by. Any other save includes them too.
        long now = System.nanoTime();
        if (levelsSaved == 0 || now - levelsSaved > 300_000_000_000L) {
            levelsSaved = now;
            write(personalStyle, playerStyles);
        }
    }

    static List<Outfit> outfits() { return outfits; }
    static int wearing() { return wearing; }

    /** Puts on the next outfit and returns its name, or null if there is nothing to change into. */
    static String nextOutfit() {
        if (outfits.isEmpty() || outfits.size() == 1 && outfits.getFirst().look().equals(personalStyle)) return null;
        var kept = new ArrayList<>(outfits);
        int at = wearing;
        if (kept.stream().noneMatch(outfit -> outfit.look().equals(personalStyle)) && !personalStyle.equals(PersonalStyle.DEFAULT)) {
            // Changing clothes must never lose the look that was on.
            kept.add(new Outfit(freeName(kept, "My look"), personalStyle));
            if (at < 0) at = kept.size() - 1;
        }
        int next = (at + 1) % kept.size();
        return saveOutfits(kept, next, kept.get(next).look()) ? kept.get(next).name() : null;
    }

    static String freeName(List<Outfit> taken, String base) {
        for (int copy = 1; ; copy++) {
            String name = copy == 1 ? base : base + " " + copy;
            if (taken.stream().noneMatch(outfit -> outfit.name().equalsIgnoreCase(name))) return name;
        }
    }

    static boolean saveOutfits(List<Outfit> next, int worn, PersonalStyle look) {
        var oldOutfits = outfits;
        int oldWearing = wearing;
        outfits = List.copyOf(next);
        wearing = worn;
        if (write(look, playerStyles)) {
            personalStyle = look;
            return true;
        }
        outfits = oldOutfits;
        wearing = oldWearing;
        return false;
    }

    static void addPlayerIds(Map<String, String> found) {
        var merged = new LinkedHashMap<>(playerIds);
        merged.putAll(found);
        playerIds = Map.copyOf(merged);
        write(personalStyle, playerStyles);
    }

    private static Map<String, String> validIds(Map<String, String> ids) {
        Map<String, String> valid = new LinkedHashMap<>();
        if (ids != null) ids.forEach((key, id) -> {
            String uuid = id == null ? null : PlayerOverrides.key(id);
            if (uuid != null && PlayerOverrides.isUuid(uuid)) valid.put(key, uuid);
        });
        return Map.copyOf(valid);
    }

    /** Writes the current settings to disk. */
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
        if (writeBlocked) return false;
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
        data.seasonalLook = seasonalLook;
        data.christmasDesign = christmasDesign;
        data.christmasBlink = christmasBlink;
        data.lobbyAlerts = lobbyAlerts;
        data.alertOptions = alertOptions;
        data.cheeseProtocolBest = cheeseProtocolBest;
        data.squeakSkin = squeakSkin;
        data.changelogSeen = changelogSeen;
        var cased = new LinkedHashMap<>(names);
        cased.keySet().retainAll(others.keySet());
        data.names = cased;
        data.globalStyling = globalStyling;
        data.camera = camera;
        data.preview = preview;
        data.playerStyles = others;
        var ids = new LinkedHashMap<>(playerIds);
        ids.keySet().retainAll(others.keySet());
        data.playerIds = ids;
        var known = new LinkedHashMap<>(levels);
        known.keySet().retainAll(others.keySet());
        data.levels = known;
        data.outfits = outfits;
        data.wearing = wearing;
        data.arrivalPreferences = arrivalPreferences;
        data.gradientPresets = legacyGradientPresets;
        data.designPresets = designs;
        if (!writeData(path, data)) return false;
        // Forget the account of anyone removed, or the name could never be given to its next owner.
        playerIds = Map.copyOf(ids);
        return true;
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
        } catch (IOException | RuntimeException e) {
            // Gson wraps a full disk in its own exception.
            LOGGER.error("Could not save settings", e);
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException e) {
                    LOGGER.warn("Could not remove a temporary settings file", e);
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

    /** Remembers how a saved player is spelled, or the name behind an account. Written with the next save. */
    static void noteName(String key, String name) {
        if (key == null || name == null) return;
        boolean account = PlayerOverrides.isUuid(key) && name.matches("[A-Za-z0-9_]{1,16}");
        if (account || key.equalsIgnoreCase(name) && !key.equals(name)) names.put(key, name);
    }
    /** Null for an account whose name was never seen. */
    static String casedName(String key) { return names.getOrDefault(key, PlayerOverrides.isUuid(key) ? null : key); }

    static String changelogSeen() { return changelogSeen; }
    /** Stays seen until the game closes even if it can't be saved, or it would open every time. */
    static void saveChangelogSeen(String version) {
        changelogSeen = version;
        write(personalStyle, playerStyles);
    }

    static int squeakSkin() { return squeakSkin; }
    static boolean saveSqueakSkin(int skin) {
        int previous = squeakSkin;
        squeakSkin = skin;
        if (write(personalStyle, playerStyles)) return true;
        squeakSkin = previous;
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
        if (json == null || json.length() > 50_000_000) return false;
        try {
            var root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("tiers") || !root.has("personalStyle") || !root.has("playerStyles")
                    || !root.has("designPresets")) return false;
            Data candidate = GSON.fromJson(root, Data.class);
            if (candidate == null || candidate.tiers == null || candidate.personalStyle == null
                    || candidate.playerStyles == null || candidate.designPresets == null) return false;
            Path path = configPath();
            // Copied as it is, so a damaged file does not stand in the way of its own repair.
            if (Files.exists(path)) {
                Files.copy(path, path.resolveSibling("skynames-before-restore.json"), StandardCopyOption.REPLACE_EXISTING);
            }
            if (!writeData(path, candidate)) return false;
            load();
            return loadProblem == null;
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

    static boolean seasonalLook() { return seasonalLook; }

    static boolean saveSeasonalLook(boolean on) {
        boolean previous = seasonalLook;
        seasonalLook = on;
        if (write(personalStyle, playerStyles)) return true;
        seasonalLook = previous;
        return false;
    }

    static Season.Design christmasDesign() { return christmasDesign; }
    static Season.Blink christmasBlink() { return christmasBlink; }

    static boolean saveChristmas(Season.Design design, Season.Blink blink) {
        var oldDesign = christmasDesign;
        var oldBlink = christmasBlink;
        christmasDesign = design;
        christmasBlink = blink;
        if (write(personalStyle, playerStyles)) return true;
        christmasDesign = oldDesign;
        christmasBlink = oldBlink;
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

    static boolean saveProfiles(PersonalStyle own, Map<String, PersonalStyle> others, Map<String, ArrivalPreference> arrivals,
                                StyleLibrary updated, List<Outfit> clothes, int worn) {
        var previous = library;
        var oldOutfits = outfits;
        int oldWearing = wearing;
        library = updated;
        outfits = List.copyOf(clothes);
        wearing = worn;
        if (saveProfiles(own, others, arrivals)) return true;
        library = previous;
        outfits = oldOutfits;
        wearing = oldWearing;
        return false;
    }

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
        boolean tourSeen, reducedMotion, seasonalLook;
        Season.Design christmasDesign;
        Season.Blink christmasBlink;
        LobbyAlerts.Mode lobbyAlerts;
        AlertOptions alertOptions;
        int cheeseProtocolBest, squeakSkin;
        String changelogSeen;
        Map<String, String> names;
        GlobalStyling globalStyling;
        StyleLibrary library;
        Map<String, String> playerIds;
        Map<String, Integer> levels;
        List<Outfit> outfits;
        Integer wearing;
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
