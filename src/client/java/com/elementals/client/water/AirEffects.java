package com.elementals.client.water;

import com.elementals.entity.TornadoEntity;
import com.elementals.entity.TornadoShieldEntity;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

/**
 * Air: voxel wisps on the shared 1/8-block grid, bigger and brighter for attacks, fainter (still see-through) for the
 * tornadoes. Plays the short air effects the server sends ({@link com.elementals.air.AirFxKind}) and draws the
 * tornadoes. Each cube goes into one of {@link #LAYERS} fade steps by how bright it is; the steps share one cube set and
 * each cube is drawn with the alpha of its step.
 * Where air passes low over the ground it kicks up dust and grass bits; tornadoes spin pieces of the ground up with
 * them. See docs/Bending Styles/Air/Air Abilities.md "Shared look".
 */
public final class AirEffects {
	/** Layers 0-3: faint (tornadoes); 4-7: bright (attacks). Each from almost gone to the most solid. */
	public static final int LAYERS = 8;
	public static final int[] ALPHA = {30, 55, 85, 115, 70, 115, 160, 205};
	private static final int FAINT = 0, BRIGHT = 4;

	private static final RandomSource RANDOM = RandomSource.create();
	private static final List<Wisp> WISPS = new ArrayList<>();
	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static double lastNow = Double.NaN;
	private static ClientLevel level;

