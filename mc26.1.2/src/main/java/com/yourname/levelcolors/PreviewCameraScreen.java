package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Function;
import java.util.function.UnaryOperator;

import static com.yourname.levelcolors.SettingsButton.*;

final class PreviewCameraScreen extends EditorSheet {
    private static final int HEIGHT = 224;
    private final Screen parent;
    private PreviewPreferences.Scene scene = LevelColorsConfig.preview().scene();
    private EditBox first, sample, last;
     private PreviewPreferences draft = LevelColorsConfig.preview();
     private PreviewPreferences currentDraft() {
         return new PreviewPreferences(first.getValue(),sample.getValue(),last.getValue(),scene);
     }
    private boolean saveFailed;

    PreviewCameraScreen(Screen parent) {
        super(Component.literal("Preview and camera"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        PreviewPreferences current = draft;
        first = field("Before", current.first(), 25);
        sample = field("Styled row", current.sample(), 45);
        last = field("After", current.last(), 65);
        first.setResponder(v->draft=currentDraft());
         sample.setResponder(v->draft=currentDraft());
         last.setResponder(v->draft=currentDraft());
         addRenderableWidget(new SettingsButton(sceneLabel(), left() + 10, top() + 88, panelWidth() - 20, 17, button -> {
            scene = scene.next();
            button.setMessage(Component.literal(sceneLabel()));
        }));
        help(88, 17, "Pick one of three overhead preview backdrops.");
        cameraControl(109, c -> "Camera: " + c.view().label, "Choose which third-person views show your own tag.",
                c -> new CameraPreferences(c.view().next(), c.offsetStep(), c.opacity(), c.hideHealth()));
        cameraControl(130, c -> "Vertical offset: " + c.offsetStep() * 10 + " cm",
                "Raise or lower your own tag in 0.1-block steps.",
                c -> new CameraPreferences(c.view(), c.offsetStep() == 2 ? -2 : c.offsetStep() + 1, c.opacity(), c.hideHealth()));
        cameraControl(151, c -> "Tag background: " + (c.opacity() < 0 ? "Minecraft default" : c.opacity() + "%"),
                "Change the background opacity of your own overhead tag.",
                c -> new CameraPreferences(c.view(), c.offsetStep(), c.opacity() == 100 ? -1 : (c.opacity() / 25 + (c.opacity() < 0 ? 0 : 1)) * 25, c.hideHealth()));
        cameraControl(172, c -> "Health line: " + (c.hideHealth() ? "Hidden" : "Shown"),
                "Hide the scoreboard line under your own tag.",
                c -> new CameraPreferences(c.view(), c.offsetStep(), c.opacity(), !c.hideHealth()));
        addRenderableWidget(new SettingsButton("Reset defaults",left()+10,top()+199,85,18,b->{
             var defaults=PreviewPreferences.DEFAULT;
             scene=defaults.scene();
             saveFailed=!LevelColorsConfig.saveCamera(CameraPreferences.DEFAULT) || !LevelColorsConfig.savePreview(defaults);
             if(!saveFailed){draft=defaults;clearWidgets();init();}
         }));
         addRenderableWidget(new SettingsButton("Save preview", left() + panelWidth() - 90, top() + 199, 80, 18, button -> {
            saveFailed = !LevelColorsConfig.savePreview(new PreviewPreferences(first.getValue(), sample.getValue(), last.getValue(), scene));
            if (!saveFailed) minecraft.setScreenAndShow(parent);
        }));
        addRenderableWidget(new SettingsButton("Cancel", left() + panelWidth() - 148, top() + 199, 52, 18,
                button -> onClose()));
    }

    private void cameraControl(int y, Function<CameraPreferences, String> label, String hint,
                               UnaryOperator<CameraPreferences> change) {
        addRenderableWidget(new SettingsButton(label.apply(LevelColorsConfig.camera()), left() + 10, top() + y,
                panelWidth() - 20, 17, button -> {
            saveFailed = !LevelColorsConfig.saveCamera(change.apply(LevelColorsConfig.camera()));
            button.setMessage(Component.literal(label.apply(LevelColorsConfig.camera())));
        }));
        help(y, 17, hint + " Changes save immediately.");
    }

    private EditBox field(String label, String value, int y) {
        EditBox box = addRenderableWidget(new EditBox(font, left() + 72, top() + y, panelWidth() - 103, 16,
                Component.literal(label)));
        box.setMaxLength(80);
        box.setValue(value);
        help(y, 16, "Sample chat text. Saved with the Save preview button.");
        return box;
    }

    private void help(int y, int height, String hint) {
        if (children().getLast() instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
            widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(hint)));
        }
    }

    private String sceneLabel() { return "Preview backdrop: " + scene.label; }
    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 10, 308); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        graphics.text(font, getTitle(), x + 10, y + 10, text(), false);
        graphics.text(font, "Before", x + 10, y + 29, muted(), false);
        graphics.text(font, "Styled row", x + 10, y + 49, muted(), false);
        graphics.text(font, "After", x + 10, y + 69, muted(), false);
        if (saveFailed) graphics.text(font, "Save failed", x + 10, y + 204, error(), false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (!currentDraft().equals(LevelColorsConfig.preview())) confirmDiscard(()->minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
