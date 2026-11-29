package com.elementals.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * A bending entity that moving entities bump into, like a block (a frozen Ice Wall, an Earth Wall or Pillar).
 * Added to the collisions by {@code EntityCollisionMixin}, on both client and server.
 */
public interface SolidShape {
	/** Adds this entity's solid parts that touch {@code area}. */
	void addCollisions(AABB area, List<VoxelShape> out);
}
