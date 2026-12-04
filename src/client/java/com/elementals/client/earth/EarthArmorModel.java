package com.elementals.client.earth;

import com.elementals.Elementals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Earth Armor as a model on the player, so it moves exactly with the body: heavy rock plates on the chest and back,
 * shoulder pads, forearm guards and shin guards, clearly thicker than vanilla armor. No helmet. One rock texture.
 * See docs/Bending Styles/Earth Abilities/Earth Armor.md.
 */
public class EarthArmorModel extends HumanoidModel<AvatarRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Elementals.id("earth_armor"), "main");

	public EarthArmorModel(ModelPart root) {
		super(root);
	}

	/** The plates, in model pixels around the vanilla player parts (body 8x12x4, arms and legs 4x12x4). */
	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		// Chest and back plates sticking 2 pixels out, and a heavy belt.
		root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5.0F, 0.5F, -4.0F, 10.0F, 9.0F, 2.0F)
				.texOffs(0, 12).addBox(-5.0F, 0.5F, 2.0F, 10.0F, 9.0F, 2.0F)
				.texOffs(0, 24).addBox(-4.5F, 9.0F, -3.0F, 9.0F, 2.5F, 6.0F), PartPose.ZERO);
		// Shoulder pads over the top of the arms, and forearm guards around the lower arms.
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(32, 0).addBox(-4.5F, -3.5F, -3.0F, 6.0F, 4.0F, 6.0F)
				.texOffs(32, 12).addBox(-4.0F, 4.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(32, 0).mirror().addBox(-1.5F, -3.5F, -3.0F, 6.0F, 4.0F, 6.0F)
				.texOffs(32, 12).mirror().addBox(-2.0F, 4.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
		// Shin guards around the lower legs.
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(0, 40).addBox(-3.0F, 5.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(-1.9F, 12.0F, 0.0F));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(24, 40).mirror().addBox(-3.0F, 5.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(1.9F, 12.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}
}
