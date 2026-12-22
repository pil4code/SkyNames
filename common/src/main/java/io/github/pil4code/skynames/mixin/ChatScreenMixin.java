package io.github.pil4code.skynames.mixin;

import io.github.pil4code.skynames.PersonalStyleScreen;
import io.github.pil4code.skynames.Compat;
import io.github.pil4code.skynames.ChatNameClick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @Shadow private ChatComponent.DisplayMode displayMode;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void skynames$openStyle(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> result) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !event.hasAltDown()
                || event.hasControlDown() || event.hasShiftDown()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        ChatScreen screen = (ChatScreen) (Object) this;
        var finder = new ActiveTextCollector.ClickableStyleFinder(screen.getFont(), (int) event.x(), (int) event.y())
                .includeInsertions(true);
        ChatNameClick.picking = true;
        try {
            Compat.chat(client).captureClickableText(finder, client.getWindow().getGuiScaledHeight(),
                    Compat.guiTicks(client), displayMode);
        } finally {
            ChatNameClick.picking = false;
        }
        var style = finder.result();
        String marker = style == null ? null : style.getInsertion();
        String name = ChatNameClick.name(marker);
        if (name != null) {
            client.setScreenAndShow(PersonalStyleScreen.forPlayer(screen, name));
            result.setReturnValue(true);
        }
    }
}
