package io.github.pil4code.skynames;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

final class EditorControls {
    enum Kind { PRIMARY, SECONDARY, DANGER, ICON }

    static SettingsButton action(String label, String hint, Kind kind, int x, int y, int w, int h, Runnable run) {
        var button = new SettingsButton(label, x, y, w, h, ignored -> run.run()) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                super.extractContents(g, mx, my, tick);
                if (kind == Kind.DANGER) g.fill(getX(), getY()+2, getX()+2, getY()+getHeight()-2, error());
            }
        };
        button.setSelected(kind == Kind.PRIMARY);
        if (!hint.isEmpty()) button.setTooltip(Tooltip.create(Component.literal(hint)));
        return button;
    }

    static SettingsButton toggle(String label, boolean initial, int x, int y, int w, int h, Consumer<Boolean> update) {
        var toggle = new SettingsButton(label, x, y, w, h, clicked -> {
            SettingsButton b = (SettingsButton) clicked;
            b.setSelected(!b.isSelected());
            b.setMessage(Component.literal(label + (b.isSelected() ? " on" : " off")));
            update.accept(b.isSelected());
        }) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                int left = getX(), top = getY(), right = left + getWidth(), mid = top + getHeight()/2;
                var theme = LevelColorsConfig.theme();
                g.fill(left, top, right, top+getHeight(), isHoveredOrFocused() ? theme.hover : theme.button);
                g.text(Minecraft.getInstance().font, label, left+5, mid-4, text(), false);
                g.fill(right-25, mid-5, right-4, mid+5, isSelected() ? accent() : input());
                if (theme == EditorTheme.LIGHT) g.outline(right-25, mid-5, 21, 10, 0xFF738697);
                int knob = right - (isSelected() ? 13 : 24);
                g.fill(knob, mid-4, knob+8, mid+4, isSelected() ? theme.selectedText : muted());
                if (isFocused()) g.outline(left,top,getWidth(),getHeight(),accent());
            }
        };
        toggle.setSelected(initial);
        toggle.setMessage(Component.literal(label + (initial ? " on" : " off")));
        return toggle;
    }

    static void segments(List<String> labels, int selected, int x, int y, int width, int height,
                         Consumer<SettingsButton> add, IntConsumer select) {
        for (int i = 0; i < labels.size(); i++) {
            int index = i, left = x + i*width/labels.size();
            var option = new SettingsButton(labels.get(i), left, y, x+(i+1)*width/labels.size()-left-1,
                    height, b -> select.accept(index));
            option.setSelected(i == selected);
            add.accept(option);
        }
    }

    /** Switches what is shown below. Drawn as underlined text so it does not look like a choice. */
    static void tabs(List<String> labels, int selected, int x, int y, int width, int height,
                     Consumer<SettingsButton> add, IntConsumer select) {
        for (int i = 0; i < labels.size(); i++) {
            int index = i, left = x + i*width/labels.size();
            var tab = new SettingsButton(labels.get(i), left, y, x+(i+1)*width/labels.size()-left, height, b -> select.accept(index)) {
                @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                    var font = Minecraft.getInstance().font;
                    if (isHoveredOrFocused()) g.fill(getX(), getY(), getRight(), getBottom()-1, LevelColorsConfig.theme().button);
                    g.fill(getX(), getBottom()-(isSelected() ? 2 : 1), getRight(), getBottom(), isSelected() ? text() : LevelColorsConfig.theme().hover);
                    g.text(font, getMessage(), getX()+(getWidth()-font.width(getMessage()))/2, getY()+(getHeight()-9)/2, isSelected() ? text() : muted(), false);
                }
            };
            tab.setSelected(i == selected);
            add.accept(tab);
        }
    }

    static AbstractSliderButton slider(String label, String unit, int max, int initial, int x, int y,
                                       int w, int h, IntConsumer change) {
        return new AbstractSliderButton(x,y,w,h,Component.literal(label+" "+initial+unit),initial/(double)max) {
            private int amount() { return (int)Math.round(value*max); }
            protected void updateMessage() { setMessage(Component.literal(label+" "+amount()+unit)); }
            protected void applyValue() { change.accept(amount()); }
        };
    }

    static void card(GuiGraphicsExtractor g, String heading, int x, int y, int width, int height) {
        var theme = LevelColorsConfig.theme();
        g.fill(x,y,x+width,y+height,theme.panel);
        g.text(Minecraft.getInstance().font,heading,x+EditorTheme.padding(),y+EditorTheme.gap(),theme.text,false);
    }

    static final class Toast {
        private String message = "";
        private boolean success;
        private long until;
        void show(String message, boolean success) {
            this.message = message;
            this.success = success;
            until = System.nanoTime() / 1_000_000L+3000;
        }
        void draw(GuiGraphicsExtractor g, int center, int bottom) {
            if (System.nanoTime() / 1_000_000L >= until) return;
            var font = Minecraft.getInstance().font;
            int left = center-font.width(message)/2;
            g.fill(left-5,bottom-15,center+(center-left)+5,bottom,SettingsButton.input());
            g.text(font,message,left,bottom-11,success ? SettingsButton.accentText() : SettingsButton.error(),false);
        }
    }
}
