package com.yourname.levelcolors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import java.util.Optional;
import net.minecraft.sounds.SoundEvents;
import java.util.ArrayDeque;
import java.util.regex.Pattern;

public final class AlertDisplay {
    private static final Pattern TOKEN = Pattern.compile("\\{(name|alias)\\}");
    private static final ArrayDeque<Notice> pending = new ArrayDeque<>();
    private static long expires = Long.MIN_VALUE;
    private record Notice(Component text, AlertOptions options) {}
    private static Notice active;

    private AlertDisplay() {}

    static Component message(ArrivalPreference preference, String name, PersonalStyle style, AlertOptions options) {
        return message(preference, name, style, options, System.currentTimeMillis(), false);
    }

    static Component animatedMessage(ArrivalPreference preference, String name, PersonalStyle style, AlertOptions options) {
        boolean animate = LevelColorsConfig.globalStyling().chroma().animates(false, true);
        return message(preference, name, style, options, animate ? ScreenshotMode.styleTime(System.currentTimeMillis()) : 0,
                animate && !ScreenshotMode.active());
    }

    private static Component message(ArrivalPreference preference, String name, PersonalStyle style,
                                     AlertOptions options, long now, boolean animated) {
        var result = Component.empty();
        String alias = style.alias().isBlank() ? name : style.alias();
        if (preference.message().isEmpty() && preference.design().equals(ArrivalDesign.DEFAULT)) preference = options.messageStyle();
        String template = preference.template();
        var design = preference.design();
        var matcher = TOKEN.matcher(template);
        int length = template.codePointCount(0, template.length());
        boolean token = matcher.find();
        int index = 0;
        for (int offset = 0; offset < template.length();) {
            if (token && offset == matcher.start()) {
                String value = matcher.group(1).equals("alias") ? alias : name;
                Component label = options.styledNames() ? style.decorateAlertName(value, now) : Component.literal(value);
                int end = index + template.codePointCount(offset, matcher.end());
                int glyph = index;
                while (glyph + 1 < end && !design.glyphs().containsKey(glyph)) glyph++;
                int tokenStyle = design.glyphs().containsKey(glyph) ? glyph : index;
                label.visit((FormattedText.StyledContentConsumer<Void>) (base, text) -> {
                    result.append(Component.literal(text).setStyle(design.apply(base, tokenStyle, length, now, animated)));
                    return Optional.empty();
                }, Style.EMPTY);
                offset = matcher.end();
                index = end;
                token = matcher.find();
            } else {
                int next = offset + Character.charCount(template.codePointAt(offset));
                result.append(Component.literal(template.substring(offset, next))
                        .setStyle(design.apply(Style.EMPTY, index++, length, now, animated)));
                offset = next;
            }
        }
        return result;
    }

    static void overlay(Component message, AlertOptions options) {
        if (pending.size() >= 8) pending.removeFirst();
        pending.addLast(new Notice(message, options));
    }

    static void clear() {
        pending.clear();
        active = null;
        expires = Long.MIN_VALUE;
    }

    static void playSound(Minecraft client, AlertOptions options) {
        if (options.sound() == AlertOptions.Sound.CHIME && options.volume() > 0
                && (!options.quietUnfocused() || client.isWindowActive())) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f,
                    options.volume() / 100f));
        }
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        long now = System.nanoTime();
        if (now >= expires) {
            active = pending.pollFirst();
            expires = active == null ? Long.MIN_VALUE : now + active.options().duration() * 1_000_000_000L;
        }
        if (active == null) return;
        var font = Minecraft.getInstance().font;
        int limit = Math.max(24, Math.min(260, graphics.guiWidth() - 24));
        var lines = font.split(active.text(), limit);
        int width = lines.stream().mapToInt(font::width).max().orElse(1) + 12;
        int height = lines.size() * 10 + 10;
        boolean card = active.options().placement() == AlertOptions.Placement.TOP_RIGHT;
        int x = card ? graphics.guiWidth() - width - 8 : (graphics.guiWidth() - width) / 2;
        int y = card ? 8 : Math.max(4, graphics.guiHeight() - 61 - height);
        graphics.fill(x, y, x + width, y + height, card ? 0xEE111B25 : 0xB0000000);
        if (card) graphics.fill(x, y, x + 2, y + height, 0xFF9DEBCF);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, PersonalStyle.animateChat(lines.get(i)), x + 6, y + 5 + 10 * i, 0xFFFFFFFF, true);
        }
    }
}
