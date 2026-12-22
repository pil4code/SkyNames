package io.github.pil4code.skynames;

import net.minecraft.network.chat.Style;

public record TextEffects(boolean bold, boolean italic, boolean underline, boolean strikethrough) {
    public static final TextEffects NONE = new TextEffects(false, false, false, false);

    Style apply(Style style) {
        if (bold) {
            style = style.withBold(true);
        }
        if (italic) {
            style = style.withItalic(true);
        }
        if (underline) {
            style = style.withUnderlined(true);
        }
        if (strikethrough) {
            style = style.withStrikethrough(true);
        }
        return style;
    }
}
