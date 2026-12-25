package io.github.pil4code.skynames;

record ArrivalPreference(Channel channel, String message, Integer cooldown, ArrivalDesign design) {
    static final ArrivalPreference DEFAULT = new ArrivalPreference(Channel.INHERIT, "", null);

    ArrivalPreference(Channel channel, String message, Integer cooldown) {
        this(channel, message, cooldown, ArrivalDesign.DEFAULT);
    }

    ArrivalPreference {
        design = design == null ? ArrivalDesign.DEFAULT : design;
        channel = channel == null ? Channel.INHERIT : channel;
        String raw = message == null ? "" : message;
        message = raw.strip();
        if (message.length() > 96) message = message.substring(0, Character.isHighSurrogate(message.charAt(95)) ? 95 : 96);
        if (!message.isEmpty()) {
            design = new ArrivalDesign(design.color(), design.chroma(), design.effects(), design.gradient(),
                    GlyphStyle.forTrimmedText(design.glyphs(), raw, message));
        } else {
            design = new ArrivalDesign(design.color(), design.chroma(), design.effects(), design.gradient(), java.util.Map.of());
        }
        if (cooldown != null && !AlertOptions.validCooldown(cooldown)) cooldown = null;
    }

    LobbyAlerts.Mode mode(LobbyAlerts.Mode fallback) {
        return channel == Channel.INHERIT ? fallback : LobbyAlerts.Mode.valueOf(channel.name());
    }

    boolean hasCustomMessage() {
        return !message.isEmpty() || !design.equals(ArrivalDesign.DEFAULT);
    }

    String template() { return message.isBlank() ? "{name} appeared in the lobby" : message; }

    enum Channel {
        INHERIT("Use global setting"), OFF("Off"), HUD("On screen"), CHAT("Chat"), BOTH("Both");
        final String label;
        Channel(String label) { this.label = label; }
        Channel next() { return values()[(ordinal() + 1) % values().length]; }
    }
}
