package io.github.pil4code.skynames;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import java.util.function.UnaryOperator;

/** Changes part of a chat component while keeping every other run exactly as the server sent it. */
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

    /** Changes the style, and the text if replacement is not null, of the characters from start to end. */
    public static MutableComponent styleRange(Component original, int start, int end, String replacement, UnaryOperator<Style> change) {
        return replace(original, start, end, replacement, (result, text, style) ->
                result.append(Component.literal(text).setStyle(change.apply(style))));
    }

    static MutableComponent paint(Component original, int start, int end, String replacement, Look look, long now, boolean live,
                                  UnaryOperator<Style> extra) {
        String shown = replacement == null ? renderedString(original).substring(start, end) : replacement;
        var brush = new Brush(look, shown.codePointCount(0, shown.length()), now, live);
        return replace(original, start, end, replacement, (result, text, style) -> brush.write(result, text, extra.apply(style)));
    }

    /** Text that is not in the game, such as a font's own name. */
    static MutableComponent styled(String text, Look look) {
        return paint(Component.literal(text), 0, text.length(), look.lettering().convert(text), look, 0, false, style -> style);
    }

    private interface Writer { void write(MutableComponent result, String text, Style style); }

    private static MutableComponent replace(Component original, int start, int end, String replacement, Writer writer) {
        MutableComponent result = Component.empty();
        int[] position = {0};
        boolean[] replaced = {false};
        original.visit((FormattedText.StyledContentConsumer<Void>) (style, contents) -> {
            int runStart = position[0], runEnd = runStart + contents.length();
            position[0] = runEnd;
            int from = Math.max(runStart, start) - runStart, to = Math.min(runEnd, end) - runStart;
            if (from >= to) {
                result.append(Component.literal(contents).setStyle(style));
                return java.util.Optional.empty();
            }
            if (from > 0) result.append(Component.literal(contents.substring(0, from)).setStyle(style));
            Style active = styleAt(contents, from, style);
            if (replacement == null) writer.write(result, contents.substring(from, to), active);
            else if (!replaced[0]) writer.write(result, replacement, active);
            replaced[0] = true;
            if (to < contents.length()) {
                // A legacy reset must restore the original run, not the inherited tint.
                int reset = to;
                while (reset < contents.length() && !contents.regionMatches(true, reset, "§r", 0, 2)) reset++;
                if (to < reset) result.append(Component.literal(contents.substring(to, reset)).setStyle(styleAt(contents, to, style)));
                if (reset < contents.length()) result.append(Component.literal(contents.substring(reset)).setStyle(style));
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    /** Hearts, stars and other pictures. Fake bold and italics only smear them. */
    static boolean isSymbol(int point) { return point > 0x7E && (point < 0xFF01 || point > 0xFF5E) && point != '§' && point != 0xFFFC && !Character.isLetterOrDigit(point); }

    /** Writes text in one look, one letter at a time where letters differ. */
    private static final class Brush {
        private final Look look;
        private final int length;
        private final long now;
        private final boolean live;
        private final TextColor tint;
        private int index;

        Brush(Look look, int length, long now, boolean live) {
            this.look = look;
            this.length = length;
            this.now = now;
            this.live = live;
            tint = look.chroma() ? PersonalStyle.chromaTint(now, live)
                    : look.color().isEmpty() ? null : TextColor.fromRgb(Integer.parseInt(look.color(), 16));
        }

        void write(MutableComponent result, String text, Style base) {
            Style style = look.effects().apply(tint == null ? base : base.withColor(tint));
            boolean single = look.gradient() != null || !look.glyphs().isEmpty() || look.lettering().motion() != 0;
            for (int offset = 0; offset < text.length();) {
                int point = text.codePointAt(offset), end = offset + Character.charCount(point);
                boolean symbol = isSymbol(point);
                if (!single) {
                    while (end < text.length() && isSymbol(text.codePointAt(end)) == symbol) end += Character.charCount(text.codePointAt(end));
                }
                result.append(Component.literal(text.substring(offset, end)).setStyle(finish(single ? letter(style, index++) : style, symbol)));
                offset = end;
            }
        }

        private Style letter(Style style, int at) {
            if (look.gradient() != null) style = style.withColor(look.gradient().tint(at, length, now, live));
            GlyphStyle own = look.glyphs().get(at);
            if (own != null) style = own.apply(style, PersonalStyle.chromaTint(now, live), now, live);
            if (look.lettering().motion() == 0) return style;
            TextColor base = style.getColor();
            java.util.function.LongFunction<TextColor> moving = time -> {
                TextColor resolved = PersonalStyle.liveTint(base, time);
                return TextColor.fromRgb(look.lettering().animate(resolved == null ? 0xffffff : resolved.getValue(), at, time));
            };
            return style.withColor(live ? TextGradient.marker(moving) : moving.apply(now));
        }

        private Style finish(Style style, boolean symbol) {
            var lettering = look.lettering();
            if (lettering.shadow() != null) style = style.withShadowColor(0xFF000000 | lettering.shadow());
            if (symbol) return style.withBold(false).withItalic(false);
            var font = lettering.typeface().drawn();
            return font == null ? style : style.withFont(font);
        }
    }

    // Inline formatting belongs to a single literal. Carry it across a new
    // component boundary without leaking a replacement color into the suffix.
    private static Style styleAt(String contents, int cut, Style base) {
        int first = contents.indexOf('§');
        if (first < 0 || first >= cut) return base;
        Style[] active = {base};
        net.minecraft.util.StringDecomposer.iterateFormatted(contents.substring(0, cut) + " ", base,
                (index, style, point) -> {
                    if (index == cut) active[0] = style;
                    return true;
                });
        return active[0];
    }
}
