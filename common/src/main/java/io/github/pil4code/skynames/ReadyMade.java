package io.github.pil4code.skynames;

import io.github.pil4code.skynames.TextGradient.Motion;
import io.github.pil4code.skynames.TextGradient.Speed;
import java.util.List;
import java.util.Map;

/** Complete looks to start from. They never change the nickname, only what is around it. */
record ReadyMade(String name, PersonalStyle look) {
    static final List<ReadyMade> ALL = List.of(
            make("Aurora", flow(0x59E0BB, 0x9480FF, 0x5EA8FF), Typeface.NORMAL, "{name}✦", 0, false, null),
            make("Ember", bounce(0xFFC950, 0xFF604F), Typeface.NORMAL, "", 0, true, 0x5A1400),
            make("Glacier", still(0xF1FBFF, 0x50ABFD), Typeface.ROUNDED, "❄{name}❄", 1, false, 0x0A2A4A),
            make("Royal", still(0xFFE9A3, 0xE2A31B), Typeface.GOTHIC, "♛{name}", 1, false, 0x3A1D00),
            make("Vampire", still(0xFF6A5C, 0xC4122F), Typeface.GOTHIC, "", 2, false, 0x240005),
            make("Neon", flow(0xFF3DF2, 0x3DF5FF), Typeface.FUTURISTIC, "", 0, false, 0x3A0A5E),
            make("Hacker", still(0x8DFF98, 0x2FD060), Typeface.TERMINAL, ">{name}_", 0, false, 0x003A10),
            make("Glitched", flow(0xFF4D6D, 0xFFFFFF, 0x4DE1FF), Typeface.GLITCH, "", 0, false, null),
            make("Bubblegum", still(0xFF9AD5, 0xFFD6EF, 0xB9A4FF), Typeface.COMIC, "{name}❤", 0, false, 0x6B1D4A),
            make("Love letter", still(0xFFB3C7, 0xFF5C8A), Typeface.CALLIGRAPHY, "{name}❤", 0, false, null),
            make("Moonlight", still(0xE8ECFF, 0x8C9BE0), Typeface.ELEGANT, "☽{name}", 1, false, 0x12173A),
            make("Wizard", bounce(0xC58BFF, 0x6A4DFF), Typeface.SCRIPT, "✦{name}✦", 0, false, null),
            make("Sunset", still(0xFF835E, 0xFFCD72, 0xA38BFF), Typeface.NORMAL, "", 0, true, null),
            make("Ocean", flow(0x1FA2FF, 0x12D8FA, 0xA6FFCB), Typeface.NORMAL, "", 0, true, 0x05263A),
            make("Forest", still(0xB7E36A, 0x3E9B4F), Typeface.ELEGANT, "{name}♣", 0, false, 0x0E2A12),
            make("Headline", still(0xFFFFFF, 0xD8DEE6), Typeface.POSTER, "", 0, false, null),
            make("Ancient", still(0xF3DFA2, 0xB68D40), Typeface.RUNES, "", 1, false, null),
            make("Upside world", flow(0x9DEBCF, 0x9B7BFF), Typeface.UPSIDE_DOWN, "", 0, false, null));

    private static TextGradient still(Integer... colors) { return new TextGradient(List.of(colors)); }
    private static TextGradient flow(Integer... colors) { return new TextGradient(List.of(colors), Motion.FLOW, Speed.NORMAL, false); }
    private static TextGradient bounce(Integer... colors) { return new TextGradient(List.of(colors), Motion.BOUNCE, Speed.NORMAL, false); }

    private static ReadyMade make(String name, TextGradient colors, Typeface face, String text, int motion, boolean bold, Integer shadow) {
        var effects = new TextEffects(bold, false, false, false);
        var lettering = Lettering.NONE.withTypeface(face).withMotion(motion).withShadow(shadow);
        // Level numbers stay in the normal font, where they are easiest to read.
        var number = new Look("", "", false, effects, colors, Map.of(), Lettering.NONE.withMotion(motion).withShadow(shadow));
        String bracket = String.format("%06X", colors.colors().getLast());
        return new ReadyMade(name, PersonalStyle.DEFAULT.withLook(Part.NAME, new Look(text, "", false, effects, colors, Map.of(), lettering))
                .withLook(Part.LEVEL, number).withLook(Part.BRACKETS, Look.PLAIN.painted(bracket, false, null)));
    }

    /** Trying one look after another must not pile up their symbols. The player's own symbols stay. */
    private static String withoutDecoration(String nickname) {
        for (ReadyMade made : ALL.stream().sorted(java.util.Comparator.comparingInt(made -> -made.look.look(Part.NAME).text().length())).toList()) {
            String text = made.look.look(Part.NAME).text();
            int at = text.indexOf(Part.NAME.token);
            if (at < 0) continue;
            String before = text.substring(0, at), after = text.substring(at + Part.NAME.token.length());
            if (nickname.length() > before.length() + after.length() && nickname.startsWith(before) && nickname.endsWith(after)) {
                return nickname.substring(before.length(), nickname.length() - after.length());
            }
        }
        return nickname;
    }

    /** Puts this look on someone while keeping their nickname, rank and places. */
    PersonalStyle applyTo(PersonalStyle current) {
        Look mine = look.look(Part.NAME);
        String nickname = withoutDecoration(current.alias());
        String text = nickname.isEmpty() || nickname.equals(Part.NAME.token) ? mine.text()
                : mine.text().isEmpty() ? nickname : mine.text().replace(Part.NAME.token, nickname);
        if (text.length() > 32) text = nickname;
        return current.withLook(Part.NAME, mine.withText(text)).withLook(Part.LEVEL, look.look(Part.LEVEL)).withLook(Part.BRACKETS, look.look(Part.BRACKETS));
    }
}
