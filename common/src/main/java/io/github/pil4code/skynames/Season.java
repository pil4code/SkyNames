package io.github.pil4code.skynames;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A look for everyone at once, only offered at its time of year. It is put on while drawing, so saved looks never change. */
enum Season {
    /** Every letter is a light that changes between two colors, next to one that does the opposite. */
    CHRISTMAS("Christmas", "January 6") {
        @Override boolean includes(LocalDate day) {
            return day.getMonthValue() == 12 || day.getMonthValue() == 1 && day.getDayOfMonth() <= 6;
        }
    };

    private static final int RED = 0xFF4B4B, GREEN = 0x3FE060, SNOW = 0xFFFFFF, GOLD = 0xFFD84A;
    private static final String[] SYMBOLS = {"❄", "★", "♪"};
    private static final int LETTERS = GlyphStyle.MOST_LETTERS;
    /** Names start blinking at different moments, so a full lobby never flashes all at once. */
    static final int PHASES = 8;

    private record Colors(int one, int other, int between, Map<Integer, GlyphStyle> rank, TextGradient level, Look brackets, int[] symbols) {
        static Colors of(int one, int other, int between, int rankOne, int rankOther, List<Integer> level, List<Integer> brackets, int... symbols) {
            return new Colors(one, other, between, still(rankOne, rankOther), new TextGradient(level),
                    Look.PLAIN.painted("", false, new TextGradient(brackets)), symbols);
        }
    }

    /** How the Christmas look is colored. */
    enum Design {
        LIGHTS("Lights", Colors.of(RED, GREEN, 0xFFE7B0, RED, SNOW, List.of(0xFFF0B0, 0xFFC83D), List.of(RED, GREEN), 0xBFEFFF, GOLD, SNOW), null),
        CANDY_CANE("Candy cane", Colors.of(RED, SNOW, 0xFFB4B4, RED, SNOW, List.of(0xB8FFC8, GREEN), List.of(RED, SNOW), GREEN, GREEN, GREEN), null),
        ICE("Icy blue", Colors.of(0x52BEFF, 0xE6F9FF, 0xA6E0FF, 0x9ADBFF, SNOW, List.of(SNOW, 0x86D2FF), List.of(0x52BEFF, 0xCFF2FF), SNOW, SNOW, SNOW),
                Colors.of(0xD4F1FF, SNOW, 0xEAF8FF, 0xD4F1FF, SNOW, List.of(SNOW, 0xD4F1FF), List.of(0xD4F1FF, SNOW), SNOW, SNOW, SNOW));

        final String label;
        private final Colors colors, overhead;

        /** Nametags are seen against the sky, so they can have colors of their own. */
        Design(String label, Colors colors, Colors overhead) {
            this.label = label;
            this.colors = colors;
            this.overhead = overhead == null ? colors : overhead;
        }
    }

    /** How fast the letters change color. */
    enum Blink {
        OFF("Off", null), SLOW("Slow", TextGradient.Speed.SLOW), NORMAL("Normal", TextGradient.Speed.NORMAL), FAST("Fast", TextGradient.Speed.FAST);

        final String label;
        private final TextGradient.Speed speed;

        Blink(String label, TextGradient.Speed speed) {
            this.label = label;
            this.speed = speed;
        }
    }

    private static Map<Integer, GlyphStyle> still(int one, int other) {
        var letters = new HashMap<Integer, GlyphStyle>();
        for (int at = 0; at < LETTERS; at++) letters.put(at, GlyphStyle.NONE.withColor(at % 2 == 0 ? one : other));
        return Map.copyOf(letters);
    }

    private record Bulbs(Design design, Blink blink, int phase, boolean overhead) {
        Colors colors() { return overhead ? design.overhead : design.colors; }
        Map<Integer, GlyphStyle> letters() {
            Colors design = colors();
            if (blink == Blink.OFF) return still(design.one, design.other);
            // Changes through a color in between, because blending red into green directly gives brown. Both halves take equally long.
            var bulb = new TextGradient(List.of(design.one, design.one, design.between, design.other, design.other, design.between),
                    TextGradient.Motion.FLOW, blink.speed, false, List.of(0.0, 0.36, 0.4, 0.6, 0.96, 1.0));
            var letters = new HashMap<Integer, GlyphStyle>();
            // Place n of 21 is n/24 of a round ahead. Twelve places further shows the other color,
            // and the first 8 places all start in a plain color, which is what names that may not move keep.
            for (int at = 0; at < LETTERS; at++) {
                letters.put(at, new GlyphStyle(null, null, null, null, null, false, new TextGradient.Glyph(bulb, phase + at % 2 * 12, 21)));
            }
            return Map.copyOf(letters);
        }
    }
    private static final Map<Bulbs, Map<Integer, GlyphStyle>> LIGHTS = new ConcurrentHashMap<>();

