package com.yourname.levelcolors.mixin;
import com.yourname.levelcolors.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class PlayerEditMixin {
    @Inject(method="startUseItem", at=@At("HEAD"), cancellable=true)
    private void skynames$edit(CallbackInfo ci) {
        Minecraft mc = (Minecraft)(Object)this;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player)
                || player == mc.player || !(InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_LEFT_ALT)
                || InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_ALT))
                || !PersonalStyle.isSkyBlock(mc)) return;
        String name = player.getGameProfile().name();
        if (PlayerOverrides.key(name) == null) return;
        ci.cancel();
        mc.setScreenAndShow(PersonalStyleScreen.forPlayer(null,name));
    }
}
