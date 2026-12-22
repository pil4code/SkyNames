package io.github.pil4code.skynames.mixin;

import io.github.pil4code.skynames.PlayerOverrides;
import io.github.pil4code.skynames.PersonalStyle;
import io.github.pil4code.skynames.Compat;
import io.github.pil4code.skynames.LevelColorsConfig;
import io.github.pil4code.skynames.CameraPreferences;
import io.github.pil4code.skynames.ScreenshotMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class PlayerNameTagMixin {
    @Shadow protected abstract Component getNameTag(Entity entity);

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void skynames$showOwnNametag(Entity entity, EntityRenderState state, float partialTick, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        boolean screenshot = ScreenshotMode.active();
        if (entity != client.player || entity != client.getCameraEntity()
                || client.options.getCameraType().isFirstPerson() || Compat.hudHidden(client)
                || entity.isInvisibleTo(client.player) || !PersonalStyle.isSkyBlock(client)
                || (!screenshot && (!LevelColorsConfig.showOwnNametag()
                || !LevelColorsConfig.getPersonalStyle().surfaces().overhead()))) {
            return;
        }
        CameraPreferences settings = LevelColorsConfig.camera();
        if (!screenshot && !settings.allows(client.options.getCameraType())) {
            state.nameTag = null;
            state.scoreText = null;
            return;
        }
        if (state.nameTag == null) {
            state.nameTag = getNameTag(entity);
            state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTick));
        }
        if (settings.hideHealth()) state.scoreText = null;
        if (state.nameTagAttachment != null && settings.offsetStep() != 0) {
            state.nameTagAttachment = state.nameTagAttachment.add(0, settings.offsetStep() * 0.1, 0);
        }
        if (state.nameTag != null && settings.opacity() >= 0) {
            state.nameTag = state.nameTag.copy();
            CameraPreferences.ownRenderedTag = state.nameTag;
        }
    }
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void skynames$styleName(Entity entity, CallbackInfoReturnable<Component> callback) {
        if (entity instanceof Player player) {
            Component original = callback.getReturnValue();
            Component styled = PlayerOverrides.styleNameTag(original, player);
            if (styled != original) {
                callback.setReturnValue(styled);
            }
        }
    }
}
