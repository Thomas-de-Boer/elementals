package com.elementals.entity;

import net.minecraft.world.phys.Vec3;

/**
 * Where a path enters a wall: the point, the side it came from (+1 front, -1 back) and the spot on the wall
 * ({@code a} along the width, {@code v} along the height).
 */
public record WallCrossing(Vec3 at, int side, double a, double v) {
	/**
	 * Where the path from {@code from} to {@code to} goes into a wall (a box around {@code pose} with these half
	 * sizes). Only the front counts (coming from outside, towards the owner), unless {@code bothSides}. Null if it doesn't.
	 */
	public static WallCrossing of(WaterWallEntity.Pose pose, double halfWidth, double halfHeight, double halfDepth,
			Vec3 from, Vec3 to, boolean bothSides) {
		if (pose == null) return null;
		Vec3 lf = pose.local(from), lt = pose.local(to);
		int side;
		if (lf.z >= halfDepth && lt.z < halfDepth) side = 1;
		else if (bothSides && lf.z <= -halfDepth && lt.z > -halfDepth) side = -1;
		else return null;
		double t = (lf.z - halfDepth * side) / (lf.z - lt.z);
		double a = lf.x + (lt.x - lf.x) * t, v = lf.y + (lt.y - lf.y) * t;
		if (Math.abs(a) > halfWidth + 0.2 || Math.abs(v) > halfHeight + 0.2) return null;
		return new WallCrossing(from.add(to.subtract(from).scale(t)), side, a, v);
	}
}
