package io.github.pil4code.skynames;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.LinkedHashMap;
import java.util.Map;

public record GlyphStyle(Integer rgb, Boolean bold, Boolean italic, Boolean underline, Boolean strikethrough,
                         boolean chroma, TextGradient.Glyph movingGradient) {
    static final GlyphStyle NONE = new GlyphStyle(null, null, null, null, null);

    public GlyphStyle(Integer rgb, Boolean bold, Boolean italic, Boolean underline, Boolean strikethrough) {
        this(rgb, bold, italic, underline, strikethrough, false);
    }

    public GlyphStyle(Integer rgb, Boolean bold, Boolean italic, Boolean underline, Boolean strikethrough, boolean chroma) {
        this(rgb, bold, italic, underline, strikethrough, chroma, null);
    }

    public GlyphStyle {
        if (movingGradient != null && !movingGradient.valid()) movingGradient = null;
    }

    GlyphStyle withColor(int color) {
        return new GlyphStyle(color, bold, italic, underline, strikethrough);
    }

    GlyphStyle withChroma() {
        return new GlyphStyle(null, bold, italic, underline, strikethrough, true);
    }

    static Map<Integer, GlyphStyle> gradient(Map<Integer, GlyphStyle> current, int from, int to, TextGradient colors) {
        Map<Integer, GlyphStyle> updated = new LinkedHashMap<>(current);
        for (int index = from; index < to; index++) {
            GlyphStyle style = updated.getOrDefault(index, NONE);
            updated.put(index, colors.motion() == TextGradient.Motion.STATIC
                    ? style.withColor(colors.colorAt(index - from, to - from))
                    : new GlyphStyle(null, style.bold, style.italic, style.underline, style.strikethrough, false,
                    new TextGradient.Glyph(colors, index - from, to - from)));
        }
        return updated;
    }

    static Map<Integer, GlyphStyle> withoutColor(Map<Integer, GlyphStyle> styles) {
        return map(styles, style -> new GlyphStyle(null, style.bold, style.italic, style.underline, style.strikethrough));
    }

    static Map<Integer, GlyphStyle> withoutEffect(Map<Integer, GlyphStyle> styles, int effect) {
        return map(styles, style -> style.withEffect(effect, null));
    }

    private static Map<Integer, GlyphStyle> map(Map<Integer, GlyphStyle> styles, java.util.function.UnaryOperator<GlyphStyle> change) {
        Map<Integer, GlyphStyle> updated = new LinkedHashMap<>();
        styles.forEach((index, style) -> {
            GlyphStyle changed = change.apply(style);
            if (!changed.equals(NONE)) updated.put(index, changed);
        });
        return updated;
    }

    /** Upside-down text is written backwards, so its letter styles must be too. */
    static Map<Integer, GlyphStyle> reversed(Map<Integer, GlyphStyle> styles, int length) {
        Map<Integer, GlyphStyle> updated = new LinkedHashMap<>();
        styles.forEach((index, style) -> { if (index < length) updated.put(length - 1 - index, style); });
        return updated;
    }

    GlyphStyle withEffect(int effect, Boolean value) {
        return switch (effect) {
            case 0 -> new GlyphStyle(rgb, value, italic, underline, strikethrough, chroma, movingGradient);
            case 1 -> new GlyphStyle(rgb, bold, value, underline, strikethrough, chroma, movingGradient);
            case 2 -> new GlyphStyle(rgb, bold, italic, value, strikethrough, chroma, movingGradient);
            case 3 -> new GlyphStyle(rgb, bold, italic, underline, value, chroma, movingGradient);
            default -> throw new IllegalArgumentException("Unknown text effect");
        };
    }

    boolean effect(int effect, TextEffects base) {
        return switch (effect) {
            case 0 -> bold == null ? base.bold() : bold;
            case 1 -> italic == null ? base.italic() : italic;
            case 2 -> underline == null ? base.underline() : underline;
            case 3 -> strikethrough == null ? base.strikethrough() : strikethrough;
            default -> throw new IllegalArgumentException("Unknown text effect");
        };
    }

    Style apply(Style style, TextColor chromaTint) {
        return apply(style, chromaTint, 0, false);
    }

    Style apply(Style style, TextColor chromaTint, long now, boolean chat) {
        if (movingGradient != null) {
            style = style.withColor(movingGradient.tint(now, chat));
        } else if (chroma && chromaTint != null) {
            style = style.withColor(chromaTint);
        } else if (rgb != null && rgb >= 0 && rgb <= 0xFFFFFF) {
            style = style.withColor(rgb);
        }
        if (bold != null) {
            style = style.withBold(bold);
        }
        if (italic != null) {
            style = style.withItalic(italic);
        }
        if (underline != null) {
            style = style.withUnderlined(underline);
        }
        if (strikethrough != null) {
            style = style.withStrikethrough(strikethrough);
        }
        return style;
    }

    static Map<Integer, GlyphStyle> edited(Map<Integer, GlyphStyle> styles, String before, String after, int caret) {
        if (styles.isEmpty() || before.equals(after)) {
            return styles;
        }
        int[] oldText = before.codePoints().toArray();
        int[] newText = after.codePoints().toArray();
        int afterCaret = after.codePointCount(0, Math.clamp(caret, 0, after.length()));
        int expectedSuffix = newText.length - afterCaret;
        int suffix = 0;
        while (suffix < Math.min(oldText.length, newText.length)
                && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) {
            suffix++;
        }
        // Minecraft places the caret at the end of an insertion or the start of a deletion.
        // That identifies the unchanged suffix when repeated letters make a text diff ambiguous.
        suffix = suffix >= expectedSuffix ? expectedSuffix : 0;
        int prefix = 0;
        while (prefix + suffix < Math.min(oldText.length, newText.length) && oldText[prefix] == newText[prefix]) {
            prefix++;
        }
        Map<Integer, GlyphStyle> updated = new LinkedHashMap<>();
        for (var entry : styles.entrySet()) {
            int index = entry.getKey();
            if (index < prefix) {
                updated.put(index, entry.getValue());
            } else if (index >= oldText.length - suffix) {
                updated.put(index + newText.length - oldText.length, entry.getValue());
            }
        }
        return updated;
    }

    /** More than the longest nickname can show, even if it repeats the real name. */
    static final int MOST_LETTERS = 256;

    static Map<Integer, GlyphStyle> forTrimmedText(Map<Integer, GlyphStyle> styles, String raw, String trimmed) {
        if (styles == null || styles.isEmpty()) {
            return Map.of();
        }
        // Blank text and {name}/{level} show the real value, whose length is only known when drawing.
        boolean open = trimmed.isEmpty() || Look.hasToken(trimmed);
        int first = trimmed.isEmpty() ? 0 : raw.codePointCount(0, raw.length() - raw.stripLeading().length());
        int length = open ? MOST_LETTERS : trimmed.codePointCount(0, trimmed.length());
        Map<Integer, GlyphStyle> valid = new LinkedHashMap<>();
        styles.forEach((index, style) -> {
            if (index != null && index >= first && index < first + length && style != null) {
                valid.put(index - first, style);
            }
        });
        return Map.copyOf(valid);
    }
}
