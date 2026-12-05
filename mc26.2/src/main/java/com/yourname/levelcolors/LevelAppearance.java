package com.yourname.levelcolors;

import net.minecraft.network.chat.TextColor;
import java.util.Map;

public record LevelAppearance(boolean enabled, String replacement, String color, boolean chroma, TextEffects effects,
                              TextGradient gradient, Map<Integer, GlyphStyle> characters) {
    public static final LevelAppearance DEFAULT = new LevelAppearance(false, "", "", false);

    public LevelAppearance {
        String raw = replacement == null ? "" : replacement;
        replacement = raw.strip();
        characters = GlyphStyle.forTrimmedText(characters, raw, replacement);
        color = color == null ? "" : color.strip();
        effects = effects == null ? TextEffects.NONE : effects;
        gradient = gradient == null || !gradient.isValid() ? null : gradient;
    }

    public LevelAppearance(boolean enabled, String replacement, String color, boolean chroma) {
        this(enabled, replacement, color, chroma, TextEffects.NONE);
    }

    public LevelAppearance(boolean enabled, String replacement, String color, boolean chroma, TextEffects effects) {
        this(enabled, replacement, color, chroma, effects, null);
    }

    public LevelAppearance(boolean enabled, String replacement, String color, boolean chroma,
                           TextEffects effects, TextGradient gradient) {
        this(enabled, replacement, color, chroma, effects, gradient, Map.of());
    }

    private static final int[] TIER_COLORS = {0xAAAAAA,0xFFFFFF,0xFFFF55,0x55FF55,0x00AA00,0x55FFFF,
            0x00AAAA,0x5555FF,0xFF55FF,0xAA00AA,0xFFAA00,0xFF5555,0xAA0000};
    static int tierColor(int level) {
        return TIER_COLORS[Math.clamp(level/40,0,TIER_COLORS.length-1)];
    }

    public boolean hasValidColor() {
        return color.isEmpty() || color.matches("[0-9a-fA-F]{6}");
    }

    TextColor tint(long now, TextColor animatedColor) {
        if (chroma) {
            return animatedColor == null ? TextColor.fromRgb(LevelColorUtil.chromaColor(now)) : animatedColor;
        }
        return color.isEmpty() || !hasValidColor() ? null : TextColor.fromRgb(Integer.parseInt(color, 16));
    }
}