    private record Stranger(Bulbs bulbs, int symbol, int length, String level) {}
    private static final Map<Stranger, PersonalStyle> STRANGERS = new ConcurrentHashMap<>();

    private static Bulbs bulbs(int phase, boolean overhead) { return new Bulbs(LevelColorsConfig.christmasDesign(), LevelColorsConfig.christmasBlink(), phase, overhead); }
    private static Map<Integer, GlyphStyle> letters(Bulbs bulbs) { return LIGHTS.computeIfAbsent(bulbs, Bulbs::letters); }

    final String label, lastDay;

    Season(String label, String lastDay) {
        this.label = label;
        this.lastDay = lastDay;
    }

    abstract boolean includes(LocalDate day);

    /** The season on this day, or null. */
    static Season on(LocalDate day) {
        for (Season season : values()) if (season.includes(day)) return season;
        return null;
    }

    static Season now() { return on(LocalDate.now()); }

    /** The season everyone is dressed for, or null if it is switched off or over. */
    static Season worn() { return LevelColorsConfig.seasonalLook() ? now() : null; }

    /** Colors for an alert, which writes the name itself. */
    static PersonalStyle forAlert(PersonalStyle style) {
        return worn() == null ? style : style.withLook(Part.NAME, lit(style.look(Part.NAME), letters(bulbs(0, false))));
    }

    /**
     * This look with the season's colors. Nicknames, fonts, replaced levels and hidden ranks stay.
     * The level is only used to keep the text of the Levels page. Pass -1 if it is unknown.
     */
    PersonalStyle dress(PersonalStyle style, String realName, int level) { return dress(style, realName, level, false); }

    PersonalStyle dress(PersonalStyle style, String realName, int level, boolean overhead) {
        int hash = realName.toLowerCase(Locale.ROOT).hashCode(), symbol = Math.floorMod(hash, SYMBOLS.length);
        Bulbs bulbs = bulbs(Math.floorMod(hash ^ hash >>> 9, PHASES), overhead);
        String shown = style.displayName(realName);
        int length = shown.codePointCount(0, shown.length());
        LevelColorUtil.Tier rule = level < 0 || style.levelAppearance().enabled() ? null : LevelColorUtil.tierForLevel(level);
        String text = rule == null || rule.displayText == null || rule.displayText.isBlank() ? "" : rule.displayText;
        if (style != PersonalStyle.DEFAULT) return dress(style, bulbs, symbol, length, text);
        // Nearly everyone in a lobby has no look of their own, and this runs for each of them in every frame.
        return STRANGERS.computeIfAbsent(new Stranger(bulbs, symbol, length, text), key -> dress(style, bulbs, symbol, length, text));
    }

    private static PersonalStyle dress(PersonalStyle style, Bulbs bulbs, int symbol, int length, String ruleText) {
        Look name = style.look(Part.NAME), level = style.look(Part.LEVEL);
        Colors design = bulbs.colors();
        var all = letters(bulbs);
        var lights = new HashMap<Integer, GlyphStyle>();
        for (int at = 1; at <= length && at < LETTERS; at++) lights.put(at, all.get(at));
        lights.put(0, GlyphStyle.NONE.withColor(design.symbols[symbol]));
        lights.put(length + 1, GlyphStyle.NONE.withColor(design.symbols[symbol]));
        String nickname = name.text().isEmpty() ? Part.NAME.token : name.text();
        // A level that is switched off can still have an old look saved. That one must stay off.
        Look number = style.levelAppearance().enabled() ? level : Look.PLAIN.withText(ruleText);
        return style.withLook(Part.NAME, lit(name.withText(SYMBOLS[symbol] + nickname + SYMBOLS[symbol]), lights))
                .withLook(Part.LEVEL, lit(number, Map.of()).painted("", false, design.level))
                .withLook(Part.RANK, lit(style.look(Part.RANK), design.rank))
                .withLook(Part.BRACKETS, design.brackets);
    }

    private static Look lit(Look look, Map<Integer, GlyphStyle> colors) {
        return new Look(look.text(), "", false, look.effects(), null, colors, look.lettering().withMotion(0).withShadow(null));
    }
}
