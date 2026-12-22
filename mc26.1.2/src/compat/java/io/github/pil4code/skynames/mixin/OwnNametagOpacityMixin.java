package io.github.pil4code.skynames.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.pil4code.skynames.CameraPreferences;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NameTagFeatureRenderer.Storage.class)
abstract class OwnNametagOpacityMixin {
    @ModifyExpressionValue(method = "add", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/state/OptionsRenderState;getBackgroundOpacity(F)F"))
    private float skynames$opacity(float original, @Local(argsOnly = true) Component label) {
        return CameraPreferences.opacityFor(label, original);
    }
}
