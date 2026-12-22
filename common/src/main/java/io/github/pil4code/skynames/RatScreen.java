package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class RatScreen extends Screen {
    static final Identifier CHEESE = Identifier.fromNamespaceAndPath("skynames", "textures/gui/cheese.png");
    private record LogLine(int at, String text) {}

    private static final LogLine[] LOG = {
            new LogLine(0, "> scan cheese.local"),
            new LogLine(460, "[ .... ] Waiting for a squeak"),
            new LogLine(1130, "[ OK ] Found the cheese mainframe"),
            new LogLine(1190, "> sudo squeak --very-loud"),
            new LogLine(1260, "[ OK ] Accepted by Rat Authentication"),
            new LogLine(1320, "> mount /dev/cheddar"),
            new LogLine(1380, "> list vault/"),
            new LogLine(1480, "  gruyere.bin   crumbs.log   definitely_safe"),
            new LogLine(1820, "> decode vault.key"),
            new LogLine(2850, "[ ERROR ] Password was also cheese"),
            new LogLine(2930, "> deploy emergency crumbs"),
            new LogLine(2990, "> hide evidence --under-couch"),
            new LogLine(3050, "[ OK ] Couch has been compromised"),
            new LogLine(3320, "> retrieve cheese"),
            new LogLine(3820, "[ WARN ] Cat detected. Remaining very still."),
            new LogLine(5170, "[ OK ] Cat fell asleep"),
            new LogLine(5240, "> scurry --full-speed"),
            new LogLine(5840, "[ OK ] Cheese acquired"),
            new LogLine(5950, "[ DONE ] 0 files stolen. 1 snack eaten.")
    };
    private final Screen parent;
    private long started = System.nanoTime();
    private SettingsButton arcade;

    RatScreen(Screen parent) {
        super(Component.literal("Rat Terminal"));
        this.parent = parent;
    }

    private long elapsed() {
        return (System.nanoTime() - started) / 1_000_000;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(268, width - 16);
        int x = (width - panelWidth) / 2;
        int y = Math.max(8, (height - 153) / 2);
        arcade = addRenderableWidget(new SettingsButton("Play Squeak.exe", x + panelWidth - 124, y + 135, 124, 18,
                button -> minecraft.setScreenAndShow(new FirewallScreen(this))));
        arcade.visible = elapsed() >= 5950;
    }

    @Override
    public void tick() {
        arcade.visible = elapsed() >= 5950;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF08130D);
        int panelWidth = Math.min(268, width - 16);
        int x = (width - panelWidth) / 2;
        int y = Math.max(8, (height - 153) / 2);
        graphics.text(font, "RAT TERMINAL", x, y, 0xFF8DFF98, false);
        long elapsed = elapsed();
        int count = 0;
        while (count < LOG.length && elapsed >= LOG[count].at()) {
            count++;
        }
        int first = Math.max(0, count - 9);
        graphics.enableScissor(x, y + 15, x + panelWidth, y + 108);
        for (int i = first; i < count; i++) {
            graphics.text(font, LOG[i].text(), x, y + 18 + (i - first) * 10, 0xFFB7EBC1, false);
        }
        graphics.disableScissor();
        int travel = panelWidth - 36;
        double progress = elapsed < 3820 ? 0.78 * elapsed / 3820
                : elapsed < 5170 ? 0.78 : Math.min(1.0, 0.78 + 0.22 * (elapsed - 5170) / 670);
        double position = travel * progress;
        boolean waiting = elapsed >= 3820 && elapsed < 5170;
        double hop = waiting || position >= travel ? 0 : (3 * Math.abs(Math.sin(elapsed / 54.0)));
        graphics.fill(x, y + 121, x + travel + 18, y + 125, 0xFF234C32);
        graphics.fill(x, y + 121, x + (int) position + 9, y + 125, 0xFF8DFF98);
        if (position < travel) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, CHEESE, x + travel + 18, y + 112, 0, 0, 18, 18, 18, 18);
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) (x + position), (float) (y + 110 - hop));
        graphics.blit(RenderPipelines.GUI_TEXTURED, SkyNamesSettingsScreen.RAT, 0, 0, 0, 0, 18, 18, 18, 18);
        graphics.pose().popMatrix();
        graphics.text(font, elapsed < 5950 ? "Space to skip · Esc to return" : "Esc to return", x, y + 141, 0xFF91B499, false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE && elapsed() < 5950) {
            started -= (5950 - elapsed()) * 1_000_000;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
