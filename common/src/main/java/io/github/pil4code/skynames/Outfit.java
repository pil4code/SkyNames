package io.github.pil4code.skynames;

/** A whole look the player can switch to. Editing the look afterwards leaves the outfit as it was saved. */
record Outfit(String name, PersonalStyle look) {
    /** How many can be added by hand. Looks kept automatically may go past it. */
    static final int LIMIT = 20;

    boolean valid() { return DesignShare.validName(name) && look != null; }
}
