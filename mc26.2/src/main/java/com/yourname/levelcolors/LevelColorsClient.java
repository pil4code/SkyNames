package com.yourname.levelcolors;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import com.yourname.levelcolors.mixin.ChatScrollAccessor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;

import java.util.function.Supplier;

/**
 * Client entrypoint. Registers the /skynames command (opens the config
 * menu directly) in addition to the Mixins doing the actual recoloring
 * work. The command uses fabric-api's client command API v2, which ships
 * as part of the full fabric-api dependency already declared in
 * build.gradle - no extra dependency needed.
 */
public class LevelColorsClient implements ClientModInitializer {
    static boolean revealingOriginals;
    private Supplier<Screen> pendingScreen;
    private final LobbyAlerts lobbyAlerts = new LobbyAlerts();

    @Override
    public void onInitializeClient() {
        LevelColorsConfig.load();
        KeyMapping reveal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynames.reveal",
                GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.register(Identifier.fromNamespaceAndPath("skynames", "controls"))));
        KeyMapping screenshot = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynames.screenshot",
                GLFW.GLFW_KEY_UNKNOWN, reveal.getCategory()));
        System.out.println("[SkyBlockLevelColors] Initialized with " + LevelColorUtil.getTiers().size() + " configured tier(s).");

        // Chat closes its own screen after it dispatches a command.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            lobbyAlerts.tick(client);
            boolean held = client.isWindowActive() && revealHeld(client, reveal) && PersonalStyle.isSkyBlock(client);
            while (reveal.consumeClick()) {
                // This action only uses the held state.
            }
            boolean toggle = false;
            while (screenshot.consumeClick()) {
                toggle = !toggle;
            }
            if (ScreenshotMode.update(client, toggle) || held != revealingOriginals) {
                revealingOriginals = held;
                var chat = client.gui.hud.getChat();
                int scroll = ((ChatScrollAccessor) chat).skynames$getChatScrollbarPos();
                chat.rescaleChat();
                chat.scrollChat(scroll);
            }
            if (pendingScreen != null) {
                Screen screen = pendingScreen.get();
                pendingScreen = null;
                client.setScreenAndShow(screen);
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("skynames")
                        .executes(context -> openNextTick(() -> new PersonalStyleScreen(null)))
                        .then(ClientCommands.literal("name")
                                .executes(context -> openNextTick(() -> new PersonalStyleScreen(null))))
                        .then(ClientCommands.literal("ranges")
                                .executes(context -> openNextTick(() -> new LevelColorsConfigScreen(new PersonalStyleScreen(null)))))
                        .then(ClientCommands.literal("debug").executes(context -> {
                            Minecraft client = Minecraft.getInstance();
                            Component row = OwnTabRow.current(client);
                            Component styled = PlayerOverrides.styleTab(row, null);
                            String version = FabricLoader.getInstance().getModContainer("skynames")
                                    .orElseThrow().getMetadata().getVersion().getFriendlyString();
                            context.getSource().sendFeedback(Component.literal("SkyNames " + version + " | SkyBlock detected: "
                                    + PersonalStyle.isSkyBlock(client)
                                    + " | Own tab row: " + (row == null ? "(missing)" : row.getString())
                                    + " | Styled: " + (styled == row ? "(no change)" : styled.getString())));
                            return 1;
                        }))));
    }

    private static boolean revealHeld(Minecraft client, KeyMapping reveal) {
        if (reveal.isDown()) {
            return true;
        }
        if (reveal.isUnbound() || !(client.gui.screen() instanceof ChatScreen)) {
            return false;
        }
        var key = InputConstants.getKey(reveal.saveString());
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(client.getWindow(), key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(client.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS;
            default -> false;
        };
    }

    private int openNextTick(Supplier<Screen> screen) {
        pendingScreen = screen;
        return 1;
    }
}
