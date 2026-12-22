package io.github.pil4code.skynames;

record PreviewPreferences(String first, String sample, String last, Scene scene) {
    static final PreviewPreferences DEFAULT = new PreviewPreferences(
            "Anyone going to the Hub?", "On my way!", "See you there!", Scene.HUB);

    PreviewPreferences {
        first = clean(first, "Anyone going to the Hub?");
        sample = clean(sample, "On my way!");
        last = clean(last, "See you there!");
        scene = scene == null ? Scene.HUB : scene;
    }

    private static String clean(String value, String fallback) {
        if (value == null) return fallback;
        return value.substring(0, Math.min(value.length(), 80));
    }

    enum Scene {
        HUB("Hub", 0xFF334955, 0xFF405940),
        NIGHT("Night", 0xFF192240, 0xFF353951),
        CAVERN("Cavern", 0xFF393438, 0xFF564841);

        final String label;
        final int sky, ground;

        Scene(String label, int sky, int ground) {
            this.label = label;
            this.sky = sky;
            this.ground = ground;
        }

        Scene next() { return values()[(ordinal() + 1) % values().length]; }
    }
}
