package com.elementals.client.earth;

import com.elementals.Elementals;
import com.elementals.entity.EarthArmorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws Earth Armor on players wearing it (who have an {@link EarthArmorEntity}), as a model that moves with the
 * body like vanilla armor. See {@link EarthArmorModel} and docs/Bending Styles/Earth Abilities/Earth Armor.md.
 */
public class EarthArmorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier TEXTURE = Elementals.id("textures/entity/earth_armor.png");
	private final EarthArmorModel model;

	public EarthArmorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, EntityModelSet modelSet) {
		super(renderer);
		this.model = new EarthArmorModel(modelSet.bakeLayer(EarthArmorModel.LAYER));
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || !wearing(state)) return;
		submitNodeCollector.submitModel(model, state, poseStack, RenderTypes.entityCutout(TEXTURE), lightCoords,
				LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor);
	}

	/**
	 * True if the player has Earth Armor on: an armor entity belongs to them. Looked up by owner, not by position: the
	 * armor entity's position reaches the client a little late, so while walking it can lag behind the player.
	 */
	private static boolean wearing(AvatarRenderState state) {
		var level = Minecraft.getInstance().level;
		if (level == null) return false;
		for (var e : level.entitiesForRendering()) {
			if (e instanceof EarthArmorEntity armor && armor.ownerId() == state.id) return true;
		}
		return false;
	}
}
