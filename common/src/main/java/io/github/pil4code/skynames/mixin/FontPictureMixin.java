package io.github.pil4code.skynames.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.pil4code.skynames.FontArt;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hands Minecraft the generated font pictures. If this can't apply, those fonts fall back to the normal one. */
@Mixin(targets = "net.minecraft.client.gui.font.providers.BitmapProvider$Definition")
abstract class FontPictureMixin {
    @WrapOperation(method = "load", require = 0, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/packs/resources/ResourceManager;open(Lnet/minecraft/resources/Identifier;)Ljava/io/InputStream;"))
    private InputStream skynames$openFont(ResourceManager resources, Identifier file, Operation<InputStream> open) throws IOException {
        InputStream generated = FontArt.open(resources, file);
        return generated != null ? generated : open.call(resources, file);
    }
}
