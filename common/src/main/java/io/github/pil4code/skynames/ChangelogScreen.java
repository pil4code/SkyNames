package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/** What changed in this version and the ones before. Opens by itself once after an update. */
final class ChangelogScreen extends Screen {
    private record Row(FormattedCharSequence text, Changelog.Kind kind, boolean first, int y) {}
    private final Screen parent;
    private List<Row> rows = List.of();
    private double scroll, shown;
    private int total;
    private long last;
    private boolean dragging;

    ChangelogScreen(Screen parent) {
        super(Component.literal("What's new in SkyNames"));
        this.parent = parent;
    }

    private int w() { return Math.min(420, width - 10); }
    private int h() { return Math.min(320, height - 10); }
    private int x() { return (width - w()) / 2; }
    private int y() { return (height - h()) / 2; }
    private int listTop() { return y() + 27; }
    private int listBottom() { return y() + h() - 30; }
    private int most() { return Math.max(0, total - (listBottom() - listTop())); }

    @Override public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        super.extractBackground(g, mouseX, mouseY, tick);
        Snow.draw(g, width, height);
    }

    @Override protected void init() {
        var list = new ArrayList<Row>();
        int top = 6;
        for (var line : Changelog.LINES) {
            boolean point = line.kind() == Changelog.Kind.POINT;
            if (!list.isEmpty()) top += line.kind() == Changelog.Kind.VERSION ? 14 : point ? 3 : 8;
            boolean first = true;
            for (var part : font.split(Component.literal(line.text()), w() - (point ? 46 : 34))) {
                list.add(new Row(part, line.kind(), first, top));
                first = false;
                top += 10;
            }
            if (line.kind() == Changelog.Kind.VERSION) top += 4;
        }
        rows = list;
        total = top + 6;
        scroll = Math.clamp(scroll, 0, most());
        shown = scroll;
        addRenderableWidget(new SettingsButton("Got it", x() + w() - 66, y() + h() - 24, 58, 18, button -> onClose())).setSelected(true);
    }

    private void scroll(double by) { scroll = Math.clamp(scroll + by, 0, most()); }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double up) {
        scroll(-up * 28);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case GLFW.GLFW_KEY_DOWN -> scroll(28);
            case GLFW.GLFW_KEY_UP -> scroll(-28);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scroll(listBottom() - listTop() - 20);
            case GLFW.GLFW_KEY_PAGE_UP -> scroll(20 - listBottom() + listTop());
            case GLFW.GLFW_KEY_HOME -> scroll(-total);
            case GLFW.GLFW_KEY_END -> scroll(total);
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    private void drag(double mouseY) {
        int track = listBottom() - listTop();
        scroll = Math.clamp((mouseY - listTop()) / track * total - track / 2.0, 0, most());
        shown = scroll;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == 0 && most() > 0 && event.x() >= x() + w() - 14 && event.x() < x() + w() - 2
                && event.y() >= listTop() && event.y() < listBottom()) {
            dragging = true;
            drag(event.y());
            return true;
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double byX, double byY) {
        if (!dragging) return super.mouseDragged(event, byX, byY);
        drag(event.y());
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        long now = System.nanoTime();
        double seconds = last == 0 ? 0 : Math.min(0.1, (now - last) / 1e9);
        last = now;
        shown = LevelColorsConfig.reducedMotion() ? scroll : scroll + (shown - scroll) * Math.exp(-seconds * 18);
        int x = x(), y = y(), right = x + w();
        g.fill(x, y, right, y + h(), shell());
        g.text(font, getTitle(), x + 10, y + 10, text(), false);
        g.fill(x + 6, listTop(), right - 6, listBottom(), panel());
        g.enableScissor(x + 6, listTop(), right - 6, listBottom());
        g.pose().pushMatrix();
        g.pose().translate(0, (float) (listTop() - shown));
        for (Row row : rows) {
            if (row.y() + 12 < shown || row.y() > shown + listBottom() - listTop()) continue;
            switch (row.kind()) {
                case VERSION -> {
                    g.text(font, row.text(), x + 14, row.y(), accentText(), false);
                    g.fill(x + 14, row.y() + 10, right - 18, row.y() + 11, input());
                }
                case HEADING -> g.text(font, row.text(), x + 14, row.y(), text(), false);
                case POINT -> {
                    if (row.first()) g.fill(x + 17, row.y() + 3, x + 19, row.y() + 5, accentText());
                    g.text(font, row.text(), x + 25, row.y(), muted(), false);
                }
            }
        }
        g.pose().popMatrix();
        g.disableScissor();
        if (most() > 0) {
            int track = listBottom() - listTop(), thumb = Math.max(14, track * track / total);
            int at = listTop() + (int) ((track - thumb) * shown / most());
            g.fill(right - 9, at, right - 7, at + thumb, muted());
        }
        g.text(font, w() < 400 ? "Find this again in Settings" : "Find this again in Settings, or with /skynames changelog", x + 10, y + h() - 19, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() {
        if (!Changelog.latest().equals(LevelColorsConfig.changelogSeen())) LevelColorsConfig.saveChangelogSeen(Changelog.latest());
        minecraft.setScreenAndShow(parent);
    }
}
