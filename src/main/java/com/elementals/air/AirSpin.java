package com.elementals.air;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Things caught in a spinning column of air (a Tornado or a Tornado Shield): they circle up around its middle and are
 * flung out at the top in an outward direction. Server side. See docs/Bending Styles/Air Abilities/Tornado.md and
 * Tornado Shield.md.
 */
public final class AirSpin {
	/** After being flung out, a thing can't be caught again for this long. */
	private static final int RECATCH_TICKS = 25;

	private static final class Caught {
		final Entity entity;
		final boolean hadNoGravity;
		double angle, height;

		Caught(Entity entity, double angle, double height) {
			this.entity = entity;
			this.hadNoGravity = entity.isNoGravity();
			this.angle = angle;
			this.height = height;
		}
	}

	private final Map<Integer, Caught> caught = new HashMap<>();
	private final Map<Integer, Integer> flungAt = new HashMap<>();
	private int tick;

	public boolean has(Entity e) {
		return caught.containsKey(e.getId());
	}

	public boolean canCatch(Entity e) {
		Integer at = flungAt.get(e.getId());
		return !has(e) && (at == null || tick - at > RECATCH_TICKS);
	}

	/** Catches {@code e}: it starts circling where it is now around {@code base} (the bottom middle of the column). */
	public void catchEntity(Entity e, Vec3 base) {
		Vec3 rel = e.position().subtract(base);
		double height = Math.max(0, rel.y);
		caught.put(e.getId(), new Caught(e, Math.atan2(rel.z, rel.x), height));
		// Projectiles float while they spin; living things are held up by the air each tick.
		if (e instanceof Projectile) e.setNoGravity(true);
	}

	/**
	 * Moves everything caught one tick: around {@code base} at {@code radius}, up to {@code height}, turning
	 * {@code turn} radians and rising {@code rise} blocks per tick. At the top they are flung out ({@code flung} is
	 * called for each one). Players are flung {@code playerFling} times as hard as mobs.
	 */
	public void step(Vec3 base, double radius, double height, double turn, double rise, double flingSpeed, double playerFling, Consumer<Entity> flung) {
		tick++;
		Iterator<Caught> it = caught.values().iterator();
		while (it.hasNext()) {
			Caught c = it.next();
			Entity e = c.entity;
			if (e.isRemoved() || !e.isAlive()) {
				it.remove();
				continue;
			}
			c.angle += turn;
			c.height += rise;
			if (c.height >= height) {
				it.remove();
				release(c);
				Vec3 out = new Vec3(Math.cos(c.angle), 0, Math.sin(c.angle));
				double speed = e instanceof net.minecraft.world.entity.player.Player ? flingSpeed * playerFling : flingSpeed;
				e.setDeltaMovement(out.x * speed, e instanceof net.minecraft.world.entity.player.Player ? 0.35 * playerFling : 0.35, out.z * speed);
				com.elementals.air.Motion.sync(e);
				flungAt.put(e.getId(), tick);
				flung.accept(e);
				continue;
			}
			// A bit inside at the bottom, out at the top, like a funnel.
			double r = radius * (0.7 + 0.3 * c.height / height);
			Vec3 target = base.add(Math.cos(c.angle) * r, c.height, Math.sin(c.angle) * r);
			Vec3 move = target.subtract(e.position());
			// Living things: gravity pulls them down again each tick, so give that back.
			if (e instanceof LivingEntity) move = move.add(0, 0.08, 0);
			e.setDeltaMovement(move);
			e.resetFallDistance();
			com.elementals.air.Motion.sync(e);
		}
		flungAt.values().removeIf(at -> tick - at > RECATCH_TICKS);
	}

	/** Lets everything go (the column ends): things just drop out where they are. */
	public void releaseAll() {
		for (Caught c : caught.values()) release(c);
		caught.clear();
	}

	private static void release(Caught c) {
		if (c.entity instanceof Projectile) c.entity.setNoGravity(c.hadNoGravity);
	}
}
