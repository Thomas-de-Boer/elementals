package com.elementals.client;

import com.elementals.Elementals;
import com.elementals.water.WaterPouch;
import com.elementals.water.WaterSource;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the worn Water Pouch on the right hip of every player wearing one: a small box with the pouch's texture,
 * turning with the body. The water flies out of it when they bend from it (see {@link WaterSource#pouchPosition}).
 * Not drawn for yourself in first person. See docs/Items/Water Pouch.md.
 */
public final class PouchRenderer {
	private static final Identifier TEXTURE = Elementals.id("textures/item/water_pouch.png");
	/** Half sizes of the pouch: width (along the body side), height, depth (out from the hip). */
	private static final float HW = 0.11f, HH = 0.14f, HD = 0.06f;
	private static RenderType renderType;

	private PouchRenderer() {
	}

	public static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(PouchRenderer::collect);
	}

	private record Pouch(Vec3 at, float yaw, int light) {
	}

	private static void collect(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null) return;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = context.levelState().cameraRenderState.pos;
		List<Pouch> pouches = new ArrayList<>();
		for (Player player : level.players()) {
			if (!WaterPouch.shown(player) || player.isInvisible()) continue;
			if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
			Vec3 at = WaterSource.pouchPosition(player, partial);
			if (at.distanceToSqr(cam) > 64 * 64) continue;
			BlockPos pos = BlockPos.containing(at);
			int light = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
			pouches.add(new Pouch(at.subtract(cam), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), light));
		}
		if (pouches.isEmpty()) return;
		if (renderType == null) renderType = RenderTypes.entityCutout(TEXTURE);
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType, (pose, buffer) -> {
			for (Pouch p : pouches) box(pose, buffer, p);
		});
	}

	/** A box turned with the body: x along the body side, z out to the side of the hip. Every face shows the texture. */
	private static void box(PoseStack.Pose pose, VertexConsumer buffer, Pouch p) {
		double yaw = Math.toRadians(p.yaw());
		// Forward and right of the body.
		float fx = (float) -Math.sin(yaw), fz = (float) Math.cos(yaw);
		float rx = -fz, rz = fx;
		float[][] axes = {{fx, 0, fz}, {0, 1, 0}, {rx, 0, rz}};
		float[] half = {HW, HH, HD};
		// Six faces: each by its normal axis and sign; the other two axes span it.
		for (int axis = 0; axis < 3; axis++) {
			for (int sign = -1; sign <= 1; sign += 2) {
				int ua = (axis + 1) % 3, va = (axis + 2) % 3;
				if (axis == 1) {
					ua = 0;
					va = 2;
				}
				float[] n = scale(axes[axis], sign);
				float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
				if (sign < 0) corners = new float[][]{{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
				for (float[] c : corners) {
					float x = (float) p.at().x + n[0] * half[axis] + axes[ua][0] * c[0] * half[ua] + axes[va][0] * c[1] * half[va];
					float y = (float) p.at().y + n[1] * half[axis] + axes[ua][1] * c[0] * half[ua] + axes[va][1] * c[1] * half[va];
					float z = (float) p.at().z + n[2] * half[axis] + axes[ua][2] * c[0] * half[ua] + axes[va][2] * c[1] * half[va];
					buffer.addVertex(pose, x, y, z)
							.setColor(0xFFFFFFFF)
							.setUv((c[0] + 1) / 2, 1 - (c[1] + 1) / 2)
							.setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(p.light())
							.setNormal(pose, n[0], n[1], n[2]);
				}
			}
		}
	}

	private static float[] scale(float[] v, float s) {
		return new float[]{v[0] * s, v[1] * s, v[2] * s};
	}
}
