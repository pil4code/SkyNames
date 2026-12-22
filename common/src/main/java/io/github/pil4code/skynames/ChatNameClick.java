package io.github.pil4code.skynames;

import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;
import java.util.HashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

public final class ChatNameClick {
    public static List<FormattedCharSequence> lines(Component original, UnaryOperator<Component> styleChat,
            Function<Component, List<FormattedCharSequence>> wrap) {
        var insertions = new HashMap<String, String>();
        Component marked = PersonalStyle.markChatName(original, (name, style) -> {
            String marker = PREFIX + name + ":" + insertions.size();
            insertions.put(marker, style.getInsertion());
            return style.withInsertion(marker);
        });
        if (marked == original) {
            Component styled = styleChat.apply(original);
            var lines = wrap.apply(styled);
            return styled == original ? lines : lines.stream().map(PersonalStyle::animateChat).toList();
        }
        Component styled = styleChat.apply(marked);
        if (styled == marked) {
            // Even a style-only split can change how vanilla wraps legacy color resets.
            // Keep the actual chat lines intact and compute hit targets only on Alt+click.
            var visible = wrap.apply(original);
            class HitTest {
                List<FormattedCharSequence> targets;
                FormattedCharSequence line(int i) {
                    if (targets == null) targets = wrap.apply(marked);
                    return targets.size() == visible.size() ? targets.get(i) : visible.get(i);
                }
            }
            HitTest hit = new HitTest();
            return IntStream.range(0, visible.size()).<FormattedCharSequence>mapToObj(i ->
                    sink -> (picking ? hit.line(i) : visible.get(i)).accept(sink)).toList();
        }
        return wrap.apply(styled).stream().map(PersonalStyle::animateChat)
                .<FormattedCharSequence>map(line -> sink -> line.accept((index, style, point) -> {
                    String insertion = style.getInsertion();
                    if (!picking && insertions.containsKey(insertion)) style = style.withInsertion(insertions.get(insertion));
                    return sink.accept(index, style, point);
                })).toList();
    }

    public static final String PREFIX = "\0skynames:";
    public static boolean picking;

    private ChatNameClick() {}

    public static String name(String marker) {
        if (marker == null || !marker.startsWith(PREFIX)) {
            return null;
        }
        int end = marker.indexOf(':', PREFIX.length());
        if (end < 0) {
            return null;
        }
        String name = marker.substring(PREFIX.length(), end);
        return name.matches("[A-Za-z0-9_]{3,16}") ? name : null;
    }
}
