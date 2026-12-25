package io.github.pil4code.skynames;

import io.github.pil4code.skynames.DisplaySurfaces.Surface;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;

/** One check for each bug that reached players so far. */
public final class SessionChecks {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    private static String tab(PersonalStyle style, String name, int level) {
        return style.styleLabel(Component.literal("[" + level + "] " + name), name, false, 0).getString();
    }

    private static void christmasStyles() {
        // 2.6.2: styles and blinking
        for (var design : Season.Design.values()) for (var blink : Season.Blink.values()) {
            setChristmas(design, blink);
            var starts = new java.util.HashSet<Object>();
            for (String who : List.of("Maple", "Refraxion", "Tofu", "Koala_42", "Pip", "Nightowl", "iiiilll", "WoodenSpoon")) {
                var first = lights(who, 0);
                check(first.size() > 2 && new java.util.HashSet<>(first).size() == 2 && first.get(0).equals(first.get(2)) && !first.get(0).equals(first.get(1)),
                        "Names that may not move show two plain colors: " + design + " " + blink + " " + first);
                int half = blink == Season.Blink.SLOW ? 3200 : blink == Season.Blink.FAST ? 800 : 1600;
                var later = lights(who, half);
                check(blink == Season.Blink.OFF ? later.equals(first) && lights(who, 777).equals(first)
                        : later.get(0).equals(first.get(1)) && later.get(1).equals(first.get(0)), "Lights take turns: " + design + " " + blink + " " + later);
                var changes = new java.util.ArrayList<Long>();
                for (long now = 0; now < half * 2L; now += 10) {
                    var colors = lights(who, now);
                    if (!colors.equals(first)) changes.add(now);
                    for (int rgb : colors) check(Math.max(rgb >> 16, Math.max(rgb >> 8 & 255, rgb & 255)) > 215, "Lights never turn brown: " + Integer.toHexString(rgb));
                }
                if (!changes.isEmpty()) starts.add(changes.getFirst());
            }
            check(blink == Season.Blink.OFF ? starts.isEmpty() : starts.size() >= 4, "Names do not all flash together: " + design + " " + blink + " " + starts);
        }
        setChristmas(Season.Design.LIGHTS, Season.Blink.NORMAL);
        for (int flake = 0; flake < Snow.count(833, 464); flake++) for (double at = 0; at < 60; at += 0.5) {
            double y = Snow.y(flake, at, 464), next = Snow.y(flake, at + 0.05, 464);
            check(y >= -5 && y <= 469 && (next > y || y > 460), "Snow falls down: " + y + " " + next);
        }
        for (double at : new double[]{-0.5, -9e9, 9e9}) check(Snow.y(3, at, 464) >= -5 && Snow.y(3, at, 464) <= 469, "Snow falls whatever the clock says: " + at);
        String longest = "SixteenLetters16";
        var repeated = Season.CHRISTMAS.dress(PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withText("{name}{name}{name}{name}{name}")), longest, -1);
        int[] plain = {0, 0};
        repeated.styleLabel(Component.literal(longest), longest, false, 0).getVisualOrderText().accept((at, style, point) -> {
            plain[0]++;
            if (style.getColor() == null) plain[1]++;
            return true;
        });
        check(plain[0] == 82 && plain[1] == 0, "Every letter of a very long nickname is lit: " + plain[1] + " of " + plain[0] + " are not");
        check(Snow.count(4000, 4000) == 160, "Snow stays light on a large screen");
    }

    private static void readable() {
        // 2.7.0: icy nametags are light enough for the sky, and only nametags changed
        setChristmas(Season.Design.ICE, Season.Blink.OFF);
        int[] darkest = {1000};
        Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341, true).styleLabel(Component.literal("[341] [MVP+] Maple"), "Maple", false, 0).getVisualOrderText().accept((at, style, point) -> {
            int rgb = style.getColor() == null ? 0xFFFFFF : style.getColor().getValue();
            darkest[0] = Math.min(darkest[0], (299 * (rgb >> 16 & 255) + 587 * (rgb >> 8 & 255) + 114 * (rgb & 255)) / 1000);
            return true;
        });
        check(darkest[0] > 225, "Icy nametags can be read against the sky: " + darkest[0]);
        check(!Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341, true).equals(Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341)), "Chat keeps the stronger blue");
        setChristmas(Season.Design.LIGHTS, Season.Blink.NORMAL);
        check(Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341, true).equals(Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341)), "Lights are the same everywhere");
        check(SettingsButton.slide(-5, 5000, false) == 0 && SettingsButton.slide(0, 5000, false) == 0, "Text that fits stays still");
        for (boolean calm : new boolean[]{false, true}) {
            int most = 0, before = SettingsButton.slide(30, 0, calm);
            for (long now = 0; now < 10_000; now += 10) {
                int next = SettingsButton.slide(30, now, calm);
                check(next >= 0 && next <= 30 && (calm || Math.abs(next - before) <= 1), "Long text slides smoothly: " + now + " " + before + " " + next);
                most = Math.max(most, before = next);
            }
            check(most == 30, "Long text shows its end");
        }
    }

    private static void leftovers() {
        // 2.6.4: a time from another mod in front of the message
        for (String time : List.of("[12:34:56] ", "12:34 ", "§7[§d12:34§7]§r ", "<1:05 PM> ")) {
            for (String line : List.of("[341] Maple: hi", "§8[§b341§8] §b[MVP§c+§b] Maple§f: hi", "§2Guild > §a[VIP] Maple§f: hi", "§dFrom §7Maple§7: hi")) {
                var timed = Component.literal(time + line);
                check("Maple".equals(PersonalStyle.usernameInLabel(timed, true)) && PersonalStyle.namesPlayer(timed, true), "A name behind a time: " + time + line);
            }
            var styled = PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withText("Mango")).styleLabel(Component.literal(time + "[341] Maple: hi"), "Maple", true, 0);
            check(styled.getString().equals(time + "[341] Mango: hi"), "Only the name changes behind a time: " + styled.getString());
            check(PersonalStyle.usernameInLabel(Component.literal(time + "[NPC] Jerry: hi"), true) == null, "Still not a player: " + time);
        }
        var pinkTime = Component.literal("[12:34] ").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE);
        check(!PersonalStyle.namesPlayer(Component.empty().append(pinkTime).append(Component.literal("From stash: 5 items").withStyle(net.minecraft.ChatFormatting.GRAY)), true), "The color of the time says nothing");
        check(PersonalStyle.namesPlayer(Component.literal("[12:34] ").append(Component.literal("From ").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE)).append("Maple: hi"), true), "A private message behind a time");
        check(PersonalStyle.afterTime("12:34") == 0 && PersonalStyle.afterTime("[341] Maple") == 0 && PersonalStyle.afterTime("1:234 x") == 0, "Not a time");
        check(new Lettering(1, 0, 0).convert("Queen").equals("ꞯᴜᴇᴇɴ"), "Small caps has a small Q");
        var before = LevelColorUtil.getTiers();
        var rule = new LevelColorUtil.Tier(300, 400, 0x123456, false);
        for (var each : java.util.Map.of("L{level}", "[L341] Maple", "  ", "[341] Maple").entrySet()) {
            rule.displayText = each.getKey();
            LevelColorUtil.setTiers(List.of(rule));
            check(tab(PersonalStyle.DEFAULT, "Maple", 341).equals(each.getValue()), "Levels page text: " + tab(PersonalStyle.DEFAULT, "Maple", 341));
        }
        LevelColorUtil.setTiers(before);
        var session = new EditorSession();
        session.addGroup("One");
        session.addGroup("Two");
        session.toggleMember("One", "maple");
        session.openGroup("One");
        session.style(PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withText("Mango")), null);
        var design = session.design("One");
        check(!session.renameGroup("One", "two") && !session.renameGroup("One", " ") && session.renameGroup("One", "ONE") && session.renameGroup("ONE", "First"), "Group names stay unique");
        check(List.copyOf(session.groups()).equals(List.of("First", "Two")) && session.members("First").equals(List.of("maple"))
                && session.design("First").equals(design) && "First".equals(session.group()) && session.undo() && !session.design("First").equals(design), "A renamed group keeps everything");
    }

    private static void setChristmas(Season.Design design, Season.Blink blink) {
        for (var entry : java.util.Map.of("christmasDesign", design, "christmasBlink", blink).entrySet()) {
            try {
                var field = LevelColorsConfig.class.getDeclaredField(entry.getKey());
                field.setAccessible(true);
                field.set(null, entry.getValue());
            } catch (ReflectiveOperationException problem) {
                throw new AssertionError(problem);
            }
        }
    }

    /** The color of each letter of a name in the Christmas look. */
    private static List<Integer> lights(String name, long now) {
        var colors = new java.util.ArrayList<Integer>();
        Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, name, -1).styleLabel(Component.literal(name), name, false, now).getVisualOrderText().accept((at, style, point) -> {
            if (point < 128) colors.add(style.getColor().getValue());
            return true;
        });
        return colors;
    }

    public static void main(String[] args) {
        var red = Map.of(0, GlyphStyle.NONE.withColor(0xff0000));
        var letters = PersonalStyle.DEFAULT.withLook(Part.LEVEL, Look.PLAIN.withGlyphs(red)).withLook(Part.NAME, Look.PLAIN.withGlyphs(red));
        check(tab(letters, "pil4", 340).equals("[340] pil4") && letters.nameCharacters().equals(red), "Letter styles keep the live name and level");
        var symbols = PersonalStyle.DEFAULT.withLook(Part.LEVEL, Look.PLAIN.withText("{level}★")).withLook(Part.NAME, Look.PLAIN.withText("{name}❤"));
        check(tab(symbols, "Maple", 341).equals("[341★] Maple❤"), "Symbols keep the live name and level");

        var session = new EditorSession();
        session.addPlayer("maple");
        session.addGroup("Friends");
        session.toggleMember("Friends", "maple");
        session.openGroup("Friends");
        session.profile();
        check(!session.hasDesign("Friends") && session.linkedGroup("maple") == null, "Opening a group look does not create one");
        session.look(Part.NAME, Look.PLAIN.withGlyphs(red), null);
        check(tab(session.displayed("maple"), "maple", 1).equals("[1] maple"), "A group look does not rename its members");

        session.openMe();
        var start = session.profile();
        session.look(Part.NAME, Look.PLAIN.painted("AABBCC", false, null), null);
        var colored = session.profile();
        for (int step = 1; step < 300; step++) session.look(Part.NAME, Look.PLAIN.painted(String.format("%06X", step), false, null), "drag");
        session.endGesture();
        session.undo();
        check(session.profile().equals(colored), "A drag is one undo step");
        session.undo();
        check(session.profile().equals(start), "A drag does not push out earlier steps");
        session.place(Surface.CHAT);
        session.look(Part.NAME, Look.PLAIN.painted("", true, null), null);
        session.openPlayer("maple");
        session.openMe();
        session.undo();
        check(session.profile().equals(start), "Undo keeps separate looks separate");
        session.openPlayer("stranger");
        session.style();
        check(!session.players().containsKey("stranger"), "Looking at a player does not add them");

        for (String line : List.of("From [MVP+] Maple: hi", "To Maple: hi")) {
            check("Maple".equals(PersonalStyle.usernameInLabel(Component.literal(line), true)), line);
        }
        check("From".equals(PersonalStyle.usernameInLabel(Component.literal("From: hi"), true)), "A player named From");
        check(DesignShare.importCode("{\"type\":\"skynames-design\",\"version\":1,\"name\":\"x\",\"preset\":{\"scope\":\"IGN\","
                + "\"design\":{\"alias\":\"x\",\"variants\":{\"UNKNOWN\":{}}}}}") != null, "Unknown surfaces are ignored");
        check(DesignShare.importCode("{\"type\":\"skynames-design\",\"preset\":[]}") == null, "Broken codes are refused");

        var id = UUID.randomUUID();
        var saved = Map.of("oldname", PersonalStyle.DEFAULT);
        var ids = Map.of("oldname", id.toString());
        check("oldname".equals(PlayerOverrides.findKey(saved, ids, "NewName", id)), "A look follows a name change");
        check(PlayerOverrides.findKey(saved, ids, "OldName", UUID.randomUUID()) == null, "A look is not passed to the name's next owner");

        // 2.5.1: invented levels, a gradient taken from somewhere else, lookalike letters, smeared symbols
        check(PersonalStyle.DEFAULT.preview("Maple", -1, 0).getString().equals("Maple"), "An unknown level is not made up");
        var first = new TextGradient(List.of(0x112233, 0x445566));
        session = new EditorSession();
        session.openMe();
        session.look(Part.NAME, Look.PLAIN.painted("", false, first), null);
        session.remember(new TextGradient(List.of(0xFF0000, 0x00FF00)));
        session.look(Part.NAME, Look.PLAIN.painted("AABBCC", false, null), null);
        check(first.equals(session.lastGradient(Part.NAME, null)), "Going back to a gradient brings back the same one");
        check(!first.equals(session.lastGradient(Part.LEVEL, null)), "Each part remembers its own gradient");
        var flipped = PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withLettering(Lettering.NONE.withTypeface(Typeface.UPSIDE_DOWN)));
        check(tab(flipped, "pil4", 5).equals("[5] 4lip"), "Upside down keeps the real letters: " + tab(flipped, "pil4", 5));
        var bold = Look.PLAIN.withText("{name}★").withEffect(0, true).withEffect(1, true);
        var smeared = new java.util.ArrayList<String>();
        PersonalStyle.DEFAULT.withLook(Part.NAME, bold).styleLabel(Component.literal("Maple"), "Maple", false, 0).getVisualOrderText().accept((at, style, point) -> {
            if (point == '★' ? style.isBold() || style.isItalic() : !style.isBold()) smeared.add(Character.toString(point));
            return true;
        });
        check(smeared.isEmpty(), "Symbols are never bold or italic " + smeared);

        // 2.5.2: ranks and brackets
        Component chat = Component.literal("[341] [MVP+] Maple: [MVP+] hi");
        var king = PersonalStyle.DEFAULT.withLook(Part.RANK, Look.PLAIN.withText("[KING]"));
        check(king.styleLabel(chat, "Maple", true, 0).getString().equals("[341] [KING] Maple: [MVP+] hi"), "Only the sender's rank changes");
        var hidden = PersonalStyle.DEFAULT.withExtras(new Extras(null, true, null));
        check(hidden.styleLabel(chat, "Maple", true, 0).getString().equals("[341] Maple: [MVP+] hi"), "A hidden rank leaves no gap");
        for (String line : List.of("§9Party §8> §b[MVP§d+§b] Maple§f: hi", "§2Guild > §b[MVP§c+§b] Maple §3[GM]§f: hi")) {
            check("Maple".equals(PersonalStyle.usernameInLabel(Component.literal(line), true)), line);
        }
        check(PersonalStyle.usernameInLabel(Component.literal("[NPC] Maple: hi"), true) == null, "NPCs are not players");
        PersonalStyle.usernameInLabel(Component.literal("-".repeat(8000)), true);
        for (int count = 0; count < Outfit.LIMIT; count++) check(session.addOutfit("Outfit " + count), "Outfit " + count);
        session.removeOutfit(session.wearing());
        session.addOutfit("Last");
        session.removeOutfit(0);
        session.addOutfit("Full");
        check(!session.addOutfit("Too many"), "Outfits have a limit");
        session = new EditorSession();
        session.openMe();
        session.look(Part.NAME, Look.PLAIN.painted("FF8800", false, null), null);
        var orange = session.profile();
        session.addOutfit("Orange");
        session.look(Part.NAME, Look.PLAIN.painted("00FF00", false, null), null);
        var green = session.profile();
        check(session.outfits().getFirst().look().equals(orange) && session.outfitEdited(), "Editing a look leaves the saved outfit alone");
        session.wear(0);
        check(session.profile().equals(orange) && session.outfits().stream().anyMatch(outfit -> outfit.look().equals(green)), "Changing outfits keeps the edited look");
        check(ReadyMade.ALL.getFirst().applyTo(PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withText("J.R."))).look(Part.NAME).text().equals("J.R.✦"),
                "Ready-made looks keep the nickname");
        for (ReadyMade look : ReadyMade.ALL) {
            var worn = look.applyTo(PersonalStyle.DEFAULT);
            check(worn.look(Part.NAME).text().isEmpty() || worn.look(Part.NAME).text().contains("{name}"), look.name() + " keeps the real name");
            check(look.applyTo(king).look(Part.RANK).equals(king.look(Part.RANK)), look.name() + " leaves the rank alone");
        }
        SqueakChecks.run(12, 45);
        for (String line : List.of("[BOSS] Necron: hi", "[STATUE] Maple: hi", "§c[NPC] Maple§f: hi")) {
            check(PersonalStyle.usernameInLabel(Component.literal(line), true) == null, line);
        }
        PersonalStyle.usernameInLabel(Component.literal("[MVP+] ".repeat(4000)), true);
        long memory = 0;
        for (Typeface face : Typeface.values()) if (face.group == Typeface.Group.EFFECTS) memory += 16 * 8 * 4 * 16 * 8 * 4 * 4;
        check(memory < 12_000_000, "Effect fonts stay small in memory: " + memory);
        var lines = Changelog.parse("## SkyNames 9.9\n\n**New**\n- One **bold** thing\n\n## SkyNames 9.8\n- Old");
        check(lines.size() == 5 && lines.get(2).text().equals("One bold thing") && lines.get(2).kind() == Changelog.Kind.POINT, "The changelog is read");
        check(Changelog.latest().startsWith("SkyNames ") && Changelog.LINES.size() > 5, "The changelog ships with the mod");

        // 2.6.1: the Christmas look
        var day = java.time.LocalDate.of(2026, 12, 1);
        check(Season.on(day) == Season.CHRISTMAS && Season.on(day.minusDays(1)) == null && Season.on(java.time.LocalDate.of(2027, 1, 6)) == Season.CHRISTMAS
                && Season.on(java.time.LocalDate.of(2027, 1, 7)) == null, "Christmas has a start and an end");
        LevelColorUtil.setTiers(List.of());
        String festive = Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341).styleLabel(chat, "Maple", true, 0).getString();
        check(festive.matches("\\[341] \\[MVP\\+] ([❄★♪])Maple\\1: \\[MVP\\+] hi"), "Christmas keeps the level, rank, name and message: " + festive);
        var nicknamed = Season.CHRISTMAS.dress(hidden.withLook(Part.NAME, Look.PLAIN.withText("J.R.")).withLook(Part.LEVEL, Look.PLAIN.withText("MAX")), "Maple", 341);
        check(nicknamed.styleLabel(chat, "Maple", true, 0).getString().matches("\\[MAX] (.)J\\.R\\.\\1: \\[MVP\\+] hi"), "Christmas keeps nicknames, replaced levels and hidden ranks");
        christmasStyles();
        leftovers();
        readable();
        var rule = new LevelColorUtil.Tier(300, 400, 0x123456, false);
        rule.displayText = "STAR";
        LevelColorUtil.setTiers(List.of(rule));
        check(tab(Season.CHRISTMAS.dress(PersonalStyle.DEFAULT, "Maple", 341), "Maple", 341).startsWith("[STAR] "), "Christmas keeps the text of the Levels page");
        for (String line : List.of("[341] Maple: hi", "[MVP+] Maple: hi", "Guild > Maple: hi", "§dFrom §7Maple§7: hi", "§dTo §b[MVP§c+§b] Maple§7: hi")) {
            check(PersonalStyle.namesPlayer(Component.literal(line), true), "A player: " + line);
        }
        check(PersonalStyle.namesPlayer(Component.literal("From ").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE).append("Maple: hi"), true), "A pink private message");
        for (String line : List.of("Profit: 5", "§7From stash: 5 items", "§eFrom Bazaar: 12 coins", "§7To claim: click here")) {
            check(!PersonalStyle.namesPlayer(Component.literal(line), true), "Not a player: " + line);
        }
        check(!PersonalStyle.namesPlayer(Component.literal(" Cookie Buff: 3d"), false), "Tab rows are not players");
        for (String text : List.of("❄{name}❄", "King")) {
            var hover = new java.util.ArrayList<Boolean>();
            PersonalStyle.DEFAULT.withLook(Part.NAME, Look.PLAIN.withText(text)).styleLabel(chat, "Maple", true, 0).getVisualOrderText().accept((at, style, point) -> {
                if (style.getHoverEvent() != null) hover.add(true);
                return true;
            });
            check(hover.isEmpty() == text.contains("{name}"), "Only a nickname needs the real name on hover: " + text);
        }
        System.out.println("Editor and regression checks passed");
    }
}
