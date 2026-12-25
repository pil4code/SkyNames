package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Light snowfall behind the menus while the Christmas look is on. Each flake's place follows from the time alone. */
final class Snow {
    private static final int[] SIZES = {2, 3, 2, 3, 5};

    private Snow() {}

    static boolean falls() { return Season.worn() == Season.CHRISTMAS && !LevelColorsConfig.reducedMotion(); }

    static void draw(GuiGraphicsExtractor g, int width, int height) {
        if (!falls()) return;
        double seconds = System.nanoTime() / 1e9;
        for (int flake = 0, count = count(width, height); flake < count; flake++) {
            int size = SIZES[flake % SIZES.length], color = (size == 2 ? 0x90 : size == 3 ? 0xB0 : 0xD8) << 24 | 0xF4FAFF;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate((float) x(flake, seconds, width), (float) y(flake, seconds, height));
            // No part is drawn twice, so a flake is equally bright everywhere.
            if (size == 2) g.fill(0, 0, 2, 2, color);
            else {
                int middle = size / 2;
                g.fill(middle, 0, middle + 1, size, color);
                g.fill(0, middle, middle, middle + 1, color);
                g.fill(middle + 1, middle, size, middle + 1, color);
                if (size == 5) for (int corner = 0; corner < 4; corner++) {
                    int left = corner % 2 * 2 + 1, top = corner / 2 * 2 + 1;
                    g.fill(left, top, left + 1, top + 1, color);
                }
            }
            pose.popMatrix();
        }
    }

    static int count(int width, int height) { return Math.clamp((long) width * height / 3500, 20, 160); }

    /** Starts above the screen and leaves below it, so no flake appears or vanishes in view. */
    static double y(int flake, double seconds, int height) {
        double way = height + 10, speed = 6 + 4 * SIZES[flake % SIZES.length] + 5 * random(flake, 1);
        double fallen = random(flake, 2) * way + seconds * speed;
        // The clock may count from below zero.
        return fallen - Math.floor(fallen / way) * way - 5;
    }

    static double x(int flake, double seconds, int width) {
        return random(flake, 3) * (width + 12) - 6 + Math.sin(seconds * (0.4 + 0.5 * random(flake, 4)) + flake) * 6;
    }

    /** The same number from 0 to 1 every time for a flake. */
    private static double random(int flake, int what) {
        long mixed = (flake * 31L + what) * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
        return ((mixed ^ mixed >>> 27) >>> 11) / (double) (1L << 53);
    }
}
