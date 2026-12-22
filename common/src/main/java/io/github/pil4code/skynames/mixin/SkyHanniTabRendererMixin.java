package io.github.pil4code.skynames.mixin;

import io.github.pil4code.skynames.PlayerOverrides;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "at.hannibal2.skyhanni.features.misc.compacttablist.TabListRenderer", remap = false)
public class SkyHanniTabRendererMixin {
    @ModifyArg(method = "drawColumns", at = @At(value = "INVOKE", target =
            "Lat/hannibal2/skyhanni/utils/GuiRenderUtils;drawString$default(Lat/hannibal2/skyhanni/utils/GuiRenderUtils;Lnet/minecraft/network/chat/Component;FFIZILjava/lang/Object;)V"),
            index = 1, require = 0)
    private Component skynames$styleCompactRow(Component row) {
        return PlayerOverrides.styleTab(row, null, "SkyHanni compact tab");
    }
}
