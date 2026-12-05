package com.elementals.client.mixin;

import com.elementals.client.water.GpuShapes;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Risen earth shapes kept on the graphics card are drawn in the game's solid pass, after its solid things. See {@link GpuShapes}. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererShapesMixin {
	@Inject(method = "executeSolid", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
			shift = At.Shift.AFTER))
	private void elementals$storedShapes(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, CallbackInfo ci) {
		GpuShapes.render(pass);
	}
}
