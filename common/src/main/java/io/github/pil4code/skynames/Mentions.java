package io.github.pil4code.skynames;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Saved players' names outside of ordinary chat: joining, parties and the party finder. */
final class Mentions {
    private static final String NAME = "(?:\\[[^\\]]+\\] ?)?([A-Za-z0-9_]{1,16})";
    /** The lines Hypixel builds around names. A message can have several lines. Each group is a name, so an ordinary word is never mistaken for a player. */
    private static final List<Pattern> LINES = java.util.stream.Stream.of(
            "^(?:Friend|Guild|Co-op) > N (?:joined|left)\\b",
            "^Party Finder > N (?:joined|left|set their class)\\b",
            "^Kicked N because\\b",
            "^N (?:joined|left) the guild\\b",
            "^[ \\t]*(?:>>> )?N (?:has )?(?:joined|left|entered) the (?:lobby|party)\\b",
            "^You(?: have|'ve)? (?:joined|left) N's party\\b",
            "^(?:The party leader, )?N (?:has been|was) (?:removed|kicked) from (?:the|your) party",
            "^(?:The party leader, )?N has (?:disconnected|rejoined|disbanded)\\b",
            "^N (?:has )?invited you to join (?:their|N's|a) party",
            "^N (?:has )?invited N to the party",
            "^You (?:have )?invited N to (?:your|the) party",
            "^N (?:has )?(?:promoted|demoted) N to Party \\w+",
            "^The party was transferred to N(?: by N| because N left)?",
            "^You are now friends with N$",
            "^Friend request from N$").map(line -> Pattern.compile(line.replace("N", NAME), Pattern.MULTILINE)).toList();
    private static final Pattern MEMBERS = Pattern.compile("^Party (?:Leader|Moderators|Members)(?: \\(\\d+\\))?: ");
    private static final Pattern MEMBER = Pattern.compile(NAME + " ●");
    private static final Pattern PARTYING = Pattern.compile("^You'll be partying with: ");
    private static final Pattern PARTNER = Pattern.compile(NAME + "(?=,|\\s*$)");
    private static final Pattern FINDER = Pattern.compile("^\\s*([A-Za-z0-9_]{1,16})(?:'s Party\\b|: \\w+ \\(\\d+\\))");

    /** The rows that are certainly about a player. "Note: hello (5)" has the same shape. */
    private static final Pattern PARTY_ROW = Pattern.compile("^\\s*[A-Za-z0-9_]{1,16}(?:'s Party\\b|: (?:Mage|Archer|Healer|Tank|Berserk) \\()");

    private Mentions() {}

    static Component inMessage(Component line) {
        String raw = TextStyleUtil.renderedString(line), plain = raw.replaceAll("§.", "");
        if (raw.length() > 2000) return line;
        int from = PersonalStyle.afterTime(plain);
        for (Pattern list : List.of(MEMBERS, PARTYING)) {
            var start = list.matcher(plain).region(from, plain.length());
            if (!start.find()) continue;
            var names = new java.util.ArrayList<int[]>();
            var member = (list == MEMBERS ? MEMBER : PARTNER).matcher(plain).region(start.end(), plain.length());
            while (member.find()) add(names, member);
            return style(line, raw, names, true, true);
        }
        for (Pattern pattern : LINES) {
            var match = pattern.matcher(plain).region(from, plain.length());
            if (match.find()) return style(line, raw, add(new java.util.ArrayList<>(), match), true, true);
        }
        return line;
    }

    /** One line of an item in the Party Finder menu: "Maple's Party" or " Maple: Mage (24)". */
    static Component inPartyFinder(Component line) {
        String raw = TextStyleUtil.renderedString(line);
        var match = FINDER.matcher(raw.replaceAll("§.", ""));
        return match.find() ? style(line, raw, add(new java.util.ArrayList<>(), match), false, PARTY_ROW.matcher(raw.replaceAll("§.", "")).find()) : line;
    }

    private static List<int[]> add(List<int[]> names, java.util.regex.Matcher match) {
        for (int group = 1; group <= match.groupCount(); group++) if (match.group(group) != null) names.add(new int[]{match.start(group), match.end(group)});
        return names;
    }

    private static Component style(Component line, String raw, List<int[]> names, boolean live, boolean strangers) {
        var client = Minecraft.getInstance();
        Component result = line;
        // From the last name to the first, so earlier positions stay right.
        for (int[] name : names.reversed()) {
            result = PlayerOverrides.styleMention(result, raw, position(raw, name[0]), position(raw, name[1] - 1) + 1, client, live, strangers);
        }
        return result;
    }

    /** Where a character of the text without color codes is in the text with them. */
    private static int position(String raw, int plain) {
        for (int at = 0; at < raw.length(); at++) {
            if (raw.charAt(at) == '§' && at + 1 < raw.length()) at++;
            else if (plain-- == 0) return at;
        }
        return raw.length();
    }
}
