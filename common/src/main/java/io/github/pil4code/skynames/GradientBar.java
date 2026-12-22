package io.github.pil4code.skynames;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class GradientBar {
    final List<Integer> colors;
    final List<Double> positions = new ArrayList<>();
    private int dragging = -1;
    private double pressX;
    private boolean moved;
    private int x, y, width;

    GradientBar(TextGradient initial) {
        colors = new ArrayList<>(initial.colors());
        for (int i = 0; i < colors.size(); i++) positions.add(initial.stopAt(i));
    }

    void layout(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = Math.max(2, width);
    }

    private int marker(int index) {
        return x + (int) Math.round(positions.get(index) * (width - 1));
    }

    void draw(GuiGraphicsExtractor g) {
        var gradient = gradient(TextGradient.Motion.STATIC, TextGradient.Speed.NORMAL, false);
        for (int i = 0; i < width; i++) {
            g.fill(x+i, y, x+i+1, y+10, 0xff000000 | gradient.sample((double) i / (width-1)));
        }
        for (int i = 0; i < colors.size(); i++) {
            int m = marker(i);
            g.fill(m-3, y+8, m+4, y+16, SettingsButton.text());
            g.fill(m-2, y+9, m+3, y+15, 0xff000000 | colors.get(i));
        }
    }

    TextGradient gradient(TextGradient.Motion motion, TextGradient.Speed speed, boolean reverse) {
        return new TextGradient(colors, motion, speed, reverse, positions);
    }

    boolean press(double mx, double my, int button) {
        if (my < y || my >= y+17 || mx < x-3 || mx > x+width+2 || (button != 0 && button != 1)) return false;
        int nearest = 0;
        for (int i = 1; i < colors.size(); i++) {
            if (Math.abs(mx-marker(i)) < Math.abs(mx-marker(nearest))) nearest = i;
        }
        if (Math.abs(mx-marker(nearest)) <= 4) {
            if (button == 1) remove(nearest);
            else {
                dragging = nearest;
                pressX = mx;
                moved = false;
            }
        } else if (button == 0 && colors.size() < TextGradient.MAX_COLORS) {
            double p = (mx-x)/(width-1);
            int index = 1;
            while (index < positions.size()-1 && positions.get(index) < p) index++;
            int color = gradient(TextGradient.Motion.STATIC, TextGradient.Speed.NORMAL, false).sample(p);
            positions.add(index,p);
            colors.add(index,color);
        }
        return true;
    }

    void remove(int index) {
        if (index > 0 && index < colors.size()-1) {
            colors.remove(index);
            positions.remove(index);
        }
    }

    boolean drag(double mx) {
        if (dragging < 0) return false;
        moved |= Math.abs(mx-pressX) >= 2;
        if (moved && dragging > 0 && dragging < positions.size()-1) {
            double lower = Math.nextUp(positions.get(dragging-1));
            double upper = Math.nextDown(positions.get(dragging+1));
            if (lower <= upper) positions.set(dragging, Math.clamp((mx-x)/(width-1),lower,upper));
        }
        return true;
    }

    boolean release(IntConsumer edit) {
        if (dragging < 0) return false;
        int index = dragging;
        dragging = -1;
        if (!moved) edit.accept(index);
        return true;
    }
}
