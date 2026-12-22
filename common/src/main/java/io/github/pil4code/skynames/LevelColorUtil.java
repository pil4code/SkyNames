package io.github.pil4code.skynames;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Level rules ("levels 480 to 519 are violet") and the shared rainbow. Has no Minecraft dependency. */
public class LevelColorUtil {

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

    /** The first matching rule wins. The editor does not allow overlaps. */
    static Tier tierForLevel(int level) {
        for (Tier t : tiers) {
            if (level >= t.startLevel && level <= t.endLevel) {
                return t;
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
}
