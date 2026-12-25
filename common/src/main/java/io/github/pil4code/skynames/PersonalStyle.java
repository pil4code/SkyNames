package io.github.pil4code.skynames;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                            boolean underline, boolean strikethrough, LevelAppearance levelAppearance,
                            TextGradient nameGradient, Map<Integer, GlyphStyle> nameCharacters, DisplaySurfaces surfaces,
                            Lettering ignLook, Lettering levelLook, Map<DisplaySurfaces.Surface,PersonalStyle> variants, Extras extras) {
    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic, boolean underline,
                         boolean strikethrough, LevelAppearance level, TextGradient gradient, Map<Integer, GlyphStyle> chars,
                         DisplaySurfaces surfaces, Lettering ignLook, Lettering levelLook, Map<DisplaySurfaces.Surface, PersonalStyle> variants) {
        this(alias, color, chroma, bold, italic, underline, strikethrough, level, gradient, chars, surfaces, ignLook, levelLook, variants, null);
    }

    public PersonalStyle(String alias,String color,boolean chroma,boolean bold,boolean italic,boolean underline,
                         boolean strikethrough,LevelAppearance level,TextGradient gradient,Map<Integer,GlyphStyle> chars,DisplaySurfaces surfaces) {
        this(alias,color,chroma,bold,italic,underline,strikethrough,level,gradient,chars,surfaces,null,null,null);
    }

    PersonalStyle forMember(PersonalStyle old) {
        var copies=new java.util.EnumMap<DisplaySurfaces.Surface,PersonalStyle>(DisplaySurfaces.Surface.class);
        variants.forEach((surface,value)->copies.put(surface,value.forMember(old.variant(surface))));
        var display=new DisplaySurfaces(surfaces.tab()&&old.surfaces().tab(),surfaces.chat()&&old.surfaces().chat(),
                surfaces.overhead()&&old.surfaces().overhead());
        return new PersonalStyle(alias.isEmpty()?old.alias():alias,color,chroma,bold,italic,underline,strikethrough,levelAppearance,
                nameGradient,nameCharacters,display,ignLook,levelLook,copies,extras);
    }

    PersonalStyle variant(DisplaySurfaces.Surface surface) {
        return surface==null ? this : variants.getOrDefault(surface,this);
    }

    PersonalStyle variants(Map<DisplaySurfaces.Surface,PersonalStyle> map) {
        return new PersonalStyle(alias,color,chroma,bold,italic,underline,strikethrough,levelAppearance,
                nameGradient,nameCharacters,surfaces,ignLook,levelLook,map,extras);
    }

    static TextColor liveTint(TextColor base,long now) {
        return base==CHAT_CHROMA ? TextColor.fromRgb(LevelColorUtil.chromaColor(now)) : TextGradient.resolve(base,now);
    }

    public static final PersonalStyle DEFAULT = new PersonalStyle("", "", false, false, false);
    private static final String DECORATION = "(?:§.|[^A-Za-z0-9_\\[\\]:])*+";
    private static final Pattern PLAYER_LABEL = Pattern.compile(
            "^" + DECORATION + "(?:\\[[^\\[\\]:]+\\]" + DECORATION + ")*"
                    + "([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])");
    private static final Pattern LEVEL_PREFIX = Pattern.compile(
            "\\[(?:§.)*(\\d(?:(?:§.)*\\d){0,3})(?:§.)*\\]");
    private static final Pattern NOT_PLAYERS = Pattern.compile("(?:§.|\\s)*\\[(?:§.)*(?:NPC|BOSS|STATUE|CROWD)(?:§.)*\\]");
    private static final Pattern CHAT_CHANNEL = Pattern.compile(
            "^" + DECORATION + "(?:(?:Party|Guild|Officer|Co-op)(?:§.|\\s)*>|(?:From|To)(?:§.)*\\s)(?:§.|\\s)*", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_CHAT = Pattern.compile("^" + DECORATION + "(?:Party|Guild|Officer|Co-op)(?:§.|\\s)*>");
    private static final Pattern CHAT_SUFFIX = Pattern.compile(DECORATION
            + "(?:\\[[^\\[\\]:]+\\]" + DECORATION + ")*:");
    private static final Pattern RANK_TAG = Pattern.compile(
            "\\[(?:§.)*(?:VIP|MVP|YOUTUBE|ADMIN|GM|MOD|HELPER|OWNER|EVENTS|MOJANG|PIG|INNIT|MAYOR|MINISTER|ዞ)(?:(?:§.)*\\+){0,3}(?:§.)*\\]");
    private static final TextColor CHAT_CHROMA = TextColor.fromRgb(0xFF2626);

    /** The time another mod can put in front of a chat line, like "[12:34:56] ". */
    private static final Pattern TIME = Pattern.compile(
            "^(?:§.|\\s)*+[\\[(<]?(?:§.|\\s)*+\\d{1,2}:\\d{2}(?::\\d{2})?(?: ?[AaPp][Mm])?(?:§.)*+[\\])>]?(?:§.)*+\\s(?:§.|\\s)*+");

    /** Where the message itself starts. */
    static int afterTime(String raw) {
        Matcher time = TIME.matcher(raw);
        return time.lookingAt() ? time.end() : 0;
    }

    static String usernameInLabel(Component original, boolean chat) {
        Matcher label = matchLabel(TextStyleUtil.renderedString(original), chat);
        return label == null ? null : label.group(1);
    }

    public static Component markChatName(Component original, java.util.function.BiFunction<String, net.minecraft.network.chat.Style,
            net.minecraft.network.chat.Style> marker) {
        Matcher label = matchLabel(TextStyleUtil.renderedString(original), true);
        return label == null ? original : TextStyleUtil.styleRange(original, label.start(1), label.end(1),
                null, style -> marker.apply(label.group(1), style));
    }

    /** Whether a line is certainly about a player, and not something like "Profit: 5" that only looks the same. */
    static boolean namesPlayer(Component original, boolean chat) {
        String raw = TextStyleUtil.renderedString(original);
        Matcher label = matchLabel(raw, chat);
        if (label == null) return false;
        return LEVEL_PREFIX.matcher(raw).region(0, label.start(1)).find() || RANK_TAG.matcher(raw).region(0, label.start(1)).find()
                || chat && (PARTY_CHAT.matcher(raw).region(afterTime(raw), raw.length()).lookingAt() || privateMessage(original, raw));
    }

    /** Private messages are pink. "From stash: 5 items" and "To claim: click here" are not. */
    private static boolean privateMessage(Component original, String raw) {
        int start = afterTime(raw);
        String message = raw.substring(start);
        if (!message.replaceAll("§.", "").matches("(?s)(?:From|To) .*")) return false;
        var pink = TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.LIGHT_PURPLE);
        int word = start;
        while (raw.charAt(word) == '§') word += 2;
        if (raw.substring(0, word).endsWith("§d")) return true;
        // The color of the word itself, because the time in front can have its own.
        int[] left = {word};
        return original.visit((style, text) -> (left[0] -= text.length()) >= 0 ? java.util.Optional.empty()
                : java.util.Optional.of(pink.equals(style.getColor())), net.minecraft.network.chat.Style.EMPTY).orElse(false);
    }

    private static Matcher matchLabel(String raw, boolean chat) {
        // No real name line is this long, and matching one could take very long.
        if (raw.length() > 2000) return null;
        int start = chat ? afterTime(raw) : 0;
        if (chat && NOT_PLAYERS.matcher(raw).region(start, raw.length()).lookingAt()) return null;
        Matcher label = PLAYER_LABEL.matcher(raw).region(start, raw.length());
        if (chat) {
            Matcher channel = CHAT_CHANNEL.matcher(raw).region(start, raw.length());
            if (channel.find()) {
                label.region(channel.end(), raw.length());
            }
        }
        if (!label.find() || chat && !CHAT_SUFFIX.matcher(raw).region(label.end(), raw.length()).lookingAt()) {
            return null;
        }
        return label;
    }

    static int levelInLabel(Component original, String username) {
        return levelInLabel(original, username, false);
    }

    static int levelInLabel(Component original, String username, boolean chat) {
        String raw = TextStyleUtil.renderedString(original);
        Matcher label = matchLabel(raw, chat);
        if (label == null || !label.group(1).equalsIgnoreCase(username)) {
            return -1;
        }
        Matcher level = LEVEL_PREFIX.matcher(raw).region(0, label.start(1));
        return level.find() ? Integer.parseInt(level.group(1).replaceAll("§.", "")) : -1;
    }

    public static FormattedCharSequence animateChat(FormattedCharSequence line) {
        return sink -> {
            long now = System.currentTimeMillis();
            int rgb = LevelColorUtil.chromaColor(now);
            return line.accept((index, style, codePoint) -> {
                TextColor original = style.getColor();
                TextColor moving = TextGradient.resolve(original, now);
                return sink.accept(index, original == CHAT_CHROMA ? style.withColor(rgb)
                        : moving == original ? style : style.withColor(moving), codePoint);
            });
        };
    }

    static TextColor chromaTint(long now, boolean chat) {
        return chat ? CHAT_CHROMA : TextColor.fromRgb(LevelColorUtil.chromaColor(now));
    }

    public PersonalStyle {
        extras = extras == null ? Extras.NONE : extras;
        ignLook=ignLook==null?Lettering.NONE:ignLook;
        levelLook=levelLook==null?Lettering.NONE:levelLook;
        // Gson turns surfaces it does not know into a null key. Drop those instead of failing.
        variants=variants==null?Map.of():variants.entrySet().stream().filter(e->e.getKey()!=null && e.getValue()!=null)
                .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey,Map.Entry::getValue));
        String raw = alias == null ? "" : alias;
        alias = raw.strip();
        nameCharacters = GlyphStyle.forTrimmedText(nameCharacters, raw, alias);
        color = color == null ? "" : color.strip();
        levelAppearance = levelAppearance == null ? LevelAppearance.DEFAULT : levelAppearance;
        nameGradient = nameGradient == null || !nameGradient.isValid() ? null : nameGradient;
        surfaces = surfaces == null ? DisplaySurfaces.ALL : surfaces;
    }

    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic) {
        this(alias, color, chroma, bold, italic, LevelAppearance.DEFAULT);
    }

    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                         LevelAppearance levelAppearance) {
        this(alias, color, chroma, bold, italic, false, false, levelAppearance);
    }

    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                         boolean underline, boolean strikethrough, LevelAppearance levelAppearance) {
        this(alias, color, chroma, bold, italic, underline, strikethrough, levelAppearance, null);
    }

    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                         boolean underline, boolean strikethrough, LevelAppearance levelAppearance,
                         TextGradient nameGradient) {
        this(alias, color, chroma, bold, italic, underline, strikethrough, levelAppearance, nameGradient, Map.of());
    }

    public PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                         boolean underline, boolean strikethrough, LevelAppearance levelAppearance,
                         TextGradient nameGradient, Map<Integer, GlyphStyle> nameCharacters) {
        this(alias, color, chroma, bold, italic, underline, strikethrough, levelAppearance, nameGradient,
                nameCharacters, DisplaySurfaces.ALL);
    }

    PersonalStyle withSurfaces(DisplaySurfaces display) {
        return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough,
                levelAppearance, nameGradient, nameCharacters, display, ignLook, levelLook, variants, extras);
    }

    Look look(Part part) {
        return switch (part) {
            case NAME -> new Look(alias, color, chroma, nameEffects(), nameGradient, nameCharacters, ignLook);
            case LEVEL -> new Look(levelAppearance.replacement(), levelAppearance.color(), levelAppearance.chroma(),
                    levelAppearance.effects(), levelAppearance.gradient(), levelAppearance.characters(), levelLook);
            case RANK -> extras.rank();
            case BRACKETS -> extras.brackets();
        };
    }

    PersonalStyle withLook(Part part, Look look) {
        return switch (part) {
            case NAME -> new PersonalStyle(look.text(), look.color(), look.chroma(), look.effects().bold(), look.effects().italic(),
                    look.effects().underline(), look.effects().strikethrough(), levelAppearance, look.gradient(), look.glyphs(),
                    surfaces, look.lettering(), levelLook, variants, extras);
            // A plain look hands the level back to Hypixel and the Levels rules.
            case LEVEL -> new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough,
                    new LevelAppearance(!look.plain(), look.text(), look.color(), look.chroma(), look.effects(), look.gradient(), look.glyphs()),
                    nameGradient, nameCharacters, surfaces, ignLook, look.lettering(), variants, extras);
            case RANK -> withExtras(new Extras(look, extras.hideRank(), extras.brackets()));
            case BRACKETS -> withExtras(new Extras(extras.rank(), extras.hideRank(), look));
        };
    }

    /** An exact copy, because older presets can have level styling saved but switched off. */
    PersonalStyle withLevelOf(PersonalStyle other) {
        return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough, other.levelAppearance, nameGradient,
                nameCharacters, surfaces, ignLook, other.levelLook, variants, extras);
    }

    PersonalStyle withExtras(Extras next) {
        return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough, levelAppearance, nameGradient,
                nameCharacters, surfaces, ignLook, levelLook, variants, next);
    }

    String displayName(String realName) { return Look.expand(alias, realName); }

    TextEffects nameEffects() {
        return new TextEffects(bold, italic, underline, strikethrough);
    }

    PersonalStyle withGradient(boolean level, TextGradient gradient) {
        if (level) {
            var appearance = new LevelAppearance(true,
                    levelAppearance.replacement(), levelAppearance.color(), false, levelAppearance.effects(), gradient,
                    levelAppearance.characters());
            return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough, appearance,
                    nameGradient, nameCharacters, surfaces, ignLook, levelLook, variants, extras);
        }
        return new PersonalStyle(alias, color, false, bold, italic, underline, strikethrough, levelAppearance,
                gradient, nameCharacters, surfaces, ignLook, levelLook, variants, extras);
    }

    public static boolean isSkyBlock(Minecraft client) { return SkyBlock.active(client); }

    public Component styleLabel(Component original, String username, boolean chat, long now) {
        return styleLabel(original, username, chat, now, true);
    }

    Component styleLabel(Component original, String username, boolean chat, long now, boolean animate) {
        String raw = TextStyleUtil.renderedString(original);
        Matcher label = matchLabel(raw, chat);
        if (label == null || !label.group(1).equalsIgnoreCase(username)) {
            return original;
        }
        // Positions refer to the original text, so change it from the end to the start.
        boolean live = chat && animate;
        Component result = nameWithHover(original, label.group(1), label.start(1), label.end(1), now, live, chat);
        Matcher rank = RANK_TAG.matcher(raw).region(0, label.start(1));
        Matcher level = LEVEL_PREFIX.matcher(raw).region(0, label.start(1));
        boolean ranked = rank.find(), leveled = level.find();
        if (ranked && leveled && rank.start() < level.start()) {
            result = styleLevel(result, level, now, live);
            return styleRank(result, raw, rank, now, live);
        }
        if (ranked) result = styleRank(result, raw, rank, now, live);
        return leveled ? styleLevel(result, level, now, live) : result;
    }

    /** A name inside a sentence, with the rank in front of it if there is one. */
    Component styleMention(Component original, String raw, int start, int end, long now, boolean live) {
        Component result = nameWithHover(original, raw.substring(start, end), start, end, now, live, true);
        Matcher rank = RANK_TAG.matcher(raw).region(0, start);
        while (rank.find()) {
            if (raw.substring(rank.end(), start).replaceAll("§.", "").isBlank()) return styleRank(result, raw, rank, now, live);
        }
        return result;
    }

    private Component nameWithHover(Component original, String real, int start, int end, long now, boolean live, boolean hover) {
        String shown = displayName(real);
        // Symbols around the real name do not hide it, so there is nothing to explain.
        boolean same = shown.codePoints().filter(point -> !TextStyleUtil.isSymbol(point))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString().strip().equals(real);
        if (!hover || same) return applyName(original, start, end, now, live);
        return paint(original, start, end, shown, look(Part.NAME), now, live, style -> {
            var server = style.getHoverEvent();
            if (server != null && !(server instanceof net.minecraft.network.chat.HoverEvent.ShowText)) return style;
            var text = Component.literal("Real name: " + real);
            if (style.getHoverEvent() instanceof net.minecraft.network.chat.HoverEvent.ShowText old) text.append("\n").append(old.value());
            return style.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(text));
        });
    }

    private Component styleRank(Component original, String raw, Matcher rank, long now, boolean live) {
        if (extras.hideRank()) {
            int end = rank.end();
            while (end < raw.length() && raw.charAt(end) == ' ') end++;
            return TextStyleUtil.styleRange(original, rank.start(), end, "", style -> style);
        }
        Look look = extras.rank();
        if (look.plain()) return original;
        String shown = rank.group().replaceAll("§.", "");
        // Without a new color or text, keep the server's separate color for the plus signs.
        boolean keep = look.text().isEmpty() && look.paint() == Look.Paint.NONE && look.glyphs().isEmpty()
                && look.lettering().motion() == 0 && !look.lettering().rewrites();
        return paint(original, rank.start(), rank.end(), keep ? null : Look.expand(look.text(), shown), look, now, live, style -> style);
    }

    private Component styleLevel(Component original, Matcher level, long now, boolean live) {
        String digits = level.group(1).replaceAll("§.", "");
        Look look = look(Part.LEVEL);
        boolean own = levelAppearance.enabled() && !look.plain();
        Component result = bracket(original, level.end() - 1, 1, own, now, live);
        if (own) {
            result = paint(result, level.start(1), level.end(1), Look.expand(look.text(), digits), look, now, live, style -> style);
        } else if (!levelAppearance.enabled()) {
            result = levelRule(result, level, digits, now, live);
        }
        return bracket(result, level.start(), 0, own, now, live);
    }

    private Component bracket(Component original, int at, int side, boolean own, long now, boolean live) {
        Look look = extras.brackets();
        boolean shape = own && levelLook.frame() != 0;
        if (!shape && look.plain()) return original;
        TextColor tint = look.gradient() != null ? look.gradient().tint(side, 2, now, live)
                : look.chroma() ? chromaTint(now, live) : look.color().isEmpty() ? null : TextColor.fromRgb(Integer.parseInt(look.color(), 16));
        return TextStyleUtil.styleRange(original, at, at + 1, shape ? levelLook.edge(side) : null, style -> tint == null ? style : style.withColor(tint));
    }

    private static Component levelRule(Component original, Matcher level, String digits, long now, boolean live) {
        int value = Integer.parseInt(digits);
        LevelColorUtil.Tier tier = LevelColorUtil.tierForLevel(value);
        if (tier == null) return original;
        String text = tier.displayText == null || tier.displayText.isBlank() ? digits.equals(level.group(1)) ? null : digits
                : Look.expand(tier.displayText, digits);
        TextColor tint = tier.gradient != null && tier.gradient.isValid()
                ? tier.gradient.tint(tier.gradientOffset(value), tier.gradientLength(), now, live)
                : tier.chroma && live ? CHAT_CHROMA : TextColor.fromRgb(tier.colorAt(value, now));
        return TextStyleUtil.styleRange(original, level.start(1), level.end(1), text, style -> style.withColor(tint));
    }

    /** The look on its own, for lists and menus. An unknown level is left out. */
    Component preview(String username, int level, long now) {
        var name = Component.literal(username).withColor(0xF2F5FF);
        if (level >= 0) {
            return styleLabel(Component.literal("[" + level + "] ").withColor(0xA5B3CC).append(name), username, false, now);
        }
        String text = levelAppearance.enabled() ? levelAppearance.replacement() : "";
        if (text.isEmpty() || Look.hasToken(text)) return applyName(name, 0, username.length(), now);
        return styleLabel(Component.literal("[0] ").withColor(0xA5B3CC).append(name), username, false, now);
    }

    public boolean hasValidColor() {
        return color.isEmpty() || color.matches("[0-9a-fA-F]{6}");
    }

    public Component applyName(Component original, int start, int end, long now) {
        return applyName(original, start, end, now, false);
    }

    private Component applyName(Component original, int start, int end, long now, boolean chat) {
        return applyName(original, start, end, now, chat, alias.isEmpty() ? null
                : displayName(TextStyleUtil.renderedString(original).substring(start, end)));
    }

    Component decorateAlertName(String value, long now) {
        return applyName(Component.literal(value), 0, value.length(), now, false, null);
    }

    private Component applyName(Component original, int start, int end, long now, boolean chat, String replacement) {
        Look look = look(Part.NAME);
        return look.plain() ? original : paint(original, start, end, replacement, look, now, chat, style -> style);
    }

    private static Component paint(Component original, int start, int end, String text, Look look, long now, boolean live,
                                   java.util.function.UnaryOperator<net.minecraft.network.chat.Style> extra) {
        if (look.lettering().rewrites()) {
            text = look.lettering().convert(text == null ? TextStyleUtil.renderedString(original).substring(start, end) : text);
            if (look.lettering().typeface().backwards()) {
                look = look.withGlyphs(GlyphStyle.reversed(look.glyphs(), text.codePointCount(0, text.length())));
            }
        }
        return TextStyleUtil.paint(original, start, end, text, look, now, live, extra);
    }
}
