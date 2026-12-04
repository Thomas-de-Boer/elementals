package com.elementals.client.water;

import com.elementals.entity.TornadoEntity;
import com.elementals.entity.TornadoShieldEntity;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Air: faint, pale, see-through voxel wisps on the shared 1/8-block grid, in streaks and spirals, fading out quickly.
 * Plays the short air effects the server sends ({@link com.elementals.air.AirFxKind}) and draws the tornadoes.
 * Each wisp goes into one of {@link #LAYERS} cube sets by how faded it is; each set is drawn with its own alpha.
 * See docs/Bending Styles/Air Abilities.md "Shared look".
 */
public final class AirEffects {
	/** How many fade steps there are, and the alpha of each (from almost gone to the most solid). */
	public static final int LAYERS = 4;
	public static final int[] ALPHA = {30, 55, 85, 115};

	private static final RandomSource RANDOM = RandomSource.create();
	private static final List<Wisp> WISPS = new ArrayList<>();
	private static double lastNow = Double.NaN;

	private AirEffects() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PlayAirFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) play(payload);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> WISPS.clear());
	}

	private static void play(ModNetworking.PlayAirFx fx) {
		Vec3 from = fx.from(), to = fx.to();
		switch (fx.kind()) {
			case STREAK -> {
				double travel = Math.max(0.08, fx.extra());
				Vec3 d = to.subtract(from);
				int count = Math.max(10, (int) (d.length() * 4));
				for (int i = 0; i < count; i++) {
					Vec3 j = jitter(0.25);
					double delay = RANDOM.nextDouble() * 0.12;
					Vec3 v = d.scale(1 / travel).add(jitter(0.6));
					WISPS.add(new Wisp(from.add(j), v, travel + 0.15, delay, 3));
				}
			}
			case SWIPE -> {
				double range = fx.extra(), half = Math.toRadians(45), sweep = 0.15, flight = 0.3;
				Vec3 dir = to.normalize();
				for (int i = 0; i <= 24; i++) {
					double a = -half + 2 * half * i / 24.0;
					Vec3 d = yaw(dir, a);
					for (int k = 0; k < 2; k++) {
						Vec3 v = d.scale(range / flight).add(jitter(0.5));
						WISPS.add(new Wisp(from.add(d.scale(0.6)).add(jitter(0.1)), v, flight + 0.1, sweep * i / 24.0, 4));
					}
				}
			}
			case RING -> {
				double r = fx.extra();
				int count = (int) Math.max(16, r * 14);
				for (int i = 0; i < count; i++) {
					double a = Math.PI * 2 * i / count + RANDOM.nextDouble() * 0.2;
					Vec3 v = new Vec3(Math.cos(a), 0.15 + RANDOM.nextDouble() * 0.2, Math.sin(a)).scale(r / 0.4);
					WISPS.add(new Wisp(from.add(Math.cos(a) * 0.3, RANDOM.nextDouble() * 0.3, Math.sin(a) * 0.3), v, 0.45, 0, 3));
				}
			}
			case PUFF -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					WISPS.add(new Wisp(from.add(jitter(0.2)), jitter(3), 0.4 + RANDOM.nextDouble() * 0.3, 0, 2));
				}
			}
		}
	}

	/** Steps the wisps and adds their cubes, and draws the tornadoes in the world. */
	static void collect(WaterVoxels[] layers, ClientLevel level, double now, float partial, Iterable<Entity> entities, Vec3 cam, double range) {
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		Iterator<Wisp> it = WISPS.iterator();
		while (it.hasNext()) {
			Wisp w = it.next();
			if (!w.step(dt)) {
				it.remove();
				continue;
			}
			if (w.delay > 0) continue;
			w.draw(layers);
		}
		for (Entity e : entities) {
			if (e.position().distanceToSqr(cam) > range * range) continue;
			if (e instanceof TornadoEntity t) tornado(layers, t, now, partial);
			else if (e instanceof TornadoShieldEntity s) shield(layers, s, level, now, partial);
		}
	}

	/** A cone of spiraling wisps, narrow at the ground and wider at the top. */
	private static void tornado(WaterVoxels[] layers, TornadoEntity t, double now, float partial) {
		float strength = t.strength(partial);
		if (strength <= 0) return;
		Vec3 base = t.getPosition(partial);
		double height = t.height() * (0.4 + 0.6 * strength);
		spiral(layers, base, height, t.bottomRadius(), t.topRadius(), (int) (70 * t.scale()), now + t.getId() * 0.37, 8, strength);
	}

	/** A wall of spiraling wisps around the owner (drawn where the owner is now, so it doesn't lag behind them). */
	private static void shield(WaterVoxels[] layers, TornadoShieldEntity s, ClientLevel level, double now, float partial) {
		Entity owner = level.getEntity(s.ownerId());
		Vec3 base = owner != null ? owner.getPosition(partial) : s.getPosition(partial);
		float age = s.tickCount + partial;
		float strength = s.ending() ? 0.4f : Mth.clamp(age / TornadoShieldEntity.GROW_TICKS, 0, 1);
		double r = s.radius();
		spiral(layers, base, s.height() * (0.5 + 0.5 * strength), r * 0.85, r * 1.1, (int) (110 * r / TornadoShieldEntity.RADIUS), now + s.getId() * 0.37, 7, strength);
	}

	/**
	 * Strands of air circling and rising around {@code base}: each strand is a short curved streak of cubes. Strands
	 * are more see-through near the top. {@code spin} is in radians per second.
	 */
	private static void spiral(WaterVoxels[] layers, Vec3 base, double height, double r0, double r1, int strands, double t, double spin, float strength) {
		for (int i = 0; i < strands; i++) {
			double seed = i * 0.6180339887;
			double hf = frac(seed * 7.13 + t * 0.55);
			double angle = seed * Math.PI * 2 * 3.1 + t * spin * (0.8 + 0.4 * frac(seed * 3.7));
			double r = (r0 + (r1 - r0) * hf) * (0.85 + 0.3 * frac(seed * 5.3));
			double y = base.y + hf * height;
			// Fade in at the bottom and out at the top.
			double fade = Math.min(1, Math.min(hf * 6, (1 - hf) * 3)) * strength;
			int layer = Mth.clamp((int) (fade * LAYERS), 0, LAYERS - 1);
			if (fade < 0.08) continue;
			int len = 3 + (int) (frac(seed * 9.1) * 3);
			for (int k = 0; k < len; k++) {
				double a = angle - k * (WaterLook.CUBE * 1.2) / Math.max(0.3, r);
				layers[layer].addAt(base.x + Math.cos(a) * r, y - k * 0.02, base.z + Math.sin(a) * r);
			}
		}
	}

	private static double frac(double v) {
		return v - Math.floor(v);
	}

	private static Vec3 jitter(double s) {
		return new Vec3((RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s);
	}

	/** {@code d} turned by {@code angle} around the up axis. */
	private static Vec3 yaw(Vec3 d, double angle) {
		double c = Math.cos(angle), s = Math.sin(angle);
		return new Vec3(d.x * c - d.z * s, d.y, d.x * s + d.z * c);
	}

	/** One wisp: a short streak of cubes trailing behind where it moves, slowing down and fading out. */
	private static final class Wisp {
		double x, y, z, vx, vy, vz, age, delay;
		final double life;
		final int length;

		Wisp(Vec3 at, Vec3 v, double life, double delay, int length) {
			x = at.x;
			y = at.y;
			z = at.z;
			vx = v.x;
			vy = v.y;
			vz = v.z;
			this.life = life;
			this.delay = delay;
			this.length = length;
		}

		boolean step(double dt) {
			if (delay > 0) {
				delay -= dt;
				return true;
			}
			age += dt;
			x += vx * dt;
			y += vy * dt;
			z += vz * dt;
			// Air slows down quickly once it is let go.
			double drag = Math.pow(0.25, dt);
			if (age > life * 0.6) {
				vx *= drag;
				vy *= drag;
				vz *= drag;
			}
			return age < life;
		}

		void draw(WaterVoxels[] layers) {
			double fade = 1 - age / life;
			int layer = Mth.clamp((int) (fade * LAYERS), 0, LAYERS - 1);
			double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
			double step = speed < 1.0E-3 ? 0 : WaterLook.CUBE / speed;
			for (int k = 0; k < length; k++) {
				layers[layer].addAt(x - vx * step * k, y - vy * step * k, z - vz * step * k);
			}
		}
	}
}
