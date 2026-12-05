package com.yourname.levelcolors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure logic: no Minecraft API dependency.
 * Parses a SkyBlock level out of arbitrary text and computes the color that
 * should be applied for it, based on a user-configurable list of tiers.
 *
 * Wire this into Fabric by calling getColorForLevel(...) wherever you
 * intercept the scoreboard/tab/chat/nametag text, then apply the returned
 * RGB as a TextColor on just the level-number portion of the Text.
 *
 * Tiers are now fully dynamic (see Tier below) instead of a hardcoded
 * 480+ array - LevelColorsConfig loads/saves them and the config screen
 * edits them. This class stays free of Minecraft/Fabric imports so it's
 * still unit-testable standalone (see the README's "Test the logic before
 * touching rendering" step).
 */
public class LevelColorUtil {

    // Confirmed from a real Hypixel tab-list screenshot (Sept 1, 2026):
    // levels show as a bracketed prefix before the player name, e.g.
    // "[285] pil4" - no word "Level" anywhere. Kept the old word-based
    // forms as a fallback in case other UI elements (chat, /level command
    // output, etc.) still use those.
    private static final Pattern LEVEL_PATTERN =
            Pattern.compile("\\[(?:§.)*?(\\d{1,3})(?:§.)*?\\]|(?:SkyBlock )?Level:?\\s*(\\d{1,3})", Pattern.CASE_INSENSITIVE);

    /**
     * One row a user can configure in the settings screen: "between startLevel
     * and endLevel (inclusive), use this color (or chroma)". Public no-arg
     * constructor + public fields so Gson can (de)serialize this directly
     * with no extra setup.
     */
    public static class Tier {
        public int startLevel;
        public int endLevel;
        public int colorRgb;
        public boolean chroma;
        public TextGradient gradient;
        public String displayText = ""; // empty = show the real level number

        public Tier() {
            // for Gson
        }

        public Tier(int startLevel, int endLevel, int colorRgb, boolean chroma) {
            this.startLevel = startLevel;
            this.endLevel = endLevel;
            this.colorRgb = colorRgb;
            this.chroma = chroma;
        }

        public Tier copy() {
            Tier t = new Tier(startLevel, endLevel, colorRgb, chroma);
            t.displayText = displayText;
            t.gradient = gradient;
            return t;
        }

        int gradientOffset(int level) { return Math.clamp(level, startLevel, endLevel) - startLevel; }
        int gradientLength() { return endLevel - startLevel + 1; }

        int colorAt(int level, long now) {
            if (gradient != null && gradient.isValid()) return gradient.colorAt(gradientOffset(level), gradientLength(), now);
            return chroma ? chromaColor(now) : colorRgb;
        }
    }

    // The live tier list. Replaced wholesale by setTiers(...) - either from
    // LevelColorsConfig on load, or from the config screen on save. Starts
    // out matching the mod's original hardcoded behavior (480-619 in 40-level
    // bands, 620+ chroma) so a fresh install with no config file yet looks
    // the same as before.
    private static volatile List<Tier> tiers = defaultTiers();

    static List<Tier> defaultTiers() {
        List<Tier> defaults = new ArrayList<>();
        defaults.add(new Tier(480, 519, 0x9B59FF, false)); // violet
        defaults.add(new Tier(520, 559, 0xFF4FD8, false)); // magenta
        defaults.add(new Tier(560, 599, 0xFF8C1A, false)); // orange
        defaults.add(new Tier(600, 619, 0xFFD700, false)); // gold
        defaults.add(new Tier(620, 999, 0, true));          // chroma cap
        return defaults;
    }

    /** Replaces the whole tier list (sorted ascending by startLevel). Never null/empty-unsafe - pass a copy if the caller keeps editing its own list afterward. */
    public static void setTiers(List<Tier> newTiers) {
        List<Tier> sorted = new ArrayList<>(newTiers);
        sorted.sort(Comparator.comparingInt(t -> t.startLevel));
        tiers = Collections.unmodifiableList(sorted);
    }

    /** Returns a mutable copy of the current tiers, safe for a config screen to edit without affecting live rendering until setTiers(...) is called again. */
    public static List<Tier> getTiers() {
        List<Tier> copy = new ArrayList<>();
        for (Tier t : tiers) {
            copy.add(t.copy());
        }
        return copy;
    }

    /** Returns whichever capture group actually matched (bracket form uses group 1, word form uses group 2). */
    private static int matchedGroup(Matcher m) {
        return m.group(1) != null ? 1 : 2;
    }

    /** Level plus the exact character range its digits occupy, from a single regex pass. */
    public static class LevelMatch {
        public final int level;
        public final int rangeStart;
        public final int rangeEnd;

        LevelMatch(int level, int rangeStart, int rangeEnd) {
            this.level = level;
            this.rangeStart = rangeStart;
            this.rangeEnd = rangeEnd;
        }
    }

    /**
     * Combines extractLevel(...) and findLevelDigitRange(...) into a single
     * regex pass. Mixins that run every frame (scoreboard, nametags) should
     * use this instead of calling both separately - it's the same result,
     * just without matching the same string twice per line per frame.
     */
    public static LevelMatch findLevel(String rawText) {
        Matcher m = LEVEL_PATTERN.matcher(rawText);
        if (!m.find()) {
            return null;
        }
        int g = matchedGroup(m);
        try {
            int level = Integer.parseInt(m.group(g));
            return new LevelMatch(level, m.start(g), m.end(g));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Extracts the level number from a raw text string, or -1 if none found. */
    public static int extractLevel(String rawText) {
        Matcher m = LEVEL_PATTERN.matcher(rawText);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(matchedGroup(m)));
            } catch (NumberFormatException ignored) {}
        }
        return -1;
    }

    /**
     * Returns the RGB color to apply for a given level, or -1 if no
     * configured tier's [startLevel, endLevel] range contains this level
     * and Hypixel's default styling should be left alone.
     *
     * If two tiers' ranges overlap for a given level, the first match found
     * (tiers are stored sorted ascending by startLevel) wins - avoid
     * overlapping ranges in the config screen to keep this predictable.
     *
     * @param level     parsed SkyBlock level
     * @param nowMillis current time in ms, for chroma animation (System.currentTimeMillis())
     */
    public static int getColorForLevel(int level, long nowMillis) {
        Tier tier = tierForLevel(level);
        return tier == null ? -1 : tier.colorAt(level, nowMillis);
    }

    static Tier tierForLevel(int level) {
        for (Tier t : tiers) {
            if (level >= t.startLevel && level <= t.endLevel) {
                return t;
            }
        }
        return null;
    }

    /**
     * Returns the text that should replace the real level digits for this
     * level, or null if no tier applies or the matching tier has no override
     * set (in which case the real level number should be shown, as before).
     */
    public static String getDisplayTextForLevel(int level) {
        for (Tier t : tiers) {
            if (level >= t.startLevel && level <= t.endLevel) {
                return (t.displayText != null && !t.displayText.isEmpty()) ? t.displayText : null;
            }
        }
        return null;
    }

    /**
     * Smooth rainbow cycle, ~4 second period. Returns 0xRRGGBB.
     * Call this every frame/tick with the current time for animation;
     * the color will drift smoothly.
     */
    public static int chromaColor(long nowMillis) {
        float period = 4000f; // ms for a full hue cycle - tweak for speed
        float hue = (nowMillis % (long) period) / period; // 0.0 - 1.0
        int rgb = java.awt.Color.HSBtoRGB(hue, 0.85f, 1.0f) & 0xFFFFFF;
        return rgb;
    }

    /** Convenience: splits "[512] pil4" or "Level 512" style text into prefix/number/suffix. */
    public static String[] splitOnLevel(String rawText) {
        Matcher m = LEVEL_PATTERN.matcher(rawText);
        if (!m.find()) return new String[] { rawText, "", "" };
        int g = matchedGroup(m);
        return new String[] {
                rawText.substring(0, m.start(g)),
                m.group(g),
                rawText.substring(m.end(g))
        };
    }

    /**
     * Returns the {start, end} character indices (into rawText) of just the
     * level-number digits, or null if no level was found. Used so callers can
     * recolor exactly that span and leave every other character's existing
     * styling (rank colors, bold, etc.) completely untouched.
     */
    public static int[] findLevelDigitRange(String rawText) {
        Matcher m = LEVEL_PATTERN.matcher(rawText);
        if (!m.find()) return null;
        int g = matchedGroup(m);
        return new int[] { m.start(g), m.end(g) };
    }
}
