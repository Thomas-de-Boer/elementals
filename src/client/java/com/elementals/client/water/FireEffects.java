package com.elementals.client.water;

import com.elementals.entity.FireStreamEntity;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Fire: flickering voxels on the shared 1/8-block grid, a white-yellow core, orange and red outside, turning into grey
 * smoke as they fade. Plays the short fire effects the server sends ({@link com.elementals.fire.FireFxKind}), the
 * ground flames, and draws the fire entities. Each cube goes into the set of its colour; fire glows (full brightness).
 * See docs/Bending Styles/Fire/Fire Abilities.md "Shared look".
 */
public final class FireEffects {
	/** Colours, hottest first: core, yellow, orange, red, then smoke and steam. */
	public static final int[] COLORS = {0xFFF4C0, 0xFFC93A, 0xFF7A1C, 0xD02A14, 0x4A4646, 0xE0E0E0};
	public static final int[] ALPHA = {235, 225, 215, 200, 120, 110};
	public static final boolean[] GLOWS = {true, true, true, true, false, false};
	private static final int CORE = 0, YELLOW = 1, ORANGE = 2, RED = 3, SMOKE = 4, STEAM = 5;

	private static final RandomSource RANDOM = RandomSource.create();
	private static final List<Flame> FLAMES = new ArrayList<>();
	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static double lastNow = Double.NaN;
	private static ClientLevel level;

