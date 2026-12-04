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
import net.minecraft.world.phys.AABB;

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

	/** True if the player has Earth Armor on (its plates entity is next to them). */
	private static boolean wearing(AvatarRenderState state) {
		var level = Minecraft.getInstance().level;
		if (level == null) return false;
		AABB around = new AABB(state.x - 1, state.y - 1, state.z - 1, state.x + 1, state.y + 3, state.z + 1);
		return !level.getEntitiesOfClass(EarthArmorEntity.class, around, a -> a.ownerId() == state.id).isEmpty();
	}
}
