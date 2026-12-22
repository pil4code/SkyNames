package io.github.pil4code.skynames;

import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;

public record CameraPreferences(View view, int offsetStep, int opacity, boolean hideHealth) {
    static final CameraPreferences DEFAULT = new CameraPreferences(View.BOTH, 0, -1, false);
    public static volatile Component ownRenderedTag;

    public CameraPreferences {
        view = view == null ? View.BOTH : view;
        offsetStep = Math.clamp(offsetStep, -2, 2);
        opacity = Math.clamp(opacity, -1, 100);
    }

    public boolean allows(CameraType camera) {
        return !camera.isFirstPerson()
                && (view == View.BOTH || (camera == CameraType.THIRD_PERSON_FRONT) == (view == View.FRONT));
    }

    public static float opacityFor(Component label, float original) {
        int opacity = LevelColorsConfig.camera().opacity();
        return opacity >= 0 && label == ownRenderedTag ? opacity / 100f : original;
    }

    enum View {
        BOTH("Both"), REAR("Rear view"), FRONT("Front view");
        final String label;
        View(String label) { this.label = label; }
        View next() { return values()[(ordinal() + 1) % values().length]; }
    }
}
