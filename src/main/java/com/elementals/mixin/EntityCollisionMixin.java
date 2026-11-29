package com.elementals.mixin;

import com.elementals.entity.WaterWallEntity;
import com.elementals.entity.SolidShape;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * Solid bending shapes (a frozen Ice Wall, an Earth Wall or Pillar, see SolidShape) are added to what moving entities bump into. Runs on both sides, so
 * players walking into the ice stop on their own screen too. Next to ice you can't step up as high as usual, so a
 * steep (tilted) ice wall, which is a staircase of small cubes, can't be climbed.
 * See docs/Bending Styles/Water Abilities/Ice Wall.md.
 */
@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
	/** Set while the entity is moving next to an Ice Wall. */
	@Unique
	private boolean elementals$nearSolid;

	@ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<VoxelShape> elementals$iceWalls(List<VoxelShape> shapes, Vec3 movement) {
		Entity self = (Entity) (Object) this;
		elementals$nearSolid = false;
		// Projectiles are stopped (and crack the ice) by the wall itself, see WaterWallEntity#stopProjectiles.
		if (self instanceof WaterWallEntity || self instanceof Projectile) return shapes;
		AABB area = self.getBoundingBox().expandTowards(movement).expandTowards(0, self.maxUpStep(), 0);
		List<VoxelShape> ice = new ArrayList<>();
		for (Entity e : self.level().getEntitiesOfClass(Entity.class, area.inflate(4), e -> e instanceof SolidShape && e != self)) {
			((SolidShape) e).addCollisions(area, ice);
		}
		if (ice.isEmpty()) return shapes;
		elementals$nearSolid = true;
		ice.addAll(shapes);
		return ice;
	}

	@ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;maxUpStep()F"))
	private float elementals$lowStepAtIce(float step) {
		return elementals$nearSolid ? Math.min(step, WaterWallEntity.ICE_STEP_UP) : step;
	}
}
