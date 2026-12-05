package com.yourname.levelcolors;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import java.util.function.UnaryOperator;
import java.util.Map;

/**
 * Minecraft-aware companion to LevelColorUtil. Kept separate from that class
 * so LevelColorUtil can stay pure-Java and unit-testable outside Minecraft.
 *
 * BUG FIXED HERE: an earlier version of both Mixins flattened the whole
 * display name to a plain string and rebuilt it with Component.literal(...),
 * which silently discarded the original per-run styling - e.g. MVP+/MVP++
 * rank name colors got wiped to plain white. recolorRange(...) below walks
 * the original Component's actual style runs via FormattedText#visit and
 * only overrides color on the exact character span containing the level
 * digits, leaving every other run's original Style object untouched.
 */
public final class TextStyleUtil {

    private TextStyleUtil() {}

    public static String renderedString(Component component) {
        StringBuilder text = new StringBuilder();
        component.visit((FormattedText.StyledContentConsumer<Void>) (style, contents) -> {
            text.append(contents);
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return text.toString();
    }

    /**
     * Returns a copy of `original` with only the characters in [start, end)
     * recolored to `rgb`. Every other character keeps its original style
     * (color, bold, italic, etc.) exactly as Hypixel sent it.
     */
    public static MutableComponent recolorRange(Component original, int start, int end, int rgb) {
        MutableComponent result = Component.empty();
        int[] pos = {0};

        original.visit((FormattedText.StyledContentConsumer<Void>) (style, contents) -> {
            int segStart = pos[0];
            int segEnd = segStart + contents.length();
            pos[0] = segEnd;

            int overlapStart = Math.max(segStart, start);
            int overlapEnd = Math.min(segEnd, end);

            if (overlapStart >= overlapEnd) {
                // This run doesn't touch the level digits at all - keep it exactly as-is.
                result.append(Component.literal(contents).setStyle(style));
            } else {
                if (overlapStart > segStart) {
                    result.append(Component.literal(contents.substring(0, overlapStart - segStart)).setStyle(style));
                }
                // Preserve the run's original style (bold/italic/etc.), just override color.
                result.append(Component.literal(contents.substring(overlapStart - segStart, overlapEnd - segStart))
                        .setStyle(style.withColor(rgb)));
                if (overlapEnd < segEnd) {
                    result.append(Component.literal(contents.substring(overlapEnd - segStart)).setStyle(style));
                }
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);

        return result;
    }

    /**
     * Like recolorRange(...), but replaces the characters in [start, end)
     * with replacementText entirely (e.g. a word or symbol instead of the
     * real level digits), rather than just recoloring them. Everything
     * outside that range keeps its original style untouched.
     *
     * If the range happens to span more than one style run (rare, but
     * possible if Hypixel colors individual digits differently), the whole
     * range still collapses to a single instance of replacementText, styled
     * using whichever run it first overlapped.
     */
    public static MutableComponent replaceLevelText(Component original, int start, int end, String replacementText, int rgb) {
        return styleRange(original, start, end, replacementText, style -> rgb == -1 ? style : style.withColor(rgb));
    }

    public static MutableComponent styleRange(Component original, int start, int end, String replacementText, UnaryOperator<Style> transform) {
        return styleRange(original, start, end, replacementText, transform, null);
    }

    static MutableComponent styleRange(Component original, int start, int end, String replacementText,
                                       UnaryOperator<Style> transform, TextGradient gradient) {
        return styleRange(original, start, end, replacementText, transform, gradient, Map.of(), null);
    }

    static MutableComponent styleRange(Component original, int start, int end, String replacementText,
                                       UnaryOperator<Style> transform, TextGradient gradient,
                                       Map<Integer, GlyphStyle> characters, TextColor chromaTint) {
        return styleRange(original, start, end, replacementText, transform, gradient, characters, chromaTint, 0, false);
    }

    static MutableComponent styleRange(Component original, int start, int end, String replacementText,
                                       UnaryOperator<Style> transform, TextGradient gradient,
                                       Map<Integer, GlyphStyle> characters, TextColor chromaTint, long now, boolean chat) {
        MutableComponent result = Component.empty();
        int[] pos = {0};
        boolean[] replaced = {false};
        int[] glyph = {0};
        int length = 0;
        if (gradient != null) {
            String text = replacementText == null ? renderedString(original).substring(start, end) : replacementText;
            length = text.codePointCount(0, text.length());
        }
        int glyphCount = length;

        original.visit((FormattedText.StyledContentConsumer<Void>) (style, contents) -> {
            int segStart = pos[0];
            int segEnd = segStart + contents.length();
            pos[0] = segEnd;

            int overlapStart = Math.max(segStart, start);
            int overlapEnd = Math.min(segEnd, end);

            if (overlapStart >= overlapEnd) {
                result.append(Component.literal(contents).setStyle(style));
            } else {
                if (overlapStart > segStart) {
                    result.append(Component.literal(contents.substring(0, overlapStart - segStart)).setStyle(style));
                }
                if (replacementText == null) {
                    appendStyled(result, contents.substring(overlapStart - segStart, overlapEnd - segStart),
                            transform.apply(style), gradient, characters, chromaTint, glyph, glyphCount, now, chat);
                } else if (!replaced[0]) {
                    appendStyled(result, replacementText, transform.apply(style), gradient, characters, chromaTint, glyph, glyphCount, now, chat);
                    replaced[0] = true;
                }
                if (overlapEnd < segEnd) {
                    result.append(Component.literal(contents.substring(overlapEnd - segStart)).setStyle(style));
                }
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);

        return result;
    }

    private static void appendStyled(MutableComponent result, String text, Style style, TextGradient gradient,
                                     Map<Integer, GlyphStyle> characters, TextColor chromaTint,
                                     int[] glyph, int glyphCount, long now, boolean chat) {
        if (gradient == null && characters.isEmpty()) {
            result.append(Component.literal(text).setStyle(style));
            return;
        }
        for (int offset = 0; offset < text.length();) {
            int end = offset + Character.charCount(text.codePointAt(offset));
            int index = glyph[0]++;
            Style color = gradient == null ? style : style.withColor(gradient.tint(index, glyphCount, now, chat));
            GlyphStyle character = characters.get(index);
            result.append(Component.literal(text.substring(offset, end))
                    .setStyle(character == null ? color : character.apply(color, chromaTint, now, chat)));
            offset = end;
        }
    }
}
