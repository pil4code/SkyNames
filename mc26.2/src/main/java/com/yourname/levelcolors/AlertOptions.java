package com.yourname.levelcolors;

record AlertOptions(int cooldown, Sound sound, int volume, boolean quietUnfocused, Placement placement,
                    int duration, boolean styledNames, boolean grouped, boolean summary, ArrivalPreference messageStyle) {
    static final AlertOptions DEFAULT = new AlertOptions(0, Sound.SILENT, 50, true,
            Placement.HOTBAR, 3, false, true, false);

    AlertOptions(int cooldown, Sound sound, int volume, boolean quietUnfocused, Placement placement,
                  int duration, boolean styledNames, boolean grouped, boolean summary) {
         this(cooldown,sound,volume,quietUnfocused,placement,duration,styledNames,grouped,summary,ArrivalPreference.DEFAULT);
     }
 
     AlertOptions {
        messageStyle = messageStyle == null ? ArrivalPreference.DEFAULT : messageStyle;
        cooldown = validCooldown(cooldown) ? cooldown : 0;
        sound = sound == null ? Sound.SILENT : sound;
        volume = Math.clamp(volume, 0, 100);
        placement = placement == null ? Placement.HOTBAR : placement;
        duration = Math.clamp(duration == 0 ? 3 : duration, 2, 10);
    }

    static boolean validCooldown(int value) { return value == 0 || value == 30 || value == 120 || value == 300; }

    static int nextCooldown(int value) {
        return switch (value) {
            case 0 -> 30;
            case 30 -> 120;
            case 120 -> 300;
            default -> 0;
        };
    }

    static String cooldownLabel(int value) {
        return switch (value) {
            case 30 -> "30 sec";
            case 120 -> "2 min";
            case 300 -> "5 min";
            default -> "Off";
        };
    }

    enum Sound { SILENT, CHIME }
    enum Placement { HOTBAR, TOP_RIGHT }
}
