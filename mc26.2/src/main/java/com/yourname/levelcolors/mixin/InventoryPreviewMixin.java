package com.yourname.levelcolors.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yourname.levelcolors.StylePreviewScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InventoryScreen.class)
abstract class InventoryPreviewMixin {
    @WrapOperation(method = "extractEntityInInventoryFollowsMouse", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractRenderState(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private static EntityRenderState skynames$hideEntityLabels(LivingEntity entity, Operation<EntityRenderState> original) {
        EntityRenderState state = original.call(entity);
        if (Minecraft.getInstance().gui.screen() instanceof StylePreviewScreen || Minecraft.getInstance().gui.screen() instanceof com.yourname.levelcolors.PersonalStyleScreen) {
            state.nameTag = null;
            state.scoreText = null;
        }
        return state;
    }
}
