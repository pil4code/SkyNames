package io.github.pil4code.skynames;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;

import java.util.Optional;
import java.util.List;

public class StyleChecks {
    public static void main(String[] args) throws Exception {

        for (String raw : List.of("§b[MVP§c+§b] Other: hi", "§6[MVP++] §lOther: §rhello", "§a[VIP] Other§7: hi", "Guild > §dOther: hey")) {
            Component line = Component.literal(raw);
            Component marked = PersonalStyle.markChatName(line, (name, run) -> run.withInsertion(name));
            check(marked != line && colors(line.getVisualOrderText()).equals(colors(marked.getVisualOrderText())),
                    "Chat picker changed rank or message color for " + raw);
        }

        var digit = new LevelAppearance(true, "120", "", false, TextEffects.NONE, null,
                java.util.Map.of(1, new GlyphStyle(0x123456, null, null, null, null)));
        var digitsOnly = new PersonalStyle("", "", false, false, false, digit);
        var ranked = Component.literal("§b[120] [MVP+] Other");
        var before = colors(ranked.getVisualOrderText());
        var expected = new ArrayList<>(before);
        expected.set(2, 0x123456);
        check(colors(digitsOnly.styleLabel(ranked, "Other", false, 0).getVisualOrderText()).equals(expected),
                "Digit-only style preserves surrounding rank on Tab and overhead");
        check(PersonalStyle.DEFAULT.styleLabel(ranked, "Other", false, 0) == ranked, "Untouched rank identity");
        Component original = Component.literal("[2").withColor(0x111111)
                .append(Component.literal("85]").withColor(0x222222))
                .append(Component.literal(" [MVP+] Player: hello").withColor(0x333333));
        PersonalStyle style = new PersonalStyle("Alias", "AA22FF", false, true, true);
        Component renamed = style.applyName(original, 13, 19, 0);
        Component styled = TextStyleUtil.styleRange(renamed, 1, 4, "STAR", run -> run.withColor(0x123456));
        check(styled.getString().equals("[STAR] [MVP+] Alias: hello"), styled.getString());
        styled.visit((FormattedText.StyledContentConsumer<Void>) (format, run) -> {
            if (run.equals("Alias")) {
                check(format.getColor().getValue() == 0xAA22FF, "Alias color");
                check(format.isBold() && format.isItalic(), "Alias emphasis");
            }
            if (run.equals(": hello")) {
                check(format.getColor().getValue() == 0x333333, "Message color preserved");
            }
            return Optional.empty();
        }, Style.EMPTY);
        check(LevelColorUtil.chromaColor(0) != LevelColorUtil.chromaColor(1000), "Chroma advances");
        check(!new PersonalStyle("", "ABC", false, false, false).hasValidColor(), "Invalid hex");
        LevelColorUtil.Tier tier = new LevelColorUtil.Tier(1, 400, 0x123456, true);
        tier.displayText = "STAR";
        LevelColorUtil.setTiers(List.of(tier));
        Component chat = Component.literal("✦ [285] [MVP+] Player ♲: hi, Player");
        check(style.styleLabel(chat, "Player", true, 0).getString().equals("✦ [STAR] [MVP+] Alias ♲: hi, Player"),
                "Styles only the chat header");
        check(style.styleLabel(chat, "SomeoneElse", true, 0) == chat, "Leaves other players alone");
        Component tab = Component.literal("[285] Player ♲");
        check(style.styleLabel(tab, "Player", false, 0).getString().equals("[STAR] Alias ♲"), "Styles the tab row");
        Component objectChat = Component.literal("[285] ☘ ♲ [MVP+] ")
                .append(Component.object(new AtlasSprite(Identifier.parse("minecraft:blocks"), Identifier.parse("minecraft:stone")),
                        Component.literal("Long fallback")))
                .append(Component.literal("Player: hi"));
        PersonalStyle rainbow = new PersonalStyle("Alias", "", true, false, false);
        Component styledObjectChat = rainbow.styleLabel(objectChat, "Player", true, 0);
        check(TextStyleUtil.renderedString(styledObjectChat).equals("[STAR] ☘ ♲ [MVP+] \uFFFCAlias: hi"), "Object offsets");
        FormattedCharSequence animated = PersonalStyle.animateChat(styledObjectChat.getVisualOrderText());
        List<Integer> first = colors(animated);
        Thread.sleep(130);
        List<Integer> second = colors(animated);
        check(!first.get(1).equals(second.get(1)), "Chat level chroma advances");
        check(!first.get(19).equals(second.get(19)), "Chat IGN chroma advances");
        check(first.getLast().equals(second.getLast()), "Chat message body is stable");
        Component overhead = Component.literal("✦ [§d339§r] Player");
        check(style.styleLabel(overhead, "Player", false, 0).getString().equals("✦ [§dSTAR§r] Alias"),
                "Overhead tag replaces the server level in place");
        Component compactTab = Component.literal("[MVP+] [§d3§b39§r] Player ♲");
        check(style.styleLabel(compactTab, "Player", false, 0).getString().equals("[MVP+] [§dSTAR§r] Alias ♲"),
                "Compact tab parses a formatted level after another prefix");
        check(style.styleLabel(Component.literal("Player"), "Player", false, 0).getString().equals("Alias"),
                "A level-free world tag stays level-free");
        PersonalStyle direct = new PersonalStyle("Alias", "", false, false, false,
                new LevelAppearance(true, "MAX", "AA22FF", false));
        check(direct.styleLabel(tab, "Player", false, 0).getString().equals("[MAX] Alias ♲"),
                "Profile override beats matching level range");
        check(direct.styleLabel(Component.literal("[900] Player"), "Player", false, 0).getString().equals("[MAX] Alias"),
                "Profile override works outside every range");
        java.util.UUID id = java.util.UUID.fromString("8c4c8a35-d595-4166-82a6-f538fd53b7eb");
        check(id.toString().equals(PlayerOverrides.key("8C4C8A35D595416682A6F538FD53B7EB")), "Compact UUID normalizes");
        check("player".equals(PlayerOverrides.key("Player")), "IGN normalizes without loose matching");
        check(PlayerOverrides.key("Player Two") == null, "Rejects invalid IGN");
        var find = PlayerOverrides.class.getDeclaredMethod("find", java.util.Map.class, String.class, java.util.UUID.class);
        find.setAccessible(true);
        var overrides = java.util.Map.of("player", style, id.toString(), direct);
        check(find.invoke(null, overrides, "Player", id) == direct, "UUID override takes priority");
        check(find.invoke(null, overrides, "Player", null) == style, "IGN override matches exact name");
        check(find.invoke(null, overrides, "PlayerTwo", null) == null, "Other players are untouched");
        check(style.styleLabel(tab, "Player", false, 0L).getString().equals("[STAR] Alias ♲"),
                "Alias-only profiles inherit level ranges");
        check(direct.styleLabel(tab, "Player", false, 0L).getString().equals("[MAX] Alias ♲"),
                "Direct level override applies to other players");
        Component party = Component.literal("Party > [285] [MVP+] Player: mention Player");
        check(direct.styleLabel(party, "Player", true, 0L).getString()
                .equals("Party > [MAX] [MVP+] Alias: mention Player"), "Styles third-party chat header only");
        Component system = Component.literal("Your friend Player joined.");
        check(direct.styleLabel(system, "Player", true, 0L) == system, "Does not style sender mentions in system text");
        Component remoteTag = Component.literal("✦ [§d285§r] Player");
        check(direct.styleLabel(remoteTag, "Player", false, 0L).getString()
                .equals("✦ [§dMAX§r] Alias"), "Styles an existing remote level and overhead IGN");
        var preview = PersonalStyle.class.getDeclaredMethod("preview", String.class, int.class, long.class);
        preview.setAccessible(true);
        check(((Component) preview.invoke(style, "Player", -1, 0L)).getString().equals("Alias"),
                "An unknown level has no fake numeric sample");
        check(((Component) preview.invoke(direct, "Player", -1, 0L)).getString().equals("[MAX] Alias"),
                "Direct replacement remains previewable for offline profiles");
        LevelColorUtil.Tier black = new LevelColorUtil.Tier(100, 200, 0, false);
        black.displayText = "MID";
        LevelColorUtil.setTiers(List.of(black));
        var globalRender = PlayerOverrides.class.getDeclaredMethod("stylePlayer", Component.class, java.util.Map.class,
                String.class, java.util.UUID.class, DisplaySurfaces.Surface.class, long.class);
        globalRender.setAccessible(true);
        for (int level : new int[]{100, 200}) {
            Component originalRange = Component.literal("[" + level + "] RandomUser");
            Component ranged = (Component) globalRender.invoke(null, originalRange, java.util.Map.of(),
                    "RandomUser", null, DisplaySurfaces.Surface.TAB, 0L);
            check(ranged.getString().equals("[MID] RandomUser"), "Range includes boundary " + level);
            check(colors(ranged.getVisualOrderText()).get(1) == 0, "Black is a valid level tint");
        }
        Component outside = Component.literal("[201] RandomUser");
        check(globalRender.invoke(null, outside, java.util.Map.of(), "RandomUser", null, DisplaySurfaces.Surface.TAB, 0L) == outside,
                "A level outside the range is unchanged");
        Component globalChat = Component.literal("Guild > [150] RandomUser: hi");
        check(((Component) globalRender.invoke(null, globalChat, java.util.Map.of(),
                "RandomUser", null, DisplaySurfaces.Surface.CHAT, 0L)).getString().equals("Guild > [MID] RandomUser: hi"),
                "An unconfigured chat sender gets the global range");
        Component directRow = Component.literal("[150] RandomUser");
        check(((Component) globalRender.invoke(null, directRow, java.util.Map.of("randomuser", direct),
                "RandomUser", null, DisplaySurfaces.Surface.TAB, 0L)).getString().equals("[MAX] Alias"),
                "A direct override takes priority over the global range");
        PersonalStyle tabOnly = new PersonalStyle("Alias", "", false, false, false, false, false,
                new LevelAppearance(true, "MAX", "", false), null, java.util.Map.of(),
                new DisplaySurfaces(true, false, false));
        var only = java.util.Map.of("randomuser", tabOnly);
        check(globalRender.invoke(null, globalChat, only, "RandomUser", null, DisplaySurfaces.Surface.CHAT, 0L) == globalChat,
                "Chat exclusion also suppresses global range on that profile");
        check(globalRender.invoke(null, directRow, only, "RandomUser", null, DisplaySurfaces.Surface.OVERHEAD, 0L) == directRow,
                "Overhead switch is independent");
        check(((Component) globalRender.invoke(null, directRow, only, "RandomUser", null, DisplaySurfaces.Surface.TAB, 0L))
                .getString().equals("[MAX] Alias"), "Enabled Tab still styles the profile");
        PersonalStyle effects = new PersonalStyle("Alias", "", false, true, false, true, false,
                new LevelAppearance(true, "MAX", "", false, new TextEffects(false, true, false, true)));
        Component decorated = effects.styleLabel(Component.literal("[150] Player: hello"), "Player", true, 0);
        List<Style> glyphStyles = new ArrayList<>();
        decorated.getVisualOrderText().accept((index, format, codePoint) -> {
            glyphStyles.add(format);
            return true;
        });
        check(glyphStyles.get(1).isItalic() && glyphStyles.get(1).isStrikethrough(), "Level text uses its own effects");
        check(glyphStyles.get(6).isBold() && glyphStyles.get(6).isUnderlined(), "IGN uses independent effects");
        check(!glyphStyles.getLast().isBold() && !glyphStyles.getLast().isStrikethrough(), "Effects stay out of chat body");
        TextGradient stops = new TextGradient(List.of(0xFF0000, 0x00FF00, 0x0000FF));
        PersonalStyle gradient = new PersonalStyle("A🙂Z", "", false, false, false, true, false,
                new LevelAppearance(true, "MID", "", false, TextEffects.NONE, stops), stops);
        Component gradientLabel = gradient.styleLabel(Component.literal("[150] Player: hi"), "Player", true, 0);
        check(gradientLabel.getString().equals("[MID] A🙂Z: hi"), "Gradient leaves Unicode and body intact");
        List<Integer> gradientColors = colors(gradientLabel.getVisualOrderText());
        check(gradientColors.subList(1, 4).equals(stops.colors()), "Level uses start, middle, and end stops");
        check(gradientColors.subList(6, 9).equals(stops.colors()), "IGN uses one gradient color per code point");
        check(gradientColors.getLast() == -1, "Gradient does not spill into chat text");
        var isolated = new PersonalStyle("A🙂Z", "", false, true, false, false, false,
                new LevelAppearance(true, "MID", "", false, TextEffects.NONE, stops,
                        java.util.Map.of(1, new GlyphStyle(0x123456, null, null, null, true))),
                stops, java.util.Map.of(1, new GlyphStyle(0x00AA00, false, null, true, null)));
        Component isolatedText = isolated.styleLabel(Component.literal("[150] Player: hi"), "Player", true, 0);
        List<Style> isolatedStyles = new ArrayList<>();
        isolatedText.getVisualOrderText().accept((index, format, codePoint) -> {
            isolatedStyles.add(format);
            return true;
        });
        check(isolatedStyles.get(7).getColor().getValue() == 0x00AA00
                        && isolatedStyles.get(7).isUnderlined() && !isolatedStyles.get(7).isBold(),
                "The selected Unicode character overrides both color and bold");
        check(isolatedStyles.get(6).getColor().getValue() == 0xFF0000 && isolatedStyles.get(6).isBold(),
                "Neighboring character retains the base gradient and style");
        check(isolatedStyles.get(2).getColor().getValue() == 0x123456 && isolatedStyles.get(2).isStrikethrough(),
                "Level characters support independent overrides");
        GlyphStyle animatedGlyph = new GlyphStyle(null, true, null, null, null, true);
        PersonalStyle partialChroma = new PersonalStyle("ABC", "FFFFFF", false, false, false, false, false,
                new LevelAppearance(true, "MID", "FFFFFF", false, TextEffects.NONE, null,
                        java.util.Map.of(1, animatedGlyph)), null, java.util.Map.of(1, animatedGlyph));
        Component input = Component.literal("[150] Player: hi");
        var partial0 = colors(partialChroma.styleLabel(input, "Player", true, 0).getVisualOrderText());
        var liveLine = PersonalStyle.animateChat(partialChroma.styleLabel(input, "Player", true, 0).getVisualOrderText());
        var liveFirst = colors(liveLine);
        Thread.sleep(130);
        var liveSecond = colors(liveLine);
        check(!liveFirst.get(2).equals(liveSecond.get(2)) && !liveFirst.get(7).equals(liveSecond.get(7)),
                "Selected level and name characters animate in chat");
        check(liveFirst.get(6).equals(0xFFFFFF) && liveSecond.get(8).equals(0xFFFFFF)
                        && liveFirst.getLast().equals(partial0.getLast()),
                "Unselected characters and the message body keep their colors");
        var tab0 = colors(partialChroma.styleLabel(input, "Player", false, 0).getVisualOrderText());
        var tab1 = colors(partialChroma.styleLabel(input, "Player", false, 1000).getVisualOrderText());
        check(!tab0.get(7).equals(tab1.get(7)) && tab0.get(8).equals(tab1.get(8)),
                "Only the chosen character changes between Tab frames");
        var gson = new com.google.gson.Gson();
        var motion = gson.fromJson("{\"colors\":[16711680,255],\"motion\":\"FLOW\",\"speed\":\"NORMAL\"}", TextGradient.class);
        var withGradient = PersonalStyle.class.getDeclaredMethod("withGradient", boolean.class, TextGradient.class);
        withGradient.setAccessible(true);
        var moving = (PersonalStyle) withGradient.invoke(PersonalStyle.DEFAULT, false, motion);
        var nameTag = Component.literal("[150] Player");
        check(!colors(moving.styleLabel(nameTag, "Player", false, 0).getVisualOrderText())
                        .equals(colors(moving.styleLabel(nameTag, "Player", false, 1000).getVisualOrderText())),
                "Moving gradient changes over time on world labels");
        var animatedChat = moving.styleLabel(Component.literal("[150] Player: hi"), "Player", true, 0).getVisualOrderText();
        check(!colors(animatedChat).get(6).equals(colors(PersonalStyle.animateChat(animatedChat)).get(6)),
                "Chat renderer resolves moving gradient markers to real colors");
        check(moving.equals(gson.fromJson(gson.toJson(moving), PersonalStyle.class)), "Moving gradient survives configuration round-trip");
        System.out.println("SkyNames style smoke test passed");
    }

    private static List<Integer> colors(FormattedCharSequence line) {
        List<Integer> colors = new ArrayList<>();
        line.accept((index, style, codePoint) -> {
            colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
            return true;
        });
        return colors;
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}
