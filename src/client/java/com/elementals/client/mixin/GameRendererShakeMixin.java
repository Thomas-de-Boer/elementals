package com.elementals.client.mixin;

import com.elementals.client.earth.CameraShake;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Earth landing nearby shakes the camera, on top of the normal hurt tilt. See {@link CameraShake}. */
@Mixin(GameRenderer.class)
public abstract class GameRendererShakeMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void elementals$earthShake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		CameraShake.apply(poseStack);
	}
}
