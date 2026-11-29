package com.elementals.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Something that stops straight attacks (a whip, Freeze, the aim of a pillar or trap): the Water Wall's front, an Ice
 * Wall or an Earth Wall from both sides. See docs/Bending Styles/Earth Abilities.md "Earth and walls".
 */
public interface AttackBlocker {
	/** Where a straight attack from {@code from} to {@code to} is stopped by this, or null if it isn't. */
	WallCrossing blockAttack(Vec3 from, Vec3 to);

	/** An attack really landed on it at {@code hit}: {@code damage} in thirds of a hit (walls that crack count it). */
	void struck(ServerLevel level, WallCrossing hit, int damage);

	/** The first wall a straight attack runs into, with where. */
	static Optional<Hit> first(Level level, Vec3 from, Vec3 to) {
		Hit best = null;
		for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(from, to).inflate(4), e -> e instanceof AttackBlocker)) {
			WallCrossing hit = ((AttackBlocker) e).blockAttack(from, to);
			if (hit != null && (best == null || hit.at().distanceToSqr(from) < best.crossing().at().distanceToSqr(from))) {
				best = new Hit((AttackBlocker) e, hit);
			}
		}
		return Optional.ofNullable(best);
	}

	/** Where a straight attack is stopped by a wall, if it is. */
	static Optional<Vec3> frontHit(Level level, Vec3 from, Vec3 to) {
		return first(level, from, to).map(h -> h.crossing().at());
	}

	/** Like {@link #frontHit}, for an attack that really lands: the wall it hits takes {@code damage} (in thirds). */
	static Optional<Vec3> strike(ServerLevel level, Vec3 from, Vec3 to, int damage) {
		return first(level, from, to).map(h -> {
			h.blocker().struck(level, h.crossing(), damage);
			return h.crossing().at();
		});
	}

	record Hit(AttackBlocker blocker, WallCrossing crossing) {
	}
}
