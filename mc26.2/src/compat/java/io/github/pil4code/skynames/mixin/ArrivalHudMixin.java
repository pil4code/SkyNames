package io.github.pil4code.skynames.mixin;

import io.github.pil4code.skynames.AlertDisplay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class ArrivalHudMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void skynames$arrivalAlerts(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo callback) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client.gui.screen() == null && !client.gui.hud.isHidden()) AlertDisplay.draw(graphics);
    }
}
