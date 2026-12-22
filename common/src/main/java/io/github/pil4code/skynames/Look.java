package io.github.pil4code.skynames;

import java.util.Map;

/**
 * How one piece of text looks: either a name or a level number.
 * Blank text keeps the real name or level. Letter styles count the characters that are shown,
 * so they also work while the text is blank.
 */
record Look(String text, String color, boolean chroma, TextEffects effects, TextGradient gradient,
            Map<Integer, GlyphStyle> glyphs, Lettering lettering) {
    static final Look PLAIN = new Look("", "", false, TextEffects.NONE, null, Map.of(), Lettering.NONE);

    enum Paint { NONE, SOLID, GRADIENT, RAINBOW }

    static boolean hasToken(String text) { return text.contains("{name}") || text.contains("{level}") || text.contains("{rank}"); }

    static String expand(String text, String real) {
        return text.isEmpty() ? real : text.replace("{name}", real).replace("{level}", real).replace("{rank}", real);
    }

    Look {
        String raw = text == null ? "" : text;
        text = raw.strip();
        color = color == null || !color.matches("[0-9a-fA-F]{6}") ? "" : color;
        effects = effects == null ? TextEffects.NONE : effects;
        gradient = gradient == null || !gradient.isValid() ? null : gradient;
        glyphs = GlyphStyle.forTrimmedText(glyphs, raw, text);
        lettering = lettering == null ? Lettering.NONE : lettering;
    }

    boolean plain() { return equals(PLAIN); }

    Paint paint() {
        return gradient != null ? Paint.GRADIENT : chroma ? Paint.RAINBOW : color.isEmpty() ? Paint.NONE : Paint.SOLID;
    }

    Look withText(String value) { return new Look(value, color, chroma, effects, gradient, glyphs, lettering); }
    Look withGlyphs(Map<Integer, GlyphStyle> value) { return new Look(text, color, chroma, effects, gradient, value, lettering); }
    Look withLettering(Lettering value) { return new Look(text, color, chroma, effects, gradient, glyphs, value); }

    /** Paint for the whole text. Letters keep their effects but follow the new paint. */
    Look painted(String hex, boolean rainbow, TextGradient colors) {
        return new Look(text, hex, rainbow, effects, colors, GlyphStyle.withoutColor(glyphs), lettering);
    }

    Look withEffect(int index, boolean value) {
        boolean[] flags = {effects.bold(), effects.italic(), effects.underline(), effects.strikethrough()};
        flags[index] = value;
        return new Look(text, color, chroma, new TextEffects(flags[0], flags[1], flags[2], flags[3]), gradient,
                GlyphStyle.withoutEffect(glyphs, index), lettering);
    }
}
