package com.yourname.levelcolors;

public record DisplaySurfaces(boolean tab, boolean chat, boolean overhead) {
    public static final DisplaySurfaces ALL = new DisplaySurfaces(true, true, true);

    public enum Surface { TAB, CHAT, OVERHEAD }

    boolean allows(Surface surface) {
        return switch (surface) {
            case TAB -> tab;
            case CHAT -> chat;
            case OVERHEAD -> overhead;
        };
    }
}
