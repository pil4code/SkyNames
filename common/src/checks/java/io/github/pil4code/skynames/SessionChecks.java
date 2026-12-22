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
        System.out.println("Editor and regression checks passed");
    }
}
