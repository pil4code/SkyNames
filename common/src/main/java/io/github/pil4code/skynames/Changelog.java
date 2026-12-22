package io.github.pil4code.skynames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The changelog that ships with the mod: assets/skynames/changelog.md, newest version first. */
final class Changelog {
    enum Kind { VERSION, HEADING, POINT }
    record Line(Kind kind, String text) {}
    static final List<Line> LINES = read();

    private Changelog() {}

    /** The newest version it describes, or empty if there is none. */
    static String latest() { return LINES.isEmpty() ? "" : LINES.getFirst().text(); }

    private static List<Line> read() {
        try (var file = Changelog.class.getResourceAsStream("/assets/skynames/changelog.md")) {
            return file == null ? List.of() : parse(new String(file.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException missing) {
            return List.of();
        }
    }

    static List<Line> parse(String text) {
        var lines = new ArrayList<Line>();
        for (String line : text.lines().map(String::strip).toList()) {
            String plain = line.replace("**", "").replaceFirst("^(?:#+|-) +", "");
            if (line.startsWith("## ")) lines.add(new Line(Kind.VERSION, plain));
            else if (line.startsWith("- ")) lines.add(new Line(Kind.POINT, plain));
            else if (!line.isEmpty()) lines.add(new Line(Kind.HEADING, plain));
        }
        return List.copyOf(lines);
    }
}