	private FireEffects() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PlayFireFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) play(payload, WaterRenderer.now(level));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FLAMES.clear();
			EFFECTS.clear();
		});
	}

	private static void play(ModNetworking.PlayFireFx fx, double now) {
		Vec3 from = fx.from(), to = fx.to();
		switch (fx.kind()) {
			case BALL -> EFFECTS.add(new Ball(now, from, to, Math.max(0.1, fx.extra()), 0.3));
			case BURST -> burst(from, fx.extra(), 1);
			case FLAMES -> EFFECTS.add(new Patch(now, from, to.x, fx.extra()));
			case ARC -> EFFECTS.add(new Arc(now, from, to, fx.extra()));
			case JET -> EFFECTS.add(new Jet(now, fx.a(), fx.extra()));
			case SMOKE -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					FLAMES.add(new Flame(from.add(jitter(0.4)), new Vec3(0, 1.2, 0).add(jitter(0.8)), 0.8 + RANDOM.nextDouble() * 0.6, 0, -1));
				}
			}
			case SPARKS -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					FLAMES.add(new Flame(from.add(jitter(0.2)), jitter(3).add(0, 1, 0), 0.25 + RANDOM.nextDouble() * 0.2, 1, 0));
				}
			}
			case STEAM -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					FLAMES.add(new Flame(from.add(jitter(0.6)), new Vec3(0, 1.5, 0).add(jitter(1)), 0.7 + RANDOM.nextDouble() * 0.5, 0, -2));
				}
			}
			case DART -> EFFECTS.add(new Ball(now, from, to, Math.max(0.05, fx.extra()), 0));
			case EXPLOSION -> {
				double r = fx.extra();
				burst(from, r, 2.5);
				for (int i = 0; i < r * 40; i++) {
					Vec3 up = new Vec3((RANDOM.nextDouble() - 0.5) * r * 0.6, 2 + RANDOM.nextDouble() * r * 1.5, (RANDOM.nextDouble() - 0.5) * r * 0.6);
					FLAMES.add(new Flame(from.add(jitter(r * 0.5)), up, 0.6 + RANDOM.nextDouble() * 0.6, 1, 0));
				}
				for (int i = 0; i < r * 20; i++) {
					FLAMES.add(new Flame(from.add(jitter(r)), new Vec3(0, 1.5, 0).add(jitter(1.5)), 1.2 + RANDOM.nextDouble(), 0.3, -1));
				}
			}
		}
	}

	/** Flames bursting out in every direction from {@code at}, up to about {@code radius}. */
	private static void burst(Vec3 at, double radius, double amount) {
		int n = (int) (Math.max(12, radius * 30) * amount);
		for (int i = 0; i < n; i++) {
			Vec3 dir = jitter(2).normalize();
			double life = 0.3 + RANDOM.nextDouble() * 0.25;
			FLAMES.add(new Flame(at.add(dir.scale(0.15)), dir.scale(radius / life).add(0, 0.8, 0), life, 1, 0));
		}
	}

	/** Steps everything and adds the cubes; the fire entities are drawn here too. */
	static void collect(WaterVoxels[] colors, ClientLevel clientLevel, double now, float partial, Iterable<Entity> entities, Vec3 cam, double range) {
		level = clientLevel;
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		EFFECTS.removeIf(e -> !e.draw(colors, now, partial, dt));
		Iterator<Flame> it = FLAMES.iterator();
		while (it.hasNext()) {
			Flame f = it.next();
			if (!f.step(dt)) {
				it.remove();
				continue;
			}
			f.draw(colors);
		}
		SEEN.clear();
		for (Entity e : entities) {
			if (e.position().distanceToSqr(cam) > range * range) continue;
			if (e instanceof FireStreamEntity s) stream(s, partial);
			else if (e instanceof com.elementals.entity.FireCometEntity c) comet(colors, c, partial);
			else if (e instanceof com.elementals.entity.DancingDragonEntity d) dragons(colors, d, partial);
		}
		BODIES.keySet().retainAll(SEEN);
	}

	/** The colour of fire at a heat from 1 (fresh, hottest) to 0 (about to go out), with a little flicker. */
	static int heatColor(double heat) {
		heat += (RANDOM.nextDouble() - 0.5) * 0.12;
		if (heat > 0.82) return CORE;
		if (heat > 0.58) return YELLOW;
		if (heat > 0.32) return ORANGE;
		if (heat > 0.12) return RED;
		return SMOKE;
	}

	/** Fire Stream: flames pouring out of the owner's hands where they look, widening a little, smoke at the tip. */
	private static void stream(FireStreamEntity s, float partial) {
		Entity owner = level.getEntity(s.ownerId());
		if (owner == null) return;
		Vec3 look = owner.getViewVector(partial);
		Vec3 hands = owner.getPosition(partial).add(0, owner.getEyeHeight() - 0.45, 0).add(look.scale(0.5));
		double reach = s.reach();
		double speed = 16, life = Math.max(0.08, reach / speed);
		for (int i = 0; i < 14; i++) {
			Vec3 v = look.scale(speed).add(jitter(FireStreamEntity.WIDEN * speed * 1.6));
			FLAMES.add(new Flame(hands.add(jitter(FireStreamEntity.START_WIDTH)), v, life * (0.8 + RANDOM.nextDouble() * 0.3), 1, 0));
		}
	}

	/** Fire Comet: a big flickering ball of fire with a long trail of flames and smoke. */
	private static void comet(WaterVoxels[] colors, com.elementals.entity.FireCometEntity c, float partial) {
		Vec3 at = c.getPosition(partial).add(0, com.elementals.entity.FireCometEntity.RADIUS, 0);
		double r = com.elementals.entity.FireCometEntity.RADIUS;
		for (double x = -r; x <= r; x += WaterLook.CUBE) {
			for (double y = -r; y <= r; y += WaterLook.CUBE) {
				for (double z = -r; z <= r; z += WaterLook.CUBE) {
					double d = Math.sqrt(x * x + y * y + z * z) / r;
					if (d > 1 || (d > 0.8 && RANDOM.nextDouble() < 0.35)) continue;
					// Only the shell and a few inner cubes: the inside can't be seen anyway.
					if (d < 0.7 && RANDOM.nextDouble() < 0.9) continue;
					colors[heatColor(1.05 - d * 0.75)].addAt(at.x + x, at.y + y, at.z + z);
				}
			}
		}
		Vec3 back = c.getDeltaMovement().lengthSqr() < 1.0E-6 ? Vec3.ZERO : c.getDeltaMovement().normalize().scale(-3);
		for (int i = 0; i < 8; i++) {
			FLAMES.add(new Flame(at.add(jitter(r * 1.6)), back.add(jitter(1.5)), 0.4 + RANDOM.nextDouble() * 0.4, 0.95, 0));
		}
		if (RANDOM.nextDouble() < 0.5) FLAMES.add(new Flame(at.add(back.scale(0.3)).add(jitter(r)), new Vec3(0, 1, 0).add(jitter(0.6)), 1.2, 0.3, -1));
	}

	/** The dragons' bodies: the path each head took, newest first. Keyed by entity id * 2 + dragon. */
	private static final java.util.Map<Integer, java.util.ArrayDeque<Vec3>> BODIES = new java.util.HashMap<>();
	private static final java.util.Set<Integer> SEEN = new java.util.HashSet<>();
	/** How long a dragon's body is, in blocks. */
	private static final double BODY_LENGTH = 3.4;

	/**
	 * Dancing Dragon: long snaking bodies of fire following their heads (one red-orange, one yellow-gold), spiraling up
	 * out of the owner's hands, then circling them; a lash darts the head out to the target and back.
	 */
	private static void dragons(WaterVoxels[] colors, com.elementals.entity.DancingDragonEntity d, float partial) {
		Entity owner = level.getEntity(d.ownerId());
		if (owner == null) return;
		double age = d.tickCount + partial;
		double fade = Math.clamp((d.life() - age) / 10.0, 0, 1);
		Vec3 base = owner.getPosition(partial);
		for (int i = 0; i < d.dragons(); i++) {
			Vec3 head = com.elementals.entity.DancingDragonEntity.headPosition(base, owner.getYRot(), i, age);
			int target = d.target(i);
			if (target >= 0) {
				Entity prey = level.getEntity(target);
				double k = (age - d.lashStart(i)) / com.elementals.entity.DancingDragonEntity.LASH_TICKS;
				if (prey != null && k >= 0 && k <= 1) head = head.lerp(prey.getBoundingBox().getCenter(), Math.sin(Math.PI * k));
			}
			int key = d.getId() * 2 + i;
			SEEN.add(key);
			java.util.ArrayDeque<Vec3> body = BODIES.computeIfAbsent(key, k -> new java.util.ArrayDeque<>());
			if (body.isEmpty() || body.peekFirst().distanceToSqr(head) > 0.0025) body.addFirst(head);
			// Keep only the last few blocks of the path.
			double length = 0;
			Vec3 prev = null;
			java.util.Iterator<Vec3> it = body.iterator();
			while (it.hasNext()) {
				Vec3 p = it.next();
				if (prev != null) length += p.distanceTo(prev);
				if (length > BODY_LENGTH) it.remove();
				prev = p;
			}
			int inner = i == 0 ? ORANGE : CORE, outer = i == 0 ? RED : YELLOW;
			// The body: a tube getting thinner towards the tail.
			double along = 0;
			prev = null;
			for (Vec3 p : body) {
				if (prev != null) {
					double seg = p.distanceTo(prev);
					for (double s = 0; s < seg; s += WaterLook.CUBE) {
						double k = (along + s) / BODY_LENGTH;
						double r = (0.2 - 0.14 * k) * fade;
						ball(colors, prev.lerp(p, s / seg), r, inner, outer);
					}
					along += seg;
				}
				prev = p;
			}
			// The head: bigger, with two horns pointing back.
			ball(colors, head, 0.28 * fade, inner, outer);
			Vec3 dir = body.size() > 2 ? head.subtract(body.stream().skip(2).findFirst().get()).normalize() : new Vec3(0, 1, 0);
			for (int h = -1; h <= 1; h += 2) {
				Vec3 side = dir.cross(new Vec3(0, 1, 0));
				side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
				for (int c = 1; c <= 3; c++) {
					Vec3 horn = head.add(side.scale(h * 0.12)).add(0, 0.2 + c * 0.06, 0).subtract(dir.scale(c * 0.08));
					colors[outer].addAt(horn.x, horn.y, horn.z);
				}
			}
			if (RANDOM.nextDouble() < 0.5 && body.size() > 3) {
				Vec3 p = body.stream().skip(RANDOM.nextInt(body.size())).findFirst().get();
				FLAMES.add(new Flame(p.add(jitter(0.2)), new Vec3(0, 0.8, 0).add(jitter(0.8)), 0.3, 0.8, 0));
			}
		}
	}

	/** A small ball of fire: {@code inner} colour in the middle, {@code outer} at the edge. */
	private static void ball(WaterVoxels[] colors, Vec3 at, double r, int inner, int outer) {
		if (r < WaterLook.CUBE * 0.5) {
			colors[outer].addAt(at.x, at.y, at.z);
			return;
		}
		for (double x = -r; x <= r; x += WaterLook.CUBE) {
			for (double y = -r; y <= r; y += WaterLook.CUBE) {
				for (double z = -r; z <= r; z += WaterLook.CUBE) {
					double d = (x * x + y * y + z * z) / (r * r);
					if (d > 1) continue;
					colors[d < 0.35 ? inner : outer].addAt(at.x + x, at.y + y, at.z + z);
				}
			}
		}
	}

	private static double frac(double v) {
		return v - Math.floor(v);
	}

	private static Vec3 jitter(double s) {
		return new Vec3((RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s);
	}

	private interface Effect {
		boolean draw(WaterVoxels[] colors, double now, float partial, double dt);
	}

	/** A ball of fire (Fire Blast) or a thin dart (radius 0), flying with a trail of sparks, bursting at the end. */
	private static final class Ball implements Effect {
		final double start, travel, radius;
		final Vec3 from, to;

		Ball(double start, Vec3 from, Vec3 to, double travel, double radius) {
			this.start = start;
			this.from = from;
			this.to = to;
			this.travel = travel;
			this.radius = radius;
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double k = (now - start) / travel;
			if (k >= 1) {
				burst(to, radius > 0 ? 0.9 : 0.4, radius > 0 ? 1 : 0.4);
				return false;
			}
			Vec3 at = from.lerp(to, Math.max(0, k));
			Vec3 dir = to.subtract(from).normalize();
			if (radius > 0) {
				// A ball: hot in the middle, red at the edge, flickering.
				double r = radius;
				for (double x = -r; x <= r; x += WaterLook.CUBE) {
					for (double y = -r; y <= r; y += WaterLook.CUBE) {
						for (double z = -r; z <= r; z += WaterLook.CUBE) {
							double d = Math.sqrt(x * x + y * y + z * z) / r;
							if (d > 1 || (d > 0.75 && RANDOM.nextDouble() < 0.4)) continue;
							colors[heatColor(1.05 - d * 0.85)].addAt(at.x + x, at.y + y, at.z + z);
						}
					}
				}
			} else {
				// A dart: a thin streak.
				for (int i = 0; i < 6; i++) {
					Vec3 p = at.subtract(dir.scale(i * WaterLook.CUBE));
					colors[i < 2 ? CORE : i < 4 ? YELLOW : ORANGE].addAt(p.x, p.y, p.z);
				}
			}
			// The trail of sparks.
			int sparks = radius > 0 ? 4 : 1;
			for (int i = 0; i < sparks; i++) {
				FLAMES.add(new Flame(at.add(jitter(radius + 0.1)), dir.scale(-1.5).add(jitter(1.2)), 0.25 + RANDOM.nextDouble() * 0.2, 0.85, 0));
			}
			return true;
		}
	}

	/** Ground flames: small flickering tongues of fire over a patch of ground, dying down at the end. */
	private static final class Patch implements Effect {
		final double start, radius, seconds;
		final Vec3 center;
		final double[][] tongues;

		Patch(double start, Vec3 center, double radius, double seconds) {
			this.start = start;
			this.center = center;
			this.radius = radius;
			this.seconds = seconds;
			int n = (int) Math.max(4, radius * radius * 22);
			tongues = new double[n][4];
			for (double[] t : tongues) {
				double a = RANDOM.nextDouble() * Math.PI * 2, r = Math.sqrt(RANDOM.nextDouble()) * radius;
				t[0] = center.x + Math.cos(a) * r;
				t[2] = center.z + Math.sin(a) * r;
				t[1] = groundY(t[0], center.y, t[2]);
				t[3] = RANDOM.nextDouble() * 100;
			}
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double t = now - start;
			if (t > seconds) return false;
			double life = Math.min(1, Math.min(t / 0.15, (seconds - t) / 0.6));
			for (double[] tg : tongues) {
				if (Double.isNaN(tg[1])) continue;
				// Each tongue flickers between 1 and 4 cubes high.
				double flick = 0.5 + 0.5 * Math.sin(now * 13 + tg[3]) * Math.sin(now * 7.3 + tg[3] * 1.7);
				int cells = (int) Math.round((1 + 3 * flick) * life);
				for (int c = 0; c < cells; c++) {
					double heat = 1 - (c + 0.5) / 4.0;
					colors[heatColor(heat)].addAt(tg[0], tg[1] + c * WaterLook.CUBE + 0.001, tg[2]);
				}
				if (RANDOM.nextDouble() < 0.6 * dt) {
					FLAMES.add(new Flame(new Vec3(tg[0], tg[1] + 0.4, tg[2]), new Vec3(0, 1, 0).add(jitter(0.4)), 0.8, 0.25, -1));
				}
			}
			return true;
		}

		private static double groundY(double x, double y, double z) {
			if (level == null) return y;
			BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 1, z).mutable();
			for (int i = 0; i < 4; i++) {
				if (level.getBlockState(pos).isSolid()) return pos.getY() + 1;
				pos.move(0, -1, 0);
			}
			return Double.NaN;
		}
	}

	/** Fire Arc: a thin, curved sheet of fire sweeping out from the hips, knee to chest high, leaving flames behind. */
	private static final class Arc implements Effect {
		private static final double SWEEP = 0.28, HALF = Math.toRadians(60);
		final double start, range;
		final Vec3 hips, dir;

		Arc(double start, Vec3 hips, Vec3 dir, double range) {
			this.start = start;
			this.hips = hips;
			this.dir = new Vec3(dir.x, 0, dir.z).normalize();
			this.range = range;
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double t = now - start;
			if (t > SWEEP) return false;
			double k = t / SWEEP;
			double r = 0.6 + (range - 0.6) * (1 - (1 - k) * (1 - k));
			double step = WaterLook.CUBE / Math.max(0.5, r);
			for (double a = -HALF; a <= HALF; a += step) {
				double taper = 1 - (a / HALF) * (a / HALF);
				double c = Math.cos(a), s = Math.sin(a);
				double x = hips.x + (dir.x * c - dir.z * s) * r, z = hips.z + (dir.x * s + dir.z * c) * r;
				double half = 0.45 * (0.4 + 0.6 * taper);
				for (double h = -half; h <= half; h += WaterLook.CUBE) {
					colors[heatColor(0.95 - Math.abs(h) / half * 0.6 - k * 0.2)].addAt(x, hips.y + h, z);
				}
				if (RANDOM.nextDouble() < 0.08) {
					FLAMES.add(new Flame(new Vec3(x, hips.y, z), new Vec3(0, 0.8, 0).add(jitter(0.6)), 0.35, 0.8, 0));
				}
			}
			return true;
		}
	}

	/** Fire Jet: two short jets of fire from the feet, pointing down and back, while the jumper takes off. */
	private static final class Jet implements Effect {
		final double start, seconds;
		final int entity;

		Jet(double start, int entity, double seconds) {
			this.start = start;
			this.entity = entity;
			this.seconds = seconds;
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			if (now - start > seconds || level == null) return false;
			Entity e = level.getEntity(entity);
			if (e == null) return false;
			Vec3 feet = e.getPosition(partial);
			Vec3 back = e.getDeltaMovement().multiply(1, 0, 1).scale(-20);
			for (int side = -1; side <= 1; side += 2) {
				Vec3 foot = feet.add(new Vec3(-Math.sin(Math.toRadians(e.getYRot())), 0, Math.cos(Math.toRadians(e.getYRot()))).cross(new Vec3(0, 1, 0)).scale(side * 0.15));
				for (int i = 0; i < 4; i++) {
					FLAMES.add(new Flame(foot.add(jitter(0.1)), new Vec3(back.x * 0.3, -6, back.z * 0.3).add(jitter(1.5)), 0.18 + RANDOM.nextDouble() * 0.1, 1, 0));
				}
			}
			return true;
		}
	}

	/**
	 * One flame: a cube flying and cooling down, its colour going from hot to red and then smoke, which drifts up.
	 * {@code kind}: 0 fire, -1 smoke only, -2 steam only.
	 */
	private static final class Flame {
		double x, y, z, vx, vy, vz, age;
		final double life, startHeat;
		final int kind;

		Flame(Vec3 at, Vec3 v, double life, double startHeat, int kind) {
			x = at.x;
			y = at.y;
			z = at.z;
			vx = v.x;
			vy = v.y;
			vz = v.z;
			this.life = life;
			this.startHeat = startHeat;
			this.kind = kind;
		}

		boolean step(double dt) {
			age += dt;
			x += vx * dt;
			y += vy * dt;
			z += vz * dt;
			double drag = Math.pow(0.15, dt);
			vx *= drag;
			vz *= drag;
			vy = vy * drag + 1.5 * dt; // hot air and smoke rise
			return age < life;
		}

		void draw(WaterVoxels[] colors) {
			double k = age / life;
			int color = kind == -1 ? SMOKE : kind == -2 ? STEAM : heatColor(startHeat * (1 - k));
			colors[color].addAt(x, y, z);
			if (kind == 0 && k < 0.5) colors[color].addAt(x - vx * 0.01, y - vy * 0.01, z - vz * 0.01);
		}
	}
}
