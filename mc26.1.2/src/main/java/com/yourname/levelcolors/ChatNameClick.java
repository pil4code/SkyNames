package com.yourname.levelcolors;

public final class ChatNameClick {
    public static final String PREFIX = "\0skynames:";
    public static boolean picking;

    private ChatNameClick() {}

    public static String name(String marker) {
        if (marker == null || !marker.startsWith(PREFIX)) {
            return null;
        }
        int end = marker.indexOf(':', PREFIX.length());
        if (end < 0) {
            return null;
        }
        String name = marker.substring(PREFIX.length(), end);
        return name.matches("[A-Za-z0-9_]{3,16}") ? name : null;
    }
}