	private AirEffects() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PlayAirFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) play(payload, WaterRenderer.now(level));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			WISPS.clear();
			EFFECTS.clear();
		});
	}

	private static void play(ModNetworking.PlayAirFx fx, double now) {
		Vec3 from = fx.from(), to = fx.to();
		switch (fx.kind()) {
			case STREAK -> {
				double travel = Math.max(0.08, fx.extra());
				Vec3 d = to.subtract(from);
				int count = Math.max(16, (int) (d.length() * 7));
				for (int i = 0; i < count; i++) {
					Vec3 v = d.scale(1 / travel).add(jitter(0.8));
					addWisp(new Wisp(from.add(jitter(0.3)), v, travel + 0.2, RANDOM.nextDouble() * 0.12, 6, true, true));
				}
			}
			case SWIPE -> EFFECTS.add(new Crescent(now, from, to.normalize(), fx.extra()));
			case RING -> ring(from, fx.extra(), 0.45, true);
			case PUFF -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					addWisp(new Wisp(from.add(jitter(0.3)), jitter(3.5), 0.45 + RANDOM.nextDouble() * 0.3, 0, 3, true, false));
				}
			}
			case BALL -> EFFECTS.add(new Ball(now, from, to, Math.max(0.1, fx.extra())));
			case BURST -> burst(from, fx.extra());
			case TRAIL -> EFFECTS.add(new Trail(now, fx.a(), fx.extra()));
			case PULL -> EFFECTS.add(new Pull(now, fx.a(), fx.b(), fx.extra()));
		}
	}

	/** A flat ring of bright air bursting out from {@code at}. */
	private static void ring(Vec3 at, double radius, double seconds, boolean dust) {
		int count = (int) Math.max(24, radius * 22);
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count + RANDOM.nextDouble() * 0.15;
			Vec3 v = new Vec3(Math.cos(a), 0.1 + RANDOM.nextDouble() * 0.15, Math.sin(a)).scale(radius / seconds);
			addWisp(new Wisp(at.add(Math.cos(a) * 0.3, RANDOM.nextDouble() * 0.25, Math.sin(a) * 0.3), v, seconds + 0.1, 0, 6, true, dust));
		}
	}

	/** An impact burst: a dense ring around the hit and a puff in every direction. */
	private static void burst(Vec3 at, double radius) {
		ring(at, radius * 1.8, 0.3, false);
		for (int i = 0; i < (int) (radius * 30); i++) {
			Vec3 dir = jitter(2).normalize();
			addWisp(new Wisp(at.add(dir.scale(0.2)), dir.scale(radius * 5), 0.3 + RANDOM.nextDouble() * 0.15, 0, 4, true, false));
		}
	}

	/** Steps everything and adds the cubes; tornadoes are drawn from their entities. */
	static void collect(WaterVoxels[] layers, Function<BlockState, WaterVoxels> earth, ClientLevel clientLevel, double now, float partial,
						Iterable<Entity> entities, Vec3 cam, double range) {
		level = clientLevel;
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		// Effects first: they may add wisps.
		EFFECTS.removeIf(e -> !e.draw(layers, now, partial, dt));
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
			if (e instanceof TornadoEntity t) tornado(layers, earth, t, now, partial, dt);
			else if (e instanceof TornadoShieldEntity s) shield(layers, s, now, partial, dt);
		}
	}

	// ---- tornadoes ----

	/** A dense but see-through funnel, narrow at the ground and wider at the top, spinning bits of the ground up with it. */
	private static void tornado(WaterVoxels[] layers, Function<BlockState, WaterVoxels> earth, TornadoEntity t, double now, float partial, double dt) {
		float strength = t.strength(partial);
		if (strength <= 0) return;
		Vec3 base = t.getPosition(partial);
		double height = t.height() * (0.4 + 0.6 * strength);
		double seed = t.getId() * 0.37;
		spiral(layers, FAINT, base, height, t.bottomRadius(), t.topRadius(), (int) (190 * t.scale()), now + seed, 8, strength, 6, 10);
		// Debris: pieces of the ground under it, rising in the funnel.
		BlockState ground = groundAt(base);
		if (ground != null) {
			int bits = (int) (14 * t.scale() * strength);
			for (int i = 0; i < bits; i++) {
				double s = i * 0.6180339887 + seed;
				double hf = frac(s * 3.3 + now * 0.35);
				double angle = s * 17 + now * 7 * (0.8 + 0.4 * frac(s * 2.1));
				double r = (t.bottomRadius() + (t.topRadius() - t.bottomRadius()) * hf) * 0.75;
				BlockState bit = i % 3 == 0 && ground.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : ground;
				earth.apply(bit).addAt(base.x + Math.cos(angle) * r, base.y + hf * height, base.z + Math.sin(angle) * r);
			}
			kickDust(base, t.bottomRadius() + 0.3, ground, 30 * t.scale() * strength * dt);
		}
	}

	/** A denser, brighter spinning wall around the owner (where the owner is now, so it doesn't lag), with dust at its base. */
	private static void shield(WaterVoxels[] layers, TornadoShieldEntity s, double now, float partial, double dt) {
		Entity owner = level.getEntity(s.ownerId());
		Vec3 base = owner != null ? owner.getPosition(partial) : s.getPosition(partial);
		float age = s.tickCount + partial;
		float strength = s.ending() ? 0.4f : Mth.clamp(age / TornadoShieldEntity.GROW_TICKS, 0, 1);
		double r = s.radius();
		// Faint and bright layers mixed: brighter than a tornado, still see-through.
		spiral(layers, 1, base, s.height() * (0.5 + 0.5 * strength), r * 0.9, r * 1.1, (int) (170 * r / TornadoShieldEntity.RADIUS),
				now + s.getId() * 0.37, 7, strength, 6, 10);
		BlockState ground = groundAt(base);
		if (ground != null) kickDust(base, r, ground, 40 * strength * dt);
	}

	/**
	 * Strands of air circling and rising around {@code base}: each strand a curved streak of cubes, fading in at the
	 * bottom and out at the top. {@code firstLayer}: the layer for the faintest cubes (4 layers up from there).
	 */
	private static void spiral(WaterVoxels[] layers, int firstLayer, Vec3 base, double height, double r0, double r1, int strands,
							   double t, double spin, float strength, int minLen, int maxLen) {
		for (int i = 0; i < strands; i++) {
			double seed = i * 0.6180339887;
			double hf = frac(seed * 7.13 + t * 0.55);
			double angle = seed * Math.PI * 2 * 3.1 + t * spin * (0.8 + 0.4 * frac(seed * 3.7));
			double r = (r0 + (r1 - r0) * hf) * (0.85 + 0.3 * frac(seed * 5.3));
			double y = base.y + hf * height;
			double fade = Math.min(1, Math.min(hf * 6, (1 - hf) * 3)) * strength;
			if (fade < 0.08) continue;
			int layer = Math.min(LAYERS - 1, firstLayer + Mth.clamp((int) (fade * 4), 0, 3));
			int len = minLen + (int) (frac(seed * 9.1) * (maxLen - minLen + 1));
			for (int k = 0; k < len; k++) {
				double a = angle - k * (WaterLook.CUBE * 1.2) / Math.max(0.3, r);
				layers[layer].addAt(base.x + Math.cos(a) * r, y - k * 0.02, base.z + Math.sin(a) * r);
			}
		}
	}

	// ---- dust ----

	/** The top block under {@code at} (up to 3 below), or null. */
	private static BlockState groundAt(Vec3 at) {
		if (level == null) return null;
		BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 0.2, at.z).mutable();
		for (int i = 0; i < 4; i++) {
			BlockState s = level.getBlockState(pos);
			if (s.isSolid()) return s;
			pos.move(0, -1, 0);
		}
		return null;
	}

	/** Dust and bits of {@code ground} kicked up around a ring of {@code radius}, about {@code count} of them. */
	private static void kickDust(Vec3 base, double radius, BlockState ground, double count) {
		int n = (int) count + (RANDOM.nextDouble() < count - (int) count ? 1 : 0);
		for (int i = 0; i < n; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2;
			dustAt(base.x + Math.cos(a) * radius, base.y + 0.1, base.z + Math.sin(a) * radius, -Math.sin(a) * 0.3, Math.cos(a) * 0.3, ground);
		}
	}

	/** One bit of dust (and a grass bit on grass) at a spot on the ground. */
	private static void dustAt(double x, double y, double z, double vx, double vz, BlockState ground) {
		if (level == null) return;
		level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, y, z, vx, 0.25, vz);
		if (ground.is(Blocks.GRASS_BLOCK) && RANDOM.nextDouble() < 0.4) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SHORT_GRASS.defaultBlockState()), x, y + 0.1, z, vx, 0.35, vz);
		}
	}

	/** Air passing low over the ground (within 1.5 blocks) sometimes kicks up dust under it. */
	private static void dustUnder(double x, double y, double z, double vx, double vz, double chance) {
		if (level == null || RANDOM.nextDouble() > chance) return;
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, y, z).mutable();
		for (int i = 0; i < 2; i++) {
			pos.move(0, -1, 0);
			BlockState s = level.getBlockState(pos);
			if (s.isSolid()) {
				dustAt(x, pos.getY() + 1.05, z, vx * 0.08, vz * 0.08, s);
				return;
			}
		}
	}

	// ---- helpers ----

	private static double frac(double v) {
		return v - Math.floor(v);
	}

	private static Vec3 jitter(double s) {
		return new Vec3((RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s);
	}

	/** A bright layer for a 0-1 fade. */
	private static int bright(double fade) {
		return BRIGHT + Mth.clamp((int) (fade * 4), 0, 3);
	}

	// ---- effects that last a while ----

	private interface Effect {
		/** Draws one frame; false when it is over. */
		boolean draw(WaterVoxels[] layers, double now, float partial, double dt);
	}

	/** Air Blast: a dense ball of spinning air with a long trail, bursting into a ring where it ends. */
	private static final class Ball implements Effect {
		private static final double RADIUS = 0.4;
		final double start, travel;
		final Vec3 from, to;

		Ball(double start, Vec3 from, Vec3 to, double travel) {
			this.start = start;
			this.from = from;
			this.to = to;
			this.travel = travel;
		}

		@Override
		public boolean draw(WaterVoxels[] layers, double now, float partial, double dt) {
			double k = (now - start) / travel;
			if (k >= 1) {
				burst(to, 0.9);
				dustUnder(to.x, to.y, to.z, 0, 0, 1);
				return false;
			}
			Vec3 at = from.lerp(to, Math.max(0, k));
			Vec3 dir = to.subtract(from).normalize();
			double spin = (now - start) * 18;
			// The ball: points on a sphere, each a short streak turning around the flight line.
			Vec3 side = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 up = side.cross(dir).normalize();
			int n = 70;
			for (int i = 0; i < n; i++) {
				double y = 1 - 2 * (i + 0.5) / n, rr = Math.sqrt(1 - y * y);
				double a = i * 2.39996 + spin;
				for (int s = 0; s < 3; s++) {
					double aa = a - s * 0.25;
					Vec3 p = at.add(dir.scale(y * RADIUS)).add(side.scale(Math.cos(aa) * rr * RADIUS)).add(up.scale(Math.sin(aa) * rr * RADIUS));
					layers[bright(1 - s * 0.3)].addAt(p.x, p.y, p.z);
				}
			}
			// The trail: wisps left behind, drifting back.
			for (int i = 0; i < 6; i++) {
				Vec3 v = dir.scale(-2).add(jitter(1.2));
				addWisp(new Wisp(at.add(jitter(RADIUS * 1.6)), v, 0.35 + RANDOM.nextDouble() * 0.2, 0, 5, true, true));
			}
			return true;
		}
	}

	/** Air Swipe: one thick, bright crescent sweeping out from the eye, leaving a fading trail. */
	private static final class Crescent implements Effect {
		private static final double SWEEP = 0.3, FADE = 0.18, HALF = Math.toRadians(45);
		final double start, range;
		final Vec3 eye, dir, side, normal;

		Crescent(double start, Vec3 eye, Vec3 dir, double range) {
			this.start = start;
			this.eye = eye;
			this.dir = dir;
			this.range = range;
			Vec3 s = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(dir).normalize();
			this.side = s;
			this.normal = dir.cross(s).normalize();
		}

		@Override
		public boolean draw(WaterVoxels[] layers, double now, float partial, double dt) {
			double t = now - start;
			if (t > SWEEP + FADE) return false;
			double k = Math.min(1, t / SWEEP);
			double r = 0.6 + (range - 0.6) * (1 - (1 - k) * (1 - k));
			double fade = t <= SWEEP ? 1 : 1 - (t - SWEEP) / FADE;
			band(layers, r, fade, 0.45);
			// The fading trail behind the blade.
			if (r > 1.2) band(layers, r - 0.55, fade * 0.55, 0.3);
			if (r > 1.8) band(layers, r - 1.1, fade * 0.3, 0.2);
			// Dust under the blade where it passes low.
			if (t <= SWEEP) {
				for (int i = 0; i < 3; i++) {
					double a = (RANDOM.nextDouble() * 2 - 1) * HALF;
					Vec3 p = point(r, a, 0, 0);
					Vec3 out = dir.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
					dustUnder(p.x, p.y, p.z, out.x * 4, out.z * 4, 0.5);
				}
			}
			return true;
		}

		/** The blade at radius {@code r}: thickest in the middle, thin at the tips. */
		private void band(WaterVoxels[] layers, double r, double fade, double maxThick) {
			double step = WaterLook.CUBE / Math.max(0.5, r);
			for (double a = -HALF; a <= HALF; a += step) {
				double taper = 1 - (a / HALF) * (a / HALF);
				double thick = maxThick * taper, height = 0.16 * taper;
				int layer = bright(fade * (0.4 + 0.6 * taper));
				for (double dr = -thick / 2; dr <= thick / 2; dr += WaterLook.CUBE) {
					for (double dh = -height; dh <= height; dh += WaterLook.CUBE) {
						Vec3 p = point(r + dr, a, dh, 0);
						layers[layer].addAt(p.x, p.y, p.z);
					}
				}
			}
		}

		private Vec3 point(double r, double angle, double up, double unused) {
			return eye.add(dir.scale(Math.cos(angle) * r)).add(side.scale(Math.sin(angle) * r)).add(normal.scale(up));
		}
	}

	/** Air Jump: wind streaks trailing behind the jumper while they fly. */
	private static final class Trail implements Effect {
		final double start, seconds;
		final int entity;

		Trail(double start, int entity, double seconds) {
			this.start = start;
			this.entity = entity;
			this.seconds = seconds;
		}

		@Override
		public boolean draw(WaterVoxels[] layers, double now, float partial, double dt) {
			if (now - start > seconds || level == null) return false;
			Entity e = level.getEntity(entity);
			if (e == null) return false;
			Vec3 at = e.getPosition(partial);
			Vec3 move = e.getDeltaMovement().scale(20);
			if (e.onGround() && now - start > 0.3) return false;
			// Behind you (not around you), so they don't cover you from the camera.
			Vec3 back = move.lengthSqr() < 1.0E-4 ? Vec3.ZERO : move.normalize().scale(-0.9);
			for (int i = 0; i < 2; i++) {
				Vec3 p = at.add(back).add((RANDOM.nextDouble() - 0.5) * 0.7, 0.3 + RANDOM.nextDouble() * 1.2, (RANDOM.nextDouble() - 0.5) * 0.7);
				addWisp(new Wisp(p, move.scale(-0.1).add(jitter(0.3)), 0.25, 0, 4, true, false));
			}
			return true;
		}
	}

	/** Air Suction: a spiral stream from the pulled thing to the bender's hands, and a ring of air around the pulled thing. */
	private static final class Pull implements Effect {
		final double start, seconds;
		final int bender, pulled;

		Pull(double start, int bender, int pulled, double seconds) {
			this.start = start;
			this.bender = bender;
			this.pulled = pulled;
			this.seconds = seconds;
		}

		@Override
		public boolean draw(WaterVoxels[] layers, double now, float partial, double dt) {
			double t = now - start;
			if (t > seconds || level == null) return false;
			Entity b = level.getEntity(bender), p = level.getEntity(pulled);
			if (b == null || p == null || p.isRemoved()) return false;
			Vec3 hands = b.getPosition(partial).add(0, b.getEyeHeight() - 0.45, 0).add(b.getViewVector(partial).scale(0.5));
			Vec3 target = p.getPosition(partial).add(0, p.getBbHeight() / 2, 0);
			Vec3 d = target.subtract(hands);
			double len = d.length();
			if (len < 0.3) return false;
			Vec3 dir = d.scale(1 / len);
			Vec3 side = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 up = side.cross(dir).normalize();
			double fadeIn = Math.min(1, t / 0.1);
			// Two strands twisting around the line, flowing towards the hands.
			for (int strand = 0; strand < 2; strand++) {
				for (double u = 0; u <= len; u += WaterLook.CUBE * 0.9) {
					double a = u * 3.2 + t * 14 + strand * Math.PI;
					double rr = 0.25 + 0.15 * (u / len);
					Vec3 q = hands.add(dir.scale(u)).add(side.scale(Math.cos(a) * rr)).add(up.scale(Math.sin(a) * rr));
					double flow = frac(u * 0.6 + t * 3);
					layers[bright(fadeIn * (0.35 + 0.6 * flow))].addAt(q.x, q.y, q.z);
				}
			}
			// A ring of air spinning around what is pulled.
			double ringR = p.getBbWidth() / 2 + 0.45;
			int n = (int) (ringR * 50);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n + t * 9;
				if (frac(i / 6.0) > 0.7) continue;
				layers[bright(fadeIn * 0.85)].addAt(target.x + Math.cos(a) * ringR, target.y + Math.sin(a * 2 + t * 6) * 0.08, target.z + Math.sin(a) * ringR);
			}
			return true;
		}
	}

	/** One wisp: a streak of cubes trailing behind where it moves, slowing down and fading out. */
	/** Adds a wisp, fewer far from the camera (see VoxelLod). */
	private static void addWisp(Wisp w) {
		if (VoxelLod.keep(w.x, w.y, w.z)) WISPS.add(w);
	}

	private static final class Wisp {
		double x, y, z, vx, vy, vz, age, delay;
		final double life;
		final int length;
		final boolean bright, dust;

		Wisp(Vec3 at, Vec3 v, double life, double delay, int length, boolean bright, boolean dust) {
			x = at.x;
			y = at.y;
			z = at.z;
			vx = v.x;
			vy = v.y;
			vz = v.z;
			this.life = life;
			this.delay = delay;
			this.length = length;
			this.bright = bright;
			this.dust = dust;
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
			if (age > life * 0.6) {
				double drag = Math.pow(0.25, dt);
				vx *= drag;
				vy *= drag;
				vz *= drag;
			}
			if (dust) dustUnder(x, y, z, vx, vz, 0.012);
			return age < life;
		}

		void draw(WaterVoxels[] layers) {
			double fade = 1 - age / life;
			int layer = bright ? bright(fade) : FAINT + Mth.clamp((int) (fade * 4), 0, 3);
			double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
			double step = speed < 1.0E-3 ? 0 : WaterLook.CUBE / speed;
			for (int k = 0; k < length; k++) {
				layers[layer].addAt(x - vx * step * k, y - vy * step * k, z - vz * step * k);
			}
		}
	}
}
