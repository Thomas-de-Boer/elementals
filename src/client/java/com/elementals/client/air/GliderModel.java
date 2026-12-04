package com.elementals.client.air;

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
 * The open Glider Staff on a gliding airbender's back: the staff along the body, wide cloth wings to the sides and a
 * small tail. Fixed to the body, so it lies flat over the player while they glide. See docs/Items/Glider Staff.md.
 */
public class GliderModel extends HumanoidModel<AvatarRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Elementals.id("glider"), "main");

	public GliderModel(ModelPart root) {
		super(root);
	}

	/** In model pixels: the body is 8 wide and 12 long from the neck down; +z is the back. */
	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create()
				// Wings: 40 wide, from above the head to the middle of the back, just behind it.
				.texOffs(0, 0).addBox(-20.0F, -10.0F, 4.0F, 40.0F, 14.0F, 1.0F)
				// Tail fin at the lower end.
				.texOffs(0, 20).addBox(-8.0F, 10.0F, 4.0F, 16.0F, 6.0F, 1.0F)
				// The staff, the whole length.
				.texOffs(0, 32).addBox(-0.5F, -12.0F, 5.0F, 1.0F, 28.0F, 1.0F), PartPose.ZERO);
		root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 64);
	}
}
