package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Random;

final class FirewallScreen extends Screen {
    private enum Kind { WALL, SCANNER, CHEESE }
    private record Item(double x, int width, int low, int high, Kind kind) {}

    private static final int RAT_X = 36;
    private static final int RAT_WIDTH = 13;
    private final Screen parent;
    private final Random random = new Random();
    private final ArrayDeque<Item> track = new ArrayDeque<>();
    private double distance, previousDistance, lift, previousLift, velocity, nextSpawn;
    private int cheese;
    private boolean running, lost, duck, jumpHeld, saveFailed;

    FirewallScreen(Screen parent) {
        super(Component.literal("Squeak.exe"));
        this.parent = parent;
        reset();
    }

    @Override
    public void tick() {
        if (!running || lost) return;
        previousDistance = distance;
        previousLift = lift;
        double speed = Math.min(9.8, 3.5 + distance / 1900);
        distance += speed;
        if (lift > 0 || velocity > 0) {
            lift = Math.max(0, lift + velocity);
            velocity = lift == 0 ? 0 : velocity - (duck ? 1.5 : jumpHeld ? 0.60 : 1.0);
        }
        while (nextSpawn < distance + 350) spawn(speed);
        while (!track.isEmpty() && track.getFirst().x() + track.getFirst().width() < previousDistance + RAT_X - 45) {
            track.removeFirst();
        }
        int body = duck && lift == 0 ? 7 : 15;
        var items = track.iterator();
        while (items.hasNext()) {
            Item item = items.next();
            if (item.x() >= distance + RAT_X + RAT_WIDTH || item.x() + item.width() <= previousDistance + RAT_X
                    || lift >= item.high() || lift + body <= item.low()) continue;
            if (item.kind() == Kind.CHEESE) {
                items.remove();
                cheese++;
            } else {
                lost = true;
                saveBest();
                return;
            }
        }
    }

    private void spawn(double speed) {
        boolean scanner = nextSpawn > 400 && random.nextInt(4) == 0;
        int wallWidth = nextSpawn > 700 && random.nextInt(3) == 0 ? 25 : 13;
        if (random.nextInt(3) != 0) {
            int packetHeight = scanner || random.nextBoolean() ? 3 : 21;
            track.addLast(new Item(nextSpawn - 45, 10, packetHeight, packetHeight + 10, Kind.CHEESE));
        }
        track.addLast(scanner ? new Item(nextSpawn, 19, 10, 43, Kind.SCANNER)
                : new Item(nextSpawn, wallWidth, 0, 13 + random.nextInt(5), Kind.WALL));
        nextSpawn += Math.max(112, speed * 25) + random.nextInt(78);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_R) {
            saveBest();
            reset();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_S) {
            duck = true;
            if (lift > 0) velocity = Math.min(velocity, -3.0);
            return true;
        }
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_UP) {
            if (jumpHeld) return true;
            if (lost) {
                saveBest();
                reset();
            }
            jumpHeld = true;
            if (!running) running = true;
            else if (lift == 0 && velocity == 0 && !duck) velocity = 6.8;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_S) {
            duck = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_UP) {
            jumpHeld = false;
            return true;
        }
        return super.keyReleased(event);
    }

    private void reset() {
        distance = previousDistance = lift = previousLift = velocity = 0;
        nextSpawn = 217;
        cheese = 0;
        running = lost = duck = jumpHeld = false;
        track.clear();
        while (nextSpawn < 350) spawn(3.5);
    }

    private int score() { return (int) (distance / 7) + cheese * 25; }

    private void saveBest() {
        if (running) saveFailed = !LevelColorsConfig.saveCheeseProtocolBest(score());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int w = Math.min(320, width - 16), left = (width - w) / 2;
        int top = Math.max(4, (height - 151) / 2), floor = top + 100;
        double alpha = lost ? 1 : Math.clamp(partialTick, 0f, 1f);
        double camera = previousDistance + (distance - previousDistance) * alpha;
        double visualLift = previousLift + (lift - previousLift) * alpha;
        boolean night = ((int) (distance / 1600) & 1) != 0;
        graphics.fill(left, top, left + w, top + 151, night ? 0xFF101322 : 0xFF08130D);
        graphics.text(font, getTitle(), left + 10, top + 9, 0xFF8DFF98, false);
        graphics.text(font, "Score " + score() + "   Best " + Math.max(score(), LevelColorsConfig.cheeseProtocolBest())
                + "   Cheese " + cheese, left + 10, top + 25, 0xFFB7EBC1, false);
        graphics.enableScissor(left + 8, top + 40, left + w - 8, floor + 3);
        graphics.fill(left + 8, top + 40, left + w - 8, floor + 3, night ? 0xFF1A223C : 0xFF102419);
        for (int x = 0; x < w + 25; x += 24) {
            int grid = left + x - (int) (camera / 3 % 24);
            graphics.fill(grid, floor - 2, grid + 10, floor, night ? 0xFF55638D : 0xFF387148);
        }
        graphics.fill(left + 8, floor, left + w - 8, floor + 2, 0xFF4A9C63);
        for (Item item : track) {
            int x = left + (int) Math.round(item.x() - camera);
            if (item.kind() == Kind.CHEESE) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, RatScreen.CHEESE, x, floor - item.high(),
                        0, 0, 10, 10, 18, 18, 18, 18);
            } else {
                int color = item.kind() == Kind.SCANNER ? 0xFFB76CF2 : 0xFFE87469;
                graphics.fill(x, floor - item.high(), x + item.width(), floor - item.low(), color);
                graphics.outline(x + 2, floor - item.high() + 2, item.width() - 4, item.high() - item.low() - 4, 0x6030182E);
            }
        }
        int size = duck && lift == 0 ? 8 : 16;
        int stride = running && !lost && lift == 0 && !duck && (int) (camera / 7) % 2 == 0 ? 1 : 0;
        graphics.blit(RenderPipelines.GUI_TEXTURED, SkyNamesSettingsScreen.RAT,
                left + RAT_X, floor - size - (int) Math.round(visualLift) - stride, 0, 0, 16, size, 18, 18, 18, 18);
        graphics.disableScissor();
        String status = saveFailed ? "Could not save the high score."
                : lost ? "Connection lost. Space to reconnect."
                : running ? "Jump firewalls. Duck under scanners." : "Press Space to connect.";
        graphics.text(font, status, left + 10, top + 112, 0xFFB7EBC1, false);
        graphics.text(font, "Space jump · Down duck · R reset · Esc back", left + 10, top + 130, 0xFF91B499, false);
    }

    @Override
    public void onClose() {
        saveBest();
        minecraft.setScreenAndShow(parent);
    }
}
