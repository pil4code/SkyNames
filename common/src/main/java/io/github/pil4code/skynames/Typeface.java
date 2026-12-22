package io.github.pil4code.skynames;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * Every font a look can use. Effects are made from the player's own Minecraft font by {@link FontArt}.
 * The ids are saved in settings and preset codes, so never rename or reuse one.
 */
enum Typeface {
    NORMAL("Normal", Group.MINECRAFT, null), SMALL_CAPS("Small caps", Group.MINECRAFT, null), WIDE("Wide", Group.MINECRAFT, null),
    RUNES("Runes", Group.MINECRAFT, "skynames:runes"), ILLAGER("Illager", Group.MINECRAFT, "skynames:illager"),
    UNIFORM("Thin", Group.MINECRAFT, "minecraft:uniform"),
    UPSIDE_DOWN("Upside down", Group.EFFECTS, "skynames:upside_down"), MIRRORED("Mirrored", Group.EFFECTS, "skynames:mirrored"),
    HOLLOW("Hollow", Group.EFFECTS, "skynames:hollow"), CHUNKY("Chunky", Group.EFFECTS, "skynames:chunky"),
    GLITCH("Glitch", Group.EFFECTS, "skynames:glitch"), STRIPES("Stripes", Group.EFFECTS, "skynames:stripes"),
    DOTS("Dots", Group.EFFECTS, "skynames:dots"), SLICED("Sliced", Group.EFFECTS, "skynames:sliced"),
    GOTHIC("Gothic", Group.STYLED, "skynames:gothic"), SCRIPT("Script", Group.STYLED, "skynames:script"),
    CALLIGRAPHY("Calligraphy", Group.STYLED, "skynames:calligraphy"), ELEGANT("Elegant", Group.STYLED, "skynames:elegant"),
    COMIC("Comic", Group.STYLED, "skynames:comic"), ROUNDED("Rounded", Group.STYLED, "skynames:rounded"),
    FUTURISTIC("Futuristic", Group.STYLED, "skynames:futuristic"), TERMINAL("Terminal", Group.STYLED, "skynames:terminal"),
    BLOCK("Block", Group.STYLED, "skynames:block"), POSTER("Poster", Group.STYLED, "skynames:poster"),
    OUTLINE("Outline", Group.STYLED, "skynames:outline");

    enum Group { MINECRAFT, EFFECTS, STYLED }

    final String label, id;
    final Group group;
    final FontDescription font;

    Typeface(String label, Group group, String id) {
        this.label = label;
        this.group = group;
        this.id = id;
        font = id == null ? null : new FontDescription.Resource(Identifier.parse(id));
    }

    /** The font to draw with, or null for the normal one. */
    FontDescription drawn() { return group == Group.EFFECTS && !FontArt.connected ? null : font; }

    /** Text turned around as a whole has to be written from its last letter. */
    boolean backwards() { return this == UPSIDE_DOWN || this == MIRRORED; }

    static Typeface byId(String id) {
        if (id != null) for (Typeface face : values()) if (id.equals(face.id)) return face;
        return null;
    }
}
