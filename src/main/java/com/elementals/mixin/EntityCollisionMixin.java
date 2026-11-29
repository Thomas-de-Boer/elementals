package com.elementals.mixin;

import com.elementals.entity.WaterWallEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * Frozen Ice Walls are solid: their ice cubes are added to what moving entities bump into. Runs on both sides, so
 * players walking into the ice stop on their own screen too. See docs/Bending Styles/Water Abilities/Ice Wall.md.
 */
@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
	@ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<VoxelShape> elementals$iceWalls(List<VoxelShape> shapes, Vec3 movement) {
		Entity self = (Entity) (Object) this;
		if (self instanceof WaterWallEntity) return shapes;
		AABB area = self.getBoundingBox().expandTowards(movement).expandTowards(0, self.maxUpStep(), 0);
		List<VoxelShape> ice = new ArrayList<>();
		WaterWallEntity.addIceCollisions(self.level(), area, ice);
		if (ice.isEmpty()) return shapes;
		ice.addAll(shapes);
		return ice;
	}
}
