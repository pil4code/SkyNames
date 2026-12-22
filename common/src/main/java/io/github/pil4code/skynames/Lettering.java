package io.github.pil4code.skynames;

/**
 * Font, movement, bracket shape and shadow.
 * {@code font} holds the letter swaps from before real fonts: 1 is small caps, 2 is wide, 3 became the upside-down font.
 */
record Lettering(int font, int motion, int frame, String face, Integer shadow) {
    static final String[] MOTIONS = {"Still", "Shine", "Pulse", "Wave"};
    static final String[] FRAMES = {"[]", "【】", "〈〉", "()", "{}", "✦✦", "♡♡", ""};
    static final Lettering NONE = new Lettering(0, 0, 0);
    private static final String PLAIN = "abcdefghijklmnopqrstuvwxyz", SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘQʀꜱᴛᴜᴠᴡxʏᴢ";

    Lettering(int font, int motion, int frame) { this(font, motion, frame, null, null); }

    Lettering {
        if (font == 3) face = Typeface.UPSIDE_DOWN.id;
        Typeface known = Typeface.byId(face);
        face = known == null ? null : known.id;
        // Older versions only know number 3, so keep writing it.
        font = known == Typeface.UPSIDE_DOWN ? 3 : face != null || font < 0 || font > 2 ? 0 : font;
        motion = Math.floorMod(motion, MOTIONS.length);
        frame = Math.floorMod(frame, FRAMES.length);
        shadow = shadow == null ? null : shadow & 0xFFFFFF;
    }

    Typeface typeface() {
        Typeface named = Typeface.byId(face);
        return named != null ? named : font == 1 ? Typeface.SMALL_CAPS : font == 2 ? Typeface.WIDE : Typeface.NORMAL;
    }
    Lettering withTypeface(Typeface next) {
        return new Lettering(next == Typeface.SMALL_CAPS ? 1 : next == Typeface.WIDE ? 2 : 0, motion, frame, next.id, shadow);
    }
    Lettering withMotion(int next) { return new Lettering(font, next, frame, face, shadow); }
    Lettering withFrame(int next) { return new Lettering(font, motion, next, face, shadow); }
    Lettering withShadow(Integer next) { return new Lettering(font, motion, frame, face, next); }

    /** Whether the letters themselves change, not just how they are drawn. */
    boolean rewrites() { return font != 0 || typeface().backwards(); }

    String convert(String raw) {
        if (!rewrites()) return raw;
        if (typeface().backwards()) return new StringBuilder(raw).reverse().toString();
        StringBuilder out = new StringBuilder();
        raw.codePoints().forEach(point -> {
            int letter = PLAIN.indexOf(Character.toLowerCase(point));
            out.appendCodePoint(font == 2 ? point >= 33 && point <= 126 ? point + 65248 : point : letter < 0 ? point : SMALL.charAt(letter));
        });
        return out.toString();
    }

    String edge(int side) { return FRAMES[frame].isEmpty() ? "" : FRAMES[frame].substring(side, side + 1); }

    int animate(int rgb, int index, long now) {
        double phase = Math.floorMod(now, 2400) / 2400.0;
        double wave = 0.5 + 0.5 * Math.cos(2 * Math.PI * (phase - index * 0.105));
        double amount = motion == 1 ? Math.pow(wave, 8) : motion == 2 ? 0.32 * (1 - Math.cos(phase * 2 * Math.PI)) : 0.6 * wave;
        int sum = (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255);
        int target = motion == 1 ? sum > 690 ? 0x85bcff : 0xffffff : sum < 110 ? 0xeeeeff : 0;
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            result |= (int) Math.round((rgb >> shift & 255) * (1 - amount) + (target >> shift & 255) * amount) << shift;
        }
        return result;
    }
}
