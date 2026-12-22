package io.github.pil4code.skynames.mixin;

import io.github.pil4code.skynames.PlayerOverrides;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "at.hannibal2.skyhanni.features.misc.compacttablist.TabLine", remap = false)
public class SkyHanniTabLineMixin {
    @ModifyArg(method = "getWidth", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"),
            index = 0, require = 0)
    private FormattedText skynames$measureCompactRow(FormattedText row) {
        return row instanceof Component component ? PlayerOverrides.styleTab(component, null) : row;
    }
}
