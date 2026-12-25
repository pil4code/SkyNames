package io.github.pil4code.skynames;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;

import java.util.function.Supplier;

/** Starts the mod: settings, key binds, /skynames and the per-tick work. */
public class LevelColorsClient implements ClientModInitializer {
    static boolean revealingOriginals;
    private Supplier<Screen> pendingScreen;
    private boolean wasSkyBlock;
    private int linkTimer;
    private final LobbyAlerts lobbyAlerts = new LobbyAlerts();

    @Override
    public void onInitializeClient() {
        LevelColorsConfig.load();
        KeyMapping reveal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynames.reveal",
                GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.register(Identifier.fromNamespaceAndPath("skynames", "controls"))));
        KeyMapping screenshot = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynames.screenshot",
                GLFW.GLFW_KEY_UNKNOWN, reveal.getCategory()));

        KeyMapping outfit = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynames.outfit",
                GLFW.GLFW_KEY_UNKNOWN, reveal.getCategory()));
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            Minecraft client = Minecraft.getInstance();
            Screen screen = Compat.screen(client);
            if (screen != null && screen.getTitle().getString().contains("Party Finder") && SkyBlock.active(client)) {
                lines.replaceAll(Mentions::inPartyFinder);
            }
        });

        // Chat closes its own screen after it dispatches a command.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            lobbyAlerts.tick(client);
            boolean skyBlock = SkyBlock.active(client);
            boolean arrived = skyBlock && !wasSkyBlock;
            wasSkyBlock = skyBlock;
            if (skyBlock && ++linkTimer >= 40) {
                linkTimer = 0;
                PlayerOverrides.linkAccounts(client);
                PlayerOverrides.noteLevels(client);
            }
            boolean held = client.isWindowActive() && revealHeld(client, reveal) && PersonalStyle.isSkyBlock(client);
            while (reveal.consumeClick()) {
                // This action only uses the held state.
            }
            while (outfit.consumeClick()) {
                String worn = LevelColorsConfig.nextOutfit();
                Compat.overlayMessage(client, Component.literal(worn == null ? "Save outfits in SkyNames first" : "Outfit: " + worn));
                if (worn != null) ChatRefresh.now(client);
            }
            boolean toggle = false;
            while (screenshot.consumeClick()) {
                toggle = !toggle;
            }
            if (ScreenshotMode.update(client, toggle) || held != revealingOriginals || arrived || seasonChanged() && client.level != null) {
                revealingOriginals = held;
                ChatRefresh.now(client);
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
                        .then(ClientCommands.literal("changelog")
                                .executes(context -> openNextTick(() -> new ChangelogScreen(null))))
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
        if (reveal.isUnbound() || !(Compat.screen(client) instanceof ChatScreen)) {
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

    private static Season worn;

    /** Chat is only restyled when asked, so lines on screen would keep the look after its last day. */
    private static boolean seasonChanged() {
        Season before = worn;
        worn = Season.worn();
        return worn != before;
    }
}
