package io.github.pil4code.skynames;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import java.util.Map;

record ArrivalDesign(Integer color, boolean chroma, TextEffects effects, TextGradient gradient,
                     Map<Integer, GlyphStyle> glyphs) {
    static final ArrivalDesign DEFAULT = new ArrivalDesign(null, false, TextEffects.NONE, null, Map.of());

    ArrivalDesign {
        effects = effects == null ? TextEffects.NONE : effects;
        gradient = gradient != null && gradient.isValid() ? gradient : null;
        glyphs = glyphs == null ? Map.of() : glyphs;
    }

    Style apply(Style base, int index, int length, long time, boolean animated) {
        TextColor tint = PersonalStyle.chromaTint(time, animated);
        Style styled = effects.apply(base);
        if (gradient != null) styled = styled.withColor(gradient.tint(index, length, time, animated));
        else if (chroma) styled = styled.withColor(tint);
        else if (color != null) styled = styled.withColor(color);
        return glyphs.getOrDefault(index, GlyphStyle.NONE).apply(styled, tint, time, animated);
    }
}
