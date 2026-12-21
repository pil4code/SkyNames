package com.yourname.levelcolors;

import java.util.List;
import java.util.HashMap;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import net.minecraft.network.chat.TextColor;

public record TextGradient(List<Integer> colors, Motion motion, Speed speed, boolean reversed, List<Double> positions) {
    static final int MAX_COLORS = 6;
    private static final HashMap<Integer, ChatColor> CHAT_COLORS = new HashMap<>();
    private static final ReferenceQueue<TextColor> EXPIRED = new ReferenceQueue<>();
    private static int nextMarker = 0x7A5AA0;

    private static final class ChatColor extends WeakReference<TextColor> {
        final int rgb;
        final java.util.function.LongFunction<TextColor> glyph;
        ChatColor(TextColor color, java.util.function.LongFunction<TextColor> glyph) {
            super(color, EXPIRED);
            rgb = color.getValue();
            this.glyph = glyph;
        }
    }

    enum Motion { STATIC, FLOW, BOUNCE }
    enum Speed {
        SLOW(6400), NORMAL(3200), FAST(1600);
        final int period;
        Speed(int period) { this.period = period; }
    }

    record Glyph(TextGradient gradient, int index, int length) {
        boolean valid() { return gradient != null && gradient.isValid() && length > 0 && index >= 0 && index < length; }
        TextColor tint(long now, boolean chat) {
            return gradient.tint(index, length, now, chat);
        }
    }

    public TextGradient(List<Integer> colors) {
        this(colors, Motion.STATIC, Speed.NORMAL, false);
    }

    public TextGradient(List<Integer> colors, Motion motion, Speed speed, boolean reversed) {
        this(colors, motion, speed, reversed, List.of());
    }

    static boolean validPositions(List<Double> stops, int size) {
        if (stops == null || size < 2 || stops.size() != size) return false;
        double previous = -1;
        for (Double stop : stops) {
            if (stop == null || !Double.isFinite(stop) || stop <= previous || stop > 1) return false;
            previous = stop;
        }
        return stops.getFirst() == 0.0 && stops.getLast() == 1.0;
    }

    double stopAt(int index) {
        return positions.isEmpty() ? index / (double) (colors.size() - 1) : positions.get(index);
    }

    public TextGradient {
        colors = colors == null ? List.of() : colors.stream()
                .filter(rgb -> rgb != null && rgb >= 0 && rgb <= 0xFFFFFF)
                .limit(MAX_COLORS).toList();
        positions = validPositions(positions, colors.size()) ? List.copyOf(positions) : List.of();
        motion = motion == null ? Motion.STATIC : motion;
        speed = speed == null ? Speed.NORMAL : speed;
    }

    boolean isValid() {
        return colors.size() >= 2;
    }

    int colorAt(int index, int length) {
        return colorAt(index, length, 0);
    }

    int colorAt(int index, int length, long now) {
        double base = length <= 1 ? 0 : (double) index / (length - 1);
        double offset = (double) Math.floorMod(now, speed.period) / speed.period;
        if (reversed) offset = -offset;
        double position = base;
        if (motion == Motion.FLOW) {
            double wrapped = base * (colors.size() - 1) / colors.size() + offset;
            position = (wrapped - Math.floor(wrapped)) * colors.size();
        } else if (motion == Motion.BOUNCE) {
            double wrapped = base / 2 + offset;
            position = (1 - Math.abs(2 * (wrapped - Math.floor(wrapped)) - 1)) * (colors.size() - 1);
        } else {
            position *= colors.size() - 1;
        }
        return interpolate(position);
    }

    int sample(double fraction) {
        return interpolate(Math.clamp(fraction, 0.0, 1.0) * (colors.size() - 1));
    }

    private int interpolate(double position) {
        int last = colors.size() - 1;
        if (!positions.isEmpty() && position < last) {
            double fraction = position / last;
            int upper = 1;
            while (upper < last && positions.get(upper) < fraction) upper++;
            double start = positions.get(upper - 1);
            position = upper - 1 + (fraction - start) / (positions.get(upper) - start);
        }
        int segment = Math.min((int) position, motion == Motion.FLOW ? colors.size() - 1 : colors.size() - 2);
        int from = colors.get(segment);
        int to = colors.get((segment + 1) % colors.size());
        double mix = position - segment;
        return channel(from >> 16, to >> 16, mix) << 16
                | channel(from >> 8, to >> 8, mix) << 8
                | channel(from, to, mix);
    }

    static synchronized TextColor marker(java.util.function.LongFunction<TextColor> glyph) {
        ChatColor expired;
        while ((expired = (ChatColor) EXPIRED.poll()) != null) CHAT_COLORS.remove(expired.rgb, expired);
        TextColor color = TextColor.fromRgb(nextMarker++);
        CHAT_COLORS.put(color.getValue(), new ChatColor(color, glyph));
        return color;
    }

    TextColor tint(int index, int length, long now, boolean chat) {
        return chat && motion != Motion.STATIC ? marker(t -> tint(index,length,t,false))
                : TextColor.fromRgb(colorAt(index, length, now));
    }

    static synchronized TextColor resolve(TextColor color, long now) {
        if (color == null) return null;
        ChatColor marker = CHAT_COLORS.get(color.getValue());
        return marker == null || marker.get() != color ? color : marker.glyph.apply(now);
    }

    private static int channel(int from, int to, double mix) {
        return (int) Math.round((from & 0xFF) * (1 - mix) + (to & 0xFF) * mix);
    }
}
