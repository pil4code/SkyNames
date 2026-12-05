package com.yourname.levelcolors;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;

import com.yourname.levelcolors.DisplaySurfaces.Surface;

final class StylingDiagnostics {
    static boolean enabled;
    static final LinkedHashMap<String, EnumMap<Surface, String>> observations = new LinkedHashMap<>();

    private StylingDiagnostics() {}

    static void observe(String name, Surface surface, String renderer, String rule) {
        if (!enabled || renderer == null) return;
        String key = name.toLowerCase(Locale.ROOT);
        observations.computeIfAbsent(key, ignored -> new EnumMap<>(Surface.class)).put(surface, renderer + " · " + rule);
        if (observations.size() > 128) observations.pollFirstEntry();
    }

    static String describe(String name, Surface surface) {
        var lines = observations.get(name.strip().toLowerCase(Locale.ROOT));
        String hint = switch(surface) {
             case TAB -> "No match yet. Check the lobby Tab list.";
             case CHAT -> "No match yet. Wait for a chat message.";
             case OVERHEAD -> "No match yet. Look at their nametag.";
         };
         return lines == null ? hint : lines.getOrDefault(surface,hint);
    }
}
