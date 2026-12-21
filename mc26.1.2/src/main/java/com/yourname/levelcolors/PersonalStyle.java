package com.yourname.levelcolors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.scores.Objective;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record PersonalStyle(String alias, String color, boolean chroma, boolean bold, boolean italic,
                            boolean underline, boolean strikethrough, LevelAppearance levelAppearance,
                            TextGradient nameGradient, Map<Integer, GlyphStyle> nameCharacters, DisplaySurfaces surfaces,
                            Lettering ignLook, Lettering levelLook, Map<DisplaySurfaces.Surface,PersonalStyle> variants) {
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
                nameGradient,nameCharacters,display,ignLook,levelLook,copies);
    }

    PersonalStyle variant(DisplaySurfaces.Surface surface) {
        return surface==null ? this : variants.getOrDefault(surface,this);
    }

    PersonalStyle variants(Map<DisplaySurfaces.Surface,PersonalStyle> map) {
        return new PersonalStyle(alias,color,chroma,bold,italic,underline,strikethrough,levelAppearance,
                nameGradient,nameCharacters,surfaces,ignLook,levelLook,map);
    }

    static TextColor liveTint(TextColor base,long now) {
        return base==CHAT_CHROMA ? TextColor.fromRgb(LevelColorUtil.chromaColor(now)) : TextGradient.resolve(base,now);
    }

    public static final PersonalStyle DEFAULT = new PersonalStyle("", "", false, false, false);
    private static final String DECORATION = "(?:§.|[^A-Za-z0-9_\\[\\]:])*";
    private static final Pattern PLAYER_LABEL = Pattern.compile(
            "^" + DECORATION + "(?:\\[[^\\[\\]:]+\\]" + DECORATION + ")*"
                    + "([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])");
    private static final Pattern LEVEL_PREFIX = Pattern.compile(
            "\\[(?:§.)*(\\d(?:(?:§.)*\\d){0,3})(?:§.)*\\]");
    private static final Pattern CHAT_CHANNEL = Pattern.compile(
            "^" + DECORATION + "(?:Party|Guild|Officer|Co-op)\\s*>\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern CHAT_SUFFIX = Pattern.compile(DECORATION
            + "(?:\\[[^\\[\\]:]+\\]" + DECORATION + ")*:");
    private static final TextColor CHAT_CHROMA = TextColor.fromRgb(0xFF2626);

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

    private static Matcher matchLabel(String raw, boolean chat) {
        Matcher label = PLAYER_LABEL.matcher(raw);
        if (chat) {
            Matcher channel = CHAT_CHANNEL.matcher(raw);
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
        ignLook=ignLook==null?Lettering.NONE:ignLook;
        levelLook=levelLook==null?Lettering.NONE:levelLook;
        variants=variants==null?Map.of():Map.copyOf(variants);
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
                levelAppearance, nameGradient, nameCharacters, display, ignLook, levelLook, variants);
    }

    TextEffects nameEffects() {
        return new TextEffects(bold, italic, underline, strikethrough);
    }

    PersonalStyle withGradient(boolean level, TextGradient gradient) {
        if (level) {
            var appearance = new LevelAppearance(true,
                    levelAppearance.replacement(), levelAppearance.color(), false, levelAppearance.effects(), gradient,
                    levelAppearance.characters());
            return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough, appearance,
                    nameGradient, nameCharacters, surfaces, ignLook, levelLook, variants);
        }
        return new PersonalStyle(alias, color, false, bold, italic, underline, strikethrough, levelAppearance,
                gradient, nameCharacters, surfaces, ignLook, levelLook, variants);
    }

    PersonalStyle withCharacterGradient(boolean level, int from, int to, TextGradient gradient) {
        if (level) {
            var appearance = new LevelAppearance(true, levelAppearance.replacement(), levelAppearance.color(),
                    levelAppearance.chroma(), levelAppearance.effects(), levelAppearance.gradient(),
                    GlyphStyle.gradient(levelAppearance.characters(), from, to, gradient));
            return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough,
                    appearance, nameGradient, nameCharacters, surfaces, ignLook, levelLook, variants);
        }
        return new PersonalStyle(alias, color, chroma, bold, italic, underline, strikethrough,
                levelAppearance, nameGradient, GlyphStyle.gradient(nameCharacters, from, to, gradient), surfaces, ignLook, levelLook, variants);
    }

    public static boolean isSkyBlock(Minecraft client) {
        ServerData server = client.getCurrentServer();
        if (server == null || client.level == null) {
            return false;
        }
        String host = server.ip.strip().toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
        if (!host.equals("hypixel.net") && !host.endsWith(".hypixel.net")) {
            return false;
        }
        return client.level.getScoreboard().getObjectives().stream().anyMatch(PersonalStyle::isSkyBlockObjective);
    }

    private static boolean isSkyBlockObjective(Objective objective) {
        String title = objective.getDisplayName().getString().replaceAll("§.", "");
        return title.toUpperCase(Locale.ROOT).contains("SKYBLOCK");
    }

    public Component styleLabel(Component original, String username, boolean chat, long now) {
        return styleLabel(original, username, chat, now, true);
    }

    Component styleLabel(Component original, String username, boolean chat, long now, boolean animate) {
        String raw = TextStyleUtil.renderedString(original);
        Matcher label = matchLabel(raw, chat);
        if (label == null || !label.group(1).equalsIgnoreCase(username)) {
            return original;
        }

        long phase = now;
        boolean animatedChat = chat && animate;
        Component result = applyName(original, label.start(1), label.end(1), phase, animatedChat);
        Matcher prefix = LEVEL_PREFIX.matcher(raw).region(0, label.start(1));
        if (prefix.find()) {
            String digits = prefix.group(1).replaceAll("§.", "");
            int level = Integer.parseInt(digits);
            if (levelAppearance.enabled()) {
                TextColor tint = levelAppearance.tint(phase, animatedChat ? CHAT_CHROMA : null);
                String replacement = levelAppearance.replacement();
                if (replacement.isEmpty() && tint == null && levelAppearance.effects().equals(TextEffects.NONE)
                        && levelAppearance.gradient() == null && levelLook.equals(Lettering.NONE)) {
                    return result;
                }
                String display = levelLook.convert(replacement.isEmpty() ? digits : replacement);
                if (levelLook.frame()!=0) {
                    result=TextStyleUtil.styleRange(result,prefix.end()-1,prefix.end(),levelLook.edge(1),s->s);
                }
                result = TextStyleUtil.styleRange(result, prefix.start(1), prefix.end(1), display,
                        style -> levelAppearance.effects().apply(tint == null ? style : style.withColor(tint)),
                        levelAppearance.gradient(), levelAppearance.characters(),
                        levelAppearance.characters().isEmpty() ? null : chromaTint(phase, animatedChat), phase, animatedChat, levelLook);
                return levelLook.frame()==0 ? result : TextStyleUtil.styleRange(result,prefix.start(),prefix.start()+1,levelLook.edge(0),s->s);
            }
            LevelColorUtil.Tier tier = LevelColorUtil.tierForLevel(level);
            if (tier != null) {
                String replacement = tier.displayText == null || tier.displayText.isEmpty() ? null : tier.displayText;
                if (replacement == null && !digits.equals(prefix.group(1))) {
                    replacement = digits;
                }
                TextColor tint = tier.gradient != null && tier.gradient.isValid()
                        ? tier.gradient.tint(tier.gradientOffset(level), tier.gradientLength(), phase, animatedChat)
                        : tier.chroma && animatedChat ? CHAT_CHROMA : TextColor.fromRgb(tier.colorAt(level, phase));
                result = TextStyleUtil.styleRange(result, prefix.start(1), prefix.end(1), replacement,
                        style -> style.withColor(tint));
            }
        }
        return result;
    }

    Component preview(String username, int level, long now) {
        if (level < 0) {
            String replacement = levelAppearance.enabled() ? levelAppearance.replacement() : "";
            TextColor color = levelAppearance.enabled() ? levelAppearance.tint(now, null) : null;
            var number = Component.literal(levelLook.convert(replacement.isEmpty() ? "?" : replacement));
            if (color != null) {
                number.withStyle(style -> style.withColor(color));
            }
            if (levelAppearance.enabled()) {
                number.withStyle(levelAppearance.effects()::apply);
            }
            Component name = applyName(Component.literal(username).withColor(0xF2F5FF), 0, username.length(), now);
            Component levelText = levelAppearance.enabled()
                    && (levelLook.motion()!=0 || levelAppearance.gradient() != null || !levelAppearance.characters().isEmpty())
                    ? TextStyleUtil.styleRange(number, 0, number.getString().length(), null,
                    java.util.function.UnaryOperator.identity(), levelAppearance.gradient(), levelAppearance.characters(),
                    levelAppearance.characters().isEmpty() ? null : chromaTint(now, false), now, false, levelLook) : number;
            Lettering frame=levelAppearance.enabled()?levelLook:Lettering.NONE;
            return Component.literal(frame.edge(0)).withColor(0xA5B3CC).append(levelText).append(frame.edge(1)+" ").append(name);
        }
        Component label = Component.literal("[" + level + "] ").withColor(0xA5B3CC)
                .append(Component.literal(username).withColor(0xF2F5FF));
        return styleLabel(label, username, false, now);
    }

    public boolean hasValidColor() {
        return color.isEmpty() || color.matches("[0-9a-fA-F]{6}");
    }

    public Component applyName(Component original, int start, int end, long now) {
        return applyName(original, start, end, now, false);
    }

    private Component applyName(Component original, int start, int end, long now, boolean chat) {
        return applyName(original, start, end, now, chat, alias.isEmpty() ? null : alias);
    }

    Component decorateAlertName(String value, long now) {
        return applyName(Component.literal(value), 0, value.length(), now, false, null);
    }

    private Component applyName(Component original, int start, int end, long now, boolean chat, String replacement) {
        TextEffects effects = nameEffects();
        if (alias.isEmpty() && color.isEmpty() && !chroma && effects.equals(TextEffects.NONE)
                && nameGradient == null && nameCharacters.isEmpty() && ignLook.equals(Lettering.NONE)) {
            return original;
        }
        if (ignLook.font()!=0) replacement=ignLook.convert(replacement==null?
                TextStyleUtil.renderedString(original).substring(start,end):replacement);
        TextColor tint = chroma ? chromaTint(now, chat)
                : !color.isEmpty() && hasValidColor() ? TextColor.fromRgb(Integer.parseInt(color, 16)) : null;
        return TextStyleUtil.styleRange(original, start, end, replacement, style -> {
            if (tint != null) {
                style = style.withColor(tint);
            }
            return effects.apply(style);
        }, nameGradient, nameCharacters, nameCharacters.isEmpty() ? null : chromaTint(now, chat), now, chat, ignLook);
    }
}
