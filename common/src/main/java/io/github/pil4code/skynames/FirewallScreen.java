package io.github.pil4code.skynames;

import io.github.pil4code.skynames.SqueakGame.Item;
import io.github.pil4code.skynames.SqueakGame.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** Squeak.exe. Runs on the real clock, once per frame, because screens only tick 20 times a second. */
final class FirewallScreen extends Screen {
    private static final Identifier RATS = Identifier.fromNamespaceAndPath("skynames", "textures/gui/squeak_rat.png");
    private static final Identifier CAT = Identifier.fromNamespaceAndPath("skynames", "textures/gui/squeak_cat.png");
    private static final int W = SqueakGame.FIELD, H = 200, FLOOR = 158;

    private record Zone(String name, int top, int bottom, int far, int near, int ground, int line) {}
    private static final Zone[] ZONES = {
            new Zone("MAINFRAME", 0x04120C, 0x0E3A28, 0x0C2A1D, 0x123F2B, 0x0A2117, 0x4CFF9B),
            new Zone("NEON ALLEY", 0x12041F, 0x4A1058, 0x27093A, 0x3C0F55, 0x1B0729, 0xFF4FD8),
            new Zone("DEEP WEB", 0x020A1E, 0x0B3C66, 0x07203F, 0x0C335C, 0x061830, 0x4FC8FF),
            new Zone("OVERHEATED", 0x1C0604, 0x7A2A0C, 0x3A0F08, 0x5A1B0B, 0x260A06, 0xFF9A3D),
            new Zone("CHEDDAR CORE", 0x241400, 0xA86A08, 0x4A2C02, 0x6E4405, 0x301C02, 0xFFE066)};
    private record Skin(String name, int score) {}
    private static final Skin[] SKINS = {new Skin("Street rat", 0), new Skin("Cheddar", 1500), new Skin("Ninja", 4000),
            new Skin("Ghost", 8000), new Skin("Neon", 15000)};
    private static final String CODE = "01<>/{}$#";

