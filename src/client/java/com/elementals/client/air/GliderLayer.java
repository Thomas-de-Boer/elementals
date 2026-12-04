package com.elementals.client.air;

import com.elementals.Elementals;
import com.elementals.item.GliderStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the open Glider Staff ({@link GliderModel}) on players gliding with it. See docs/Items/Glider Staff.md. */
public class GliderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier TEXTURE = Elementals.id("textures/entity/glider.png");
	private final GliderModel model;

	public GliderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, EntityModelSet modelSet) {
		super(renderer);
		this.model = new GliderModel(modelSet.bakeLayer(GliderModel.LAYER));
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || !state.isFallFlying) return;
		if (!(state.rightHandItemStack.getItem() instanceof GliderStaffItem) && !(state.leftHandItemStack.getItem() instanceof GliderStaffItem)) return;
		submitNodeCollector.submitModel(model, state, poseStack, RenderTypes.entityCutout(TEXTURE), lightCoords,
				LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor);
	}
}