    private static final class Spark {
        double x, y, vx, vy, life;
        final double full;
        final int color, size;
        final String text;
        Spark(double x, double y, double vx, double vy, double life, int color, int size, String text) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.life = full = life;
            this.color = color; this.size = size; this.text = text;
        }
    }

    private static boolean muted;
    private final Screen parent;
    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();
    private SqueakGame game;
    private boolean running, paused, saveFailed, skinFailed, record;
    private boolean keyJump, mouseJump, keyDuck, mouseDuck;
    /** Keys that are down now, because Minecraft reports a held key again and again. */
    private final java.util.Set<Integer> down = new java.util.HashSet<>();
    private int startBest, skin;
    private long last;
    private double clock, shake, squash, deadFor, banner, zoneBlend = 1, catX = 60, catMouth, catGone;
    private String bannerText = "";
    private GuiGraphicsExtractor g;

    FirewallScreen(Screen parent) {
        super(Component.literal("Squeak.exe"));
        this.parent = parent;
        skin = Math.clamp(LevelColorsConfig.squeakSkin(), 0, SKINS.length - 1);
        if (!unlocked(skin)) skin = 0;
        reset();
    }

    private void reset() {
        game = new SqueakGame(random.nextLong());
        startBest = LevelColorsConfig.cheeseProtocolBest();
        running = paused = record = false;
        deadFor = banner = shake = squash = catMouth = catGone = 0;
        catX = 60;
        zoneBlend = 1;
        sparks.clear();
        hold();
    }

    /** Keys and mouse buttons count together, and carry over into a new game. */
    private void hold() {
        game.duck = keyDuck || mouseDuck;
        if (keyJump || mouseJump) game.held = true;
        else game.release();
    }

    private static boolean unlocked(int skin) { return LevelColorsConfig.cheeseProtocolBest() >= SKINS[skin].score(); }
    private boolean calm() { return LevelColorsConfig.reducedMotion(); }

    // Input

    private void jump() {
        if (paused) paused = false;
        else if (game.lost) {
            // The key that was meant as a jump should not skip the result.
            if (deadFor > 0.5) {
                reset();
                running = true;
            }
        } else if (!running) running = true;
        else game.press();
    }

    @Override public boolean keyPressed(KeyEvent event) {
        boolean fresh = down.add(event.key());
        switch (event.key()) {
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> {
                if (fresh) jump();
                keyJump = true;
            }
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> keyDuck = true;
            case GLFW.GLFW_KEY_R -> {
                if (fresh) {
                    saveBest();
                    reset();
                    running = true;
                }
            }
            case GLFW.GLFW_KEY_P -> { if (fresh) paused = running && !game.lost && !paused; }
            case GLFW.GLFW_KEY_M -> muted ^= fresh;
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> { if (fresh) changeSkin(-1); }
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> { if (fresh) changeSkin(1); }
            default -> { return super.keyPressed(event); }
        }
        hold();
        return true;
    }

    @Override public boolean keyReleased(KeyEvent event) {
        down.remove(event.key());
        switch (event.key()) {
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> keyJump = false;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> keyDuck = false;
            default -> { return super.keyReleased(event); }
        }
        hold();
        return true;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == 1) mouseDuck = true;
        else if (event.button() == 0) {
            jump();
            mouseJump = true;
        }
        hold();
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 1) mouseDuck = false;
        else if (event.button() == 0) mouseJump = false;
        hold();
        return true;
    }

    private void changeSkin(int by) {
        if (running && !game.lost) return;
        do skin = Math.floorMod(skin + by, SKINS.length); while (!unlocked(skin));
        skinFailed = !LevelColorsConfig.saveSqueakSkin(skin);
        sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.2f);
    }

    private void saveBest() {
        if (running) saveFailed = !LevelColorsConfig.saveCheeseProtocolBest(game.score());
    }

    /** Also when the server closes the screen. */
    @Override public void removed() { saveBest(); }

    @Override public void onClose() {
        minecraft.setScreenAndShow(parent);
    }

    // Time

    private void advance() {
        long now = System.nanoTime();
        // After a freeze the game goes on where it was instead of jumping ahead.
        double seconds = last == 0 ? 0 : Math.min((now - last) / 1e9, 0.1);
        last = now;
        run(seconds);
    }

    /** One frame. Separate from the clock so it can be tested. */
    void run(double seconds) {
        if (!minecraft.isWindowActive()) {
            // Releases are not reported while another window is in front.
            keyJump = mouseJump = keyDuck = mouseDuck = false;
            down.clear();
            hold();
            if (running && !game.lost) paused = true;
        }
        if (paused) return;
        clock += seconds;
        if (running && !game.lost) {
            game.advance(seconds);
            for (var event : game.events) happened(event);
            game.events.clear();
            if (!record && startBest > 0 && game.score() > startBest) {
                record = true;
                announce("NEW BEST!");
            }
            if (game.sudo > 0 && !calm()) spark(SqueakGame.RAT_X, game.lift + random.nextInt(13), -90, 0, 0.35, 0xFFE066, 2);
        } else if (game.lost) deadFor += seconds;
        shake = Math.max(0, shake - seconds * 2.6);
        squash *= Math.exp(-seconds * 13);
        banner = Math.max(0, banner - seconds);
        zoneBlend = Math.min(1, zoneBlend + seconds / 1.4);
        catMouth = Math.max(0, catMouth - seconds);
        catGone = Math.max(0, catGone - seconds);
        double catTo = game.cat || catGone > 0.6 ? 0 : 60;
        catX += (catTo - catX) * (1 - Math.exp(-seconds * 6));
        for (var iterator = sparks.iterator(); iterator.hasNext();) {
            Spark spark = iterator.next();
            spark.life -= seconds;
            if (spark.life <= 0) iterator.remove();
            else {
                spark.x += spark.vx * seconds;
                spark.y += spark.vy * seconds;
                if (spark.text == null) spark.vy -= 260 * seconds;
                if (spark.text == null && spark.y < 1) {
                    spark.y = 1;
                    spark.vy = Math.abs(spark.vy) * 0.4;
                }
            }
        }
    }

    private void happened(SqueakGame.Event event) {
        double x = event.x(), y = event.y();
        switch (event.what()) {
            case JUMP -> {
                squash = -0.28;
                burst(x, 1, 4, 40, 0xB8C8D0);
                sound(SoundEvents.BAT_TAKEOFF, 1.9f, 0.08f);
            }
            case SECOND_JUMP -> {
                squash = -0.35;
                burst(x, y, 8, 70, 0x9FE8FF);
                sound(SoundEvents.BAT_TAKEOFF, 2f, 0.12f);
            }
            case LAND -> {
                squash = Math.min(0.4, event.value() / 900.0);
                burst(x, 1, 3, 35, 0xB8C8D0);
            }
            case CHEESE -> {
                burst(x, y, 5, 60, 0xFFD23F);
                // Each piece in a streak sounds a little higher.
                sound(SoundEvents.NOTE_BLOCK_BIT.value(), (float) Math.min(2, 0.9 + game.streak * 0.045), 0.22f);
            }
            case GOLD -> {
                burst(x, y, 18, 110, 0xFFF3A0);
                word("+" + event.value(), x, y + 12, 0xFFE066);
                sound(SoundEvents.PLAYER_LEVELUP, 1.8f, 0.25f);
            }
            case COMBO -> {
                word("x" + event.value() + "!", x, y, 0xFF8AE2);
                sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.9f + event.value() * 0.18f, 0.4f);
            }
            case POWER -> {
                burst(x, y, 14, 100, 0x9FE8FF);
                word(powerName(Kind.values()[event.value()]), SqueakGame.RAT_X + 10, game.lift + 24, 0x9FE8FF);
                sound(SoundEvents.BEACON_POWER_SELECT, 1.6f, 0.35f);
            }
            case SHIELD_LOST -> {
                shake = 0.6;
                burst(x, y, 20, 130, 0x5FB4FF);
                word("Blocked!", SqueakGame.RAT_X + 10, game.lift + 24, 0x9FD4FF);
                sound(SoundEvents.SHIELD_BREAK.value(), 1.2f, 0.4f);
            }
            case SMASH -> {
                shake = Math.max(shake, 0.4);
                burst(x, y, 16, 170, 0xFF7A6A);
                word("+" + event.value(), x, y + 14, 0xFFE066);
                sound(SoundEvents.ITEM_BREAK.value(), 0.9f, 0.3f);
            }
            case CLOSE -> {
                word("Close! +15", x, y, 0xC9FFDF);
                sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.7f, 0.3f);
            }
            case CAT_ARRIVES -> {
                announce("CAT DETECTED");
                sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.6f);
            }
            case CAT_WARNS -> sound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.8f, 0.2f);
            case CAT_THROWS -> {
                catMouth = 0.3;
                sound(SoundEvents.NOTE_BLOCK_SNARE.value(), 0.7f, 0.4f);
            }
            case CAT_SLEEPS -> {
                catGone = 2.2;
                announce("CAT FELL ASLEEP  +" + event.value());
                sound(SoundEvents.PLAYER_LEVELUP, 1.3f, 0.3f);
            }
            case ZONE -> {
                zoneBlend = 0;
                announce(ZONES[event.value() % ZONES.length].name());
                sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.4f);
            }
            case LOST -> {
                shake = 1;
                deadFor = 0;
                burst(x, y, 34, 190, 0xFF6A5C);
                burst(x, y, 12, 110, 0xFFFFFF);
                saveBest();
                sound(SoundEvents.BEACON_DEACTIVATE, 1.5f, 0.5f);
            }
        }
    }

    private static String powerName(Kind kind) {
        return switch (kind) {
            case SHIELD -> "VPN: blocks one hit";
            case MAGNET -> "Cheese magnet";
            case SLOW -> "Lag switch";
            default -> "SUDO: smash everything";
        };
    }
    private void announce(String text) {
        bannerText = text;
        banner = 2;
    }
    private void spark(double x, double y, double vx, double vy, double life, int color, int size) {
        if (sparks.size() < 220) sparks.add(new Spark(x, y, vx, vy, life, color, size, null));
    }
    private void burst(double x, double y, int count, double force, int color) {
        for (int index = 0; index < (calm() ? count / 3 : count); index++) {
            double angle = random.nextDouble() * Math.PI * 2, speed = force * (0.3 + random.nextDouble() * 0.7);
            spark(x, y, Math.cos(angle) * speed - 40, Math.sin(angle) * speed + force * 0.4, 0.35 + random.nextDouble() * 0.4, color, random.nextInt(3) == 0 ? 3 : 2);
        }
    }
    private void word(String text, double x, double y, int color) { sparks.add(new Spark(x, y, 0, 26, 0.9, color, 0, text)); }
    private void sound(SoundEvent event, float pitch, float volume) {
        if (!muted) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    // Drawing. The field is always 400 by 200 and is enlarged to fit.

    private double scale() {
        double fit = Math.min((width - 8) / (double) W, (height - 8) / (double) H);
        // Whole screen pixels per field pixel keep the art even.
        double gui = minecraft.getWindow() == null ? 1 : minecraft.getWindow().getGuiScale();
        double whole = Math.floor(fit * gui) / gui;
        return whole > 0 ? whole : fit;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float ignoredTime) {
        g = graphics;
        advance();
        draw();
    }

    private void draw() {
        double scale = scale();
        g.fill(0, 0, width, height, 0xE8050608);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(Math.round((width - W * scale) / 2), Math.round((height - H * scale) / 2));
        pose.scale((float) scale, (float) scale);
        g.fill(-2, -2, W + 2, H + 2, 0xFF000000 | mix(z -> z.line(), 0.55));
        g.enableScissor(0, 0, W, H);
        pose.pushMatrix();
        if (shake > 0 && !calm()) {
            pose.translate((float) (Math.sin(clock * 71) * shake * 5), (float) (Math.cos(clock * 83) * shake * 4));
        }
        background();
        for (Item item : game.items) item(item);
        cat();
        rat();
        sparks();
        pose.popMatrix();
        if (!calm()) for (int y = 0; y < H; y += 3) g.fill(0, y, W, y + 1, 0x12000000);
        hud();
        if (paused) message("PAUSED", "Space or click to go on", null);
        else if (game.lost) lost();
        else if (!running) title();
        g.disableScissor();
        pose.popMatrix();
    }

    private int mix(java.util.function.ToIntFunction<Zone> color, double brightness) {
        int now = color.applyAsInt(ZONES[game.zone() % ZONES.length]);
        int before = color.applyAsInt(ZONES[Math.max(0, game.zone() - 1) % ZONES.length]);
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            double value = ((before >> shift & 255) * (1 - zoneBlend) + (now >> shift & 255) * zoneBlend) * brightness;
            result |= (int) Math.min(255, value) << shift;
        }
        return result;
    }
    private static int fade(int rgb, double alpha) { return (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb & 0xFFFFFF; }

    /** A rectangle at any position, not only whole pixels, so slow things glide too. */
    private void box(double x, double y, int w, int h, int color) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.fill(0, 0, w, h, color);
        g.pose().popMatrix();
    }
    private void picture(Identifier image, double x, double y, int u, int v, int w, int h, int imageW, int imageH) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.blit(RenderPipelines.GUI_TEXTURED, image, 0, 0, u, v, w, h, imageW, imageH);
        g.pose().popMatrix();
    }
    private static int hash(int value) {
        value *= 0x9E3779B1;
        return (value ^ value >>> 15) & 0x7FFFFFFF;
    }

    private void background() {
        int line = mix(Zone::line, 1);
        g.fillGradient(-8, -8, W + 8, FLOOR, 0xFF000000 | mix(Zone::top, 1), 0xFF000000 | mix(Zone::bottom, 1));
        // Falling code
        for (int column = 0; column < 22; column++) {
            int seed = hash(column + 7);
            double fall = (clock * (14 + seed % 22) + seed % 200) % 200 - 30;
            for (int row = 0; row < 5; row++) {
                double y = fall - row * 10;
                if (y < 0 || y > 120) continue;
                char symbol = CODE.charAt(hash(column * 31 + row + (int) (clock * 3 + seed % 9)) % 9);
                g.pose().pushMatrix();
                g.pose().translate((float) (column * 19 + seed % 9), (float) y);
                g.text(font, String.valueOf(symbol), 0, 0, fade(line, 0.26 - row * 0.045), false);
                g.pose().popMatrix();
            }
        }
        towers(0.12, 34, 46, 58, 0xFF000000 | mix(Zone::far, 1), line, 0.35);
        towers(0.32, 46, 24, 42, 0xFF000000 | mix(Zone::near, 1), line, 0.8);
        // Floor
        g.fill(-8, FLOOR, W + 8, H + 8, 0xFF000000 | mix(Zone::ground, 1));
        g.fill(-8, FLOOR, W + 8, FLOOR + 2, 0xFF000000 | line);
        g.fill(-8, FLOOR + 2, W + 8, FLOOR + 4, fade(line, 0.3));
        for (int row = 0; row < 3; row++) {
            // Nearer rows pass faster, which gives the floor depth.
            double gap = 40 + row * 22, y = FLOOR + 9 + row * 11, shift = game.distance * (1 + row * 0.35) % gap;
            for (double x = -shift; x < W; x += gap) box(x, y, 14 + row * 9, 2, fade(line, 0.13 + row * 0.07));
        }
        if (game.sudo > 0 && !calm()) {
            for (int index = 0; index < 14; index++) {
                double x = W + 60 - (clock * (520 + hash(index) % 260) + hash(index * 3)) % (W + 120);
                box(x, 12 + hash(index * 7) % 138, 46, 1, 0x66FFE066);
            }
        }
    }

    private void towers(double depth, int wide, int low, int extra, int color, int line, double lights) {
        double shift = game.distance * depth;
        int first = (int) Math.floor(shift / wide);
        for (int index = first; index <= first + W / wide + 1; index++) {
            int seed = hash(index * 13 + wide), tall = low + seed % extra;
            double x = index * wide - shift;
            box(x, FLOOR - tall, wide - 5, tall, color);
            box(x, FLOOR - tall, wide - 5, 1, fade(line, 0.25 * lights));
            for (int row = 0; row < tall / 11; row++) {
                int lamp = hash(seed + row * 5);
                if (lamp % 3 == 0) continue;
                boolean on = (int) (clock * 2 + lamp % 17) % 5 != 0;
                box(x + 4 + lamp % 3 * 7, FLOOR - tall + 5 + row * 11, 6, 2, fade(line, (on ? 0.5 : 0.12) * lights));
            }
        }
    }

    private void item(Item item) {
        double x = item.x - game.distance, y = FLOOR - item.high();
        int w = (int) item.width, h = (int) item.height;
        if (x > W || x + w < 0) return;
        double bob = item.kind.prize() && !calm() ? Math.sin(clock * 5 + item.x * 0.05) * 1.5 : 0;
        switch (item.kind) {
            case WALL, TALL, WIDE -> {
                box(x - 1, y - 1, w + 2, h + 1, 0xFF3A0D10);
                box(x, y, w, h, 0xFFD9483B);
                for (int row = 0; row < h; row += 5) {
                    box(x, y + row, w, 1, 0xFF7E1F1C);
                    for (int brick = row / 5 % 2 * 4 + 3; brick < w; brick += 8) box(x + brick, y + row, 1, Math.min(5, h - row), 0xFF7E1F1C);
                }
                // Flames on top: it is a firewall after all.
                for (int flame = 0; flame + 3 <= w; flame += 4) {
                    int lick = 2 + (int) (2.5 + 2.4 * Math.sin(clock * 13 + flame + item.x));
                    box(x + flame, y - lick, 3, lick, 0xFFFFA630);
                    box(x + flame + 1, y - Math.max(1, lick / 2), 1, Math.max(1, lick / 2), 0xFFFFF0A0);
                }
            }
            case SCANNER -> {
                double pulse = 0.55 + 0.25 * Math.sin(clock * 22);
                box(x - 3, y - 6, w + 6, 8, 0xFF2A1840);
                box(x - 1, y - 4, w + 2, 4, 0xFFB76CF2);
                box(x - 2, y + 2, w + 4, h - 2, fade(0xB04CFF, 0.22));
                box(x + 2, y + 2, w - 4, h - 2, fade(0xC97BFF, pulse));
                box(x + w / 2.0 - 1, y + 2, 2, h - 2, 0xFFFFFFFF);
                box(x - 2, y + h - 2, w + 4, 2, 0xFFE9C8FF);
            }
            case POPUP -> {
                box(x - 1, y - 1, w + 2, h + 2, 0xFF10131C);
                box(x, y, w, h, 0xFFE8ECF4);
                box(x, y, w, 7, 0xFF3D6BFF);
                box(x + w - 7, y + 1, 5, 5, 0xFFFF5A5A);
                g.pose().pushMatrix();
                g.pose().translate((float) (x + 3), (float) (y + 11));
                g.pose().scale(0.75f, 0.75f);
                g.text(font, "FREE", 0, 0, 0xFFD02040, false);
                g.text(font, "CHEESE", 14, 9, 0xFF20304A, false);
                g.pose().popMatrix();
            }
            case BUG -> {
                int leg = (int) (clock * 14) % 2;
                for (int foot = 0; foot < 3; foot++) box(x + 2 + foot * 4 + leg, y + h - 2, 1, 2, 0xFF1C0C28);
                box(x + 1, y, w - 2, h - 2, 0xFF1C0C28);
                box(x + 2, y + 1, w - 4, h - 4, 0xFF8BE04E);
                box(x + 6, y + 1, 1, h - 4, 0xFF3E7A1E);
                box(x - 1, y + 2, 3, 3, 0xFFFF4040);
            }
            case HAIR_LOW, HAIR_HIGH -> {
                g.pose().pushMatrix();
                g.pose().translate((float) x + 7, (float) y + 7);
                g.pose().rotate((float) (-clock * 11));
                g.blit(RenderPipelines.GUI_TEXTURED, CAT, -7, -7, 160, 16, 14, 14, 192, 44);
                g.pose().popMatrix();
            }
            case CHEESE, GOLD -> {
                boolean gold = item.kind == Kind.GOLD;
                if (gold) box(x - 3, y - 3 + bob, w + 6, h + 6, fade(0xFFF3A0, 0.25 + 0.2 * Math.sin(clock * 9)));
                float size = (gold ? 14 : 11) / 18f;
                g.pose().pushMatrix();
                g.pose().translate((float) x - (gold ? 1 : 0), (float) (y + bob) - (gold ? 1 : 0));
                g.pose().scale(size, size);
                g.blit(RenderPipelines.GUI_TEXTURED, RatScreen.CHEESE, 0, 0, 0, 0, 18, 18, 18, 18);
                g.pose().popMatrix();
            }
            default -> {
                int icon = item.kind.ordinal() - Kind.SHIELD.ordinal();
                box(x - 4, y - 4 + bob, w + 8, h + 8, fade(0x9FE8FF, 0.16 + 0.1 * Math.sin(clock * 7)));
                box(x - 2, y - 2 + bob, w + 4, h + 4, 0xB0101828);
                picture(CAT, x, y + bob, 144 + icon % 3 * 16, icon / 3 * 16, 14, 14, 192, 44);
            }
        }
    }

    private void cat() {
        if (catX > 58) return;
        double x = W - 46 + catX, y = FLOOR - 92 + (calm() ? 0 : Math.sin(clock * 2.4) * 5);
        int face = catGone > 0 ? 2 : catMouth > 0 ? 1 : 0;
        if (game.warning != null && (calm() || (int) (clock * 6) % 2 == 0)) {
            int lane = game.warning == Kind.HAIR_LOW ? FLOOR - 13 : FLOOR - 24;
            box(0, lane, W, 13, 0x40FF4040);
        }
        if (game.warning != null) label(game.warning == Kind.HAIR_LOW ? "JUMP" : "DUCK", W - 90, FLOOR - 46, 0xFFFF8080);
        picture(CAT, x, y, face * 48, 0, 48, 44, 192, 44);
        if (face == 2) label("Zzz", (int) x - 12, (int) y - 4 - (int) (clock * 6 % 8), 0xFFC8D8FF);
    }

    private void rat() {
        boolean ducking = game.duck && game.lift == 0;
        boolean blink = !calm() && game.shieldless > 0 && (int) (clock * 6) % 2 == 0;
        double idle = running ? game.distance / 13 : clock * 7;
        int frame = game.lost ? 7 : game.lift > 0 ? 4 : ducking ? 5 + (int) (game.distance / 14) % 2 : (int) idle % 4;
        double feet = FLOOR - game.lift + 1;
        double spin = game.lost && !calm() ? Math.min(deadFor * 5, 1) : 0;
        if (game.lost) feet -= Math.max(0, Math.sin(Math.min(1, deadFor * 1.8) * Math.PI)) * 26 * spin;
        // Shadow
        int shadow = (int) Math.max(6, 20 - game.lift / 5);
        box(SqueakGame.RAT_X + 13 - shadow / 2.0, FLOOR, shadow, 2, 0x70000000);
        if (!blink) {
            // Tail
            int pink = 0xFF000000 | new int[]{0xE08A92, 0xFF8454, 0xD63040, 0x9CBEF0, 0x50F0FF}[skin];
            for (int piece = 0; piece < 13; piece++) {
                double sway = Math.sin(idle * 1.5 - piece * 0.55) * piece * 0.24 - (game.lift > 0 ? game.velocity / 330 * piece * 0.4 : 0);
                box(SqueakGame.RAT_X + 3 - piece * 1.2, feet - (ducking ? 4 : 7) - piece * 0.35 + sway, 2, piece > 8 ? 1 : 2, pink);
            }
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(SqueakGame.RAT_X + 13, (float) feet);
            float stretch = calm() ? 0 : (float) squash;
            pose.scale(1 + stretch, 1 - stretch);
            if (game.lift > 0 && !calm()) pose.rotate((float) Math.clamp(-game.velocity / 1300, -0.3, 0.3));
            if (game.sudo > 0 && !calm()) for (int ghost = 3; ghost > 0; ghost--) {
                g.blit(RenderPipelines.GUI_TEXTURED, RATS, -13 - ghost * 7, -16, frame * 26, skin * 16, 26, 16, 26, 16, 208, 80, fade(0xFFE066, 0.45 - ghost * 0.11));
            }
            g.blit(RenderPipelines.GUI_TEXTURED, RATS, -13, -16, frame * 26, skin * 16, 26, 16, 208, 80);
            pose.popMatrix();
        }
        if (game.shield) {
            double glow = 0.5 + 0.2 * Math.sin(clock * 6);
            double x = SqueakGame.RAT_X - 3, y = feet - 20;
            box(x + 2, y, 28, 1, fade(0x7CC4FF, glow));
            box(x + 2, y + 22, 28, 1, fade(0x7CC4FF, glow));
            box(x, y + 2, 1, 19, fade(0x7CC4FF, glow));
            box(x + 31, y + 2, 1, 19, fade(0x7CC4FF, glow));
            box(x + 1, y + 1, 30, 21, fade(0x5FB4FF, 0.14));
        }
    }

    private void sparks() {
        for (Spark spark : sparks) {
            double left = spark.life / spark.full;
            if (spark.text == null) box(spark.x, FLOOR - spark.y, spark.size, spark.size, fade(spark.color, left * 1.4));
            else {
                g.pose().pushMatrix();
                g.pose().translate((float) (spark.x - font.width(spark.text) / 2.0), (float) (FLOOR - spark.y - 9));
                g.text(font, spark.text, 0, 0, fade(spark.color, left * 2), true);
                g.pose().popMatrix();
            }
        }
    }

    private void label(String text, int x, int y, int color) { g.text(font, text, x, y, color, true); }
    private void centered(String text, int y, int color) { label(text, (W - font.width(text)) / 2, y, color); }
    private void big(String text, int y, float size, int color) {
        g.pose().pushMatrix();
        g.pose().translate(W / 2f, y);
        g.pose().scale(size, size);
        g.text(font, text, -font.width(text) / 2, 0, color, true);
        g.pose().popMatrix();
    }

    private void hud() {
        int best = Math.max(game.score(), LevelColorsConfig.cheeseProtocolBest()), line = 0xFF000000 | mix(Zone::line, 1);
        if (running) {
            String score = String.format("%05d", game.score());
            label(score, 8, 7, 0xFFFFFFFF);
            // Only for people who are still learning.
            if (startBest < 600 && banner <= 0 && !game.lost) {
                if (game.time > 1 && game.time < 5) centered("Hold to jump higher", 34, 0xFFD8E4EA);
                else if (game.time > 5.5 && game.time < 9.5) centered("Jump again in the air to go even further", 34, 0xFFD8E4EA);
            }
            String top = "Best " + best;
            label(top, W - 8 - font.width(top), 7, record ? 0xFFFFE066 : 0xFFB7C8D0);
            if (game.multiplier() > 1 || game.streak > 0) {
                label("x" + game.multiplier(), 14 + font.width(score), 7, 0xFFFF8AE2);
                g.fill(8, 18, 58, 20, 0x60000000);
                g.fill(8, 18, 8 + (int) (50 * game.streakLeft()), 20, 0xFFFF8AE2);
            }
            int y = 25;
            y = timer("Magnet", 1, game.magnet / 9, y);
            y = timer("Lag", 2, game.slow / 5, y);
            y = timer("Sudo", 3, game.sudo / 5, y);
            if (game.shield) timer("VPN", 0, 1, y);
        }
        if (banner > 0 && !game.lost) {
            double show = Math.min(1, Math.min(banner * 2.5, (2 - banner) * 6));
            if (show > 0.05) big(bannerText, 42, 2, fade(line, show));
        }
        if (muted) label("Muted", W - 8 - font.width("Muted"), 18, 0xFF8090A0);
    }
    private int timer(String name, int icon, double left, int y) {
        if (left <= 0) return y;
        picture(CAT, 7, y, 144 + icon % 3 * 16, icon / 3 * 16, 14, 14, 192, 44);
        g.fill(24, y + 6, 62, y + 9, 0x70000000);
        g.fill(24, y + 6, 24 + (int) (38 * left), y + 9, 0xFF9FE8FF);
        return y + 17;
    }

    private void message(String title, String below, String last) {
        g.fill(0, 0, W, H, 0xA0000000);
        big(title, 52, 3, 0xFFFFFFFF);
        centered(below, 92, 0xFFD8E4EA);
        if (last != null) centered(last, 106, 0xFF9FB0BC);
    }

    private void title() {
        g.fill(0, 0, W, 118, 0x70000000);
        big("SQUEAK.EXE", 14, 3, 0xFF8DFF98);
        centered("Steal the cheese. Dodge the security.", 43, 0xFFD8E4EA);
        String[][] keys = {{"Space, W or click", "Jump. Hold to go higher, press again in the air."}, {"S, Down or right-click", "Duck. In the air, drop fast."},
                {"P  M  R  Esc", "Pause, mute, restart, leave"}};
        for (int row = 0; row < keys.length; row++) {
            label(keys[row][0], 126 - font.width(keys[row][0]), 60 + row * 12, 0xFF8DFF98);
            label(keys[row][1], 134, 60 + row * 12, 0xFFD8E4EA);
        }
        if ((int) (clock * 2) % 3 != 2) centered("PRESS SPACE TO START", 102, 0xFFFFE066);
        skins(174);
    }

    private void skins(int y) {
        int next = -1;
        for (int index = SKINS.length - 1; index > 0; index--) if (!unlocked(index)) next = index;
        centered("< " + SKINS[skin].name() + " >", y, 0xFFFFFFFF);
        centered(skinFailed ? "Your choice could not be saved" : next < 0 ? "Every rat unlocked!" : "Next rat: " + SKINS[next].name() + " at " + SKINS[next].score() + " points", y + 11, 0xFF9FB0BC);
    }

    private void lost() {
        double show = Math.clamp((deadFor - 0.25) * 4, 0, 1);
        if (show <= 0) return;
        g.fill(0, 0, W, 134, fade(0x000000, 0.68 * show));
        if (show < 1) return;
        big("CONNECTION LOST", 14, 2, 0xFFFF7A6A);
        big(Integer.toString(game.score()), 42, 3, 0xFFFFFFFF);
        String unlocked = null;
        for (Skin rat : SKINS) if (rat.score() > startBest && rat.score() <= game.score()) unlocked = rat.name();
        if (unlocked != null) centered("New rat unlocked: " + unlocked + "!", 121, 0xFF8DFF98);
        centered(record || startBest == 0 && game.score() > 0 ? "New best!" : "Best " + LevelColorsConfig.cheeseProtocolBest(), 70, 0xFFFFE066);
        centered("Cheese " + game.cheese + "   ·   " + (int) (game.distance / 7) + " m   ·   " + ZONES[game.zone() % ZONES.length].name(), 86, 0xFFB7C8D0);
        centered(saveFailed ? "Your best score could not be saved" : "Space or click to try again", 108, saveFailed ? 0xFFFF7A6A : 0xFFD8E4EA);
        skins(174);
    }
}
