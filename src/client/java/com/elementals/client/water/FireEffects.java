package com.elementals.client.water;

import com.elementals.entity.DancingDragonEntity;
import com.elementals.entity.FireCometEntity;
import com.elementals.entity.FireStreamEntity;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fire: flickering voxels on the shared 1/8-block grid, a white-yellow core, orange and red outside, turning into grey
 * smoke as they fade. Plays the short fire effects the server sends ({@link com.elementals.fire.FireFxKind}), the
 * ground flames, and draws the fire entities. Each cube goes into the set of its colour; fire glows (full brightness).
 * <p>
 * The shapes (see docs/Bending Styles/Fire/Fire Abilities.md "Look remake"): still fire (ground flames, the dragons'
 * bodies) is drawn as <b>tongues</b> that flicker and lick upward, wider and brighter at the base; thrown fire (Fire
 * Blast, Fire Stream, Fire Comet, explosions) as <b>rolling billows</b> that churn outward and curl back at the edges.
 * Fire lights up the area ({@link FireLight}) and a faint heat shimmer rises above it.
 */
public final class FireEffects {
	/** Colours, hottest first: core, yellow, orange, red, then smoke, steam and the heat shimmer. */
	public static final int[] COLORS = {0xFFF4C0, 0xFFC93A, 0xFF7A1C, 0xD02A14, 0x4A4646, 0xE0E0E0, 0xFFF0DC};
	public static final int[] ALPHA = {235, 225, 215, 200, 120, 110, 26};
	public static final boolean[] GLOWS = {true, true, true, true, false, false, true};
	private static final int CORE = 0, YELLOW = 1, ORANGE = 2, RED = 3, SMOKE = 4, STEAM = 5;
	static final int HEAT = 6;
	/**
	 * Loose flames and billows are left out of a frame once this many cubes are on screen (all bending together), so a
	 * lot of fire at once costs frame rate gently instead of sharply. They keep moving; they just aren't drawn.
	 */
	private static final int LOOSE_BUDGET = 40_000;
	/**
	 * Time for drawing the loose billows in one frame: the nearest are drawn first, and once this is spent the rest
	 * are left out of that frame (they keep moving). Keeps a big fight from freezing a frame.
	 */
	private static final long BILLOW_NANOS = 2_000_000;
	private static final List<Billow> DRAW_ORDER = new ArrayList<>();
	private static final double CUBE = WaterLook.CUBE;

	private static final RandomSource RANDOM = RandomSource.create();
	private static final List<Flame> FLAMES = new ArrayList<>();
	private static final List<Billow> BILLOWS = new ArrayList<>();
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
			BILLOWS.clear();
			EFFECTS.clear();
			BODIES.clear();
			FireLight.clear();
		});
	}

	private static void play(ModNetworking.PlayFireFx fx, double now) {
		Vec3 from = fx.from(), to = fx.to();
		// Your own sparks and dagger flames at your hands would fill the screen in first person (the HUD shows those).
		if ((fx.kind() == com.elementals.fire.FireFxKind.IGNITE || fx.kind() == com.elementals.fire.FireFxKind.SPARKS) && atOwnEyes(from)) return;
		switch (fx.kind()) {
			case CONE -> EFFECTS.add(new Cone(now, from, to, Math.max(0.1, fx.extra()), Math.max(0.3, fx.a() / 100.0)));
			case BURST -> burst(from, fx.extra(), 1);
			case FLAMES -> EFFECTS.add(new Patch(now, from, to.x, fx.extra()));
			case RING -> EFFECTS.add(new Ring(now, from, to, fx.extra()));
			case JET -> EFFECTS.add(new Jet(now, fx.a(), fx.extra()));
			case SMOKE -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					addFlame(new Flame(from.add(jitter(0.4)), new Vec3(0, 1.2, 0).add(jitter(0.8)), 0.8 + RANDOM.nextDouble() * 0.6, 0, -1));
				}
			}
			case SPARKS -> sparks(from, (int) fx.extra());
			case STEAM -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					addFlame(new Flame(from.add(jitter(0.6)), new Vec3(0, 1.5, 0).add(jitter(1)), 0.7 + RANDOM.nextDouble() * 0.5, 0, -2));
				}
			}
			case DART -> EFFECTS.add(new Dart(now, from, to, Math.max(0.05, fx.extra())));
			case EXPLOSION -> explosion(now, from, fx.extra());
			case IGNITE -> {
				// A flick of fire up out of the hand, and sparks.
				sparks(from, 10);
				for (int i = 0; i < 6; i++) {
					addFlame(new Flame(from.add(jitter(0.12)), new Vec3(0, 2.2, 0).add(jitter(1.2)), 0.2 + RANDOM.nextDouble() * 0.12, 1, 0));
				}
				EFFECTS.add(new Flash(now, from, 9, 0.2));
			}
		}
	}

	/** True in first person for a spot at your own hands (within 1.5 blocks of your eyes). */
	private static boolean atOwnEyes(Vec3 at) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		return mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.player.getEyePosition().distanceTo(at) < 1.5;
	}

	private static void sparks(Vec3 at, int count) {
		for (int i = 0; i < count; i++) {
			addFlame(new Flame(at.add(jitter(0.2)), jitter(3).add(0, 1, 0), 0.25 + RANDOM.nextDouble() * 0.2, 1, 0));
		}
	}

	/** Flames bursting out in every direction from {@code at}, up to about {@code radius}. */
	private static void burst(Vec3 at, double radius, double amount) {
		int n = (int) (Math.max(12, radius * 30) * amount);
		for (int i = 0; i < n; i++) {
			Vec3 dir = jitter(2).normalize();
			double life = 0.3 + RANDOM.nextDouble() * 0.25;
			addFlame(new Flame(at.add(dir.scale(0.15)), dir.scale(radius / life).add(0, 0.8, 0), life, 1, 0));
		}
	}

	/** An explosion: a ball of rolling billows bursting outward, flames thrown up, then smoke; a flash of light. */
	private static void explosion(double now, Vec3 at, double r) {
		burst(at, r, 1.5);
		int billows = (int) Math.min(30, 6 + r * 6);
		for (int i = 0; i < billows; i++) {
			Vec3 dir = jitter(2).normalize();
			double life = 0.45 + RANDOM.nextDouble() * 0.35;
			addBillow(new Billow(at.add(dir.scale(r * 0.2)), dir.scale(r * 1.6).add(0, r * 0.5, 0), life,
					Math.min(0.5, Math.max(0.12, r * 0.25)), Math.min(1.1, Math.max(0.25, r * 0.5)), 1.05, 0.35));
		}
		for (int i = 0; i < r * 30; i++) {
			Vec3 up = new Vec3((RANDOM.nextDouble() - 0.5) * r * 0.6, 2 + RANDOM.nextDouble() * r * 1.5, (RANDOM.nextDouble() - 0.5) * r * 0.6);
			addFlame(new Flame(at.add(jitter(r * 0.5)), up, 0.6 + RANDOM.nextDouble() * 0.6, 1, 0));
		}
		for (int i = 0; i < r * 20; i++) {
			addFlame(new Flame(at.add(jitter(r)), new Vec3(0, 1.5, 0).add(jitter(1.5)), 1.2 + RANDOM.nextDouble(), 0.3, -1));
		}
		for (int i = 0; i < r * 6; i++) shimmer(at.add(jitter(r)), r * 0.5);
		EFFECTS.add(new Flash(now, at, 15, 0.45));
	}

	/** Steps everything and adds the cubes; the fire entities are drawn here too. Places the fire's light. */
	static void collect(WaterVoxels[] colors, ClientLevel clientLevel, double now, float partial, Iterable<Entity> entities, Vec3 cam, double range) {
		level = clientLevel;
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		EFFECTS.removeIf(e -> !e.draw(colors, now, partial, dt));
		BILLOWS.removeIf(b -> !b.step(dt));
		DRAW_ORDER.clear();
		for (Billow b : BILLOWS) {
			b.camDist = (b.x - cam.x) * (b.x - cam.x) + (b.y - cam.y) * (b.y - cam.y) + (b.z - cam.z) * (b.z - cam.z);
			DRAW_ORDER.add(b);
		}
		DRAW_ORDER.sort((a, b) -> Double.compare(a.camDist, b.camDist));
		long billowStart = System.nanoTime();
		for (Billow b : DRAW_ORDER) {
			if (WaterVoxels.frameCells() >= LOOSE_BUDGET || System.nanoTime() - billowStart > BILLOW_NANOS) break;
			b.draw(colors);
		}
		Iterator<Flame> it = FLAMES.iterator();
		while (it.hasNext()) {
			Flame f = it.next();
			if (!f.step(dt)) {
				it.remove();
				continue;
			}
			if (WaterVoxels.frameCells() < LOOSE_BUDGET) f.draw(colors);
		}
		VoxelStats.fire(BILLOWS.size(), FLAMES.size());
		SEEN.clear();
		for (Entity e : entities) {
			if (e.position().distanceToSqr(cam) > range * range) continue;
			if (e instanceof FireStreamEntity s) stream(s, partial, dt);
			else if (e instanceof FireCometEntity c) comet(colors, c, partial, now, dt);
			else if (e instanceof DancingDragonEntity d) dragons(colors, d, partial, now);
		}
		BODIES.keySet().retainAll(SEEN);
		FireLight.apply(clientLevel);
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

	/** A random whole number of things to spawn this frame for {@code perSecond} on average. */
	private static int count(double perSecond, double dt) {
		double n = perSecond * dt;
		int whole = (int) n;
		return whole + (RANDOM.nextDouble() < n - whole ? 1 : 0);
	}

	/** Adds a billow, fewer far from the camera (see VoxelLod). */
	private static void addBillow(Billow b) {
		if (VoxelLod.keep(b.x, b.y, b.z)) BILLOWS.add(b);
	}

	/** Adds a flame, fewer far from the camera (see VoxelLod). */
	private static void addFlame(Flame f) {
		if (VoxelLod.keep(f.x, f.y, f.z)) FLAMES.add(f);
	}

	/** A faint wisp of heat shimmer rising above fire. */
	private static void shimmer(Vec3 at, double spread) {
		addFlame(new Flame(at.add(jitter(spread)), new Vec3(0, 0.7, 0).add(jitter(0.3)), 0.6 + RANDOM.nextDouble() * 0.5, 0, -3));
	}

	// ---- shapes: tongues (still fire) and billows (thrown fire) ----

	/**
	 * A tongue of fire standing on {@code (x, y, z)}: {@code width} blocks across at the base, narrowing to a point
	 * {@code height} blocks up, swaying and licking at the tip. Hot and bright at the base, red at the tip.
	 */
	private static void tongue(WaterVoxels[] colors, double x, double y, double z, double height, double width, double now, double seed) {
		int layers = (int) Math.round(height / CUBE);
		if (layers <= 0) return;
		for (int c = 0; c < layers; c++) {
			double f = c / (double) layers;
			double w = width / 2 * Math.pow(1 - f, 0.8);
			// Sway grows towards the tip; the tip licks faster.
			double sx = Math.sin(now * 6 + seed + c * 0.5) * 0.05 * f + Math.sin(now * 13 + seed * 2.1) * 0.05 * f * f;
			double sz = Math.cos(now * 5.3 + seed * 1.3 + c * 0.4) * 0.05 * f + Math.cos(now * 11 + seed) * 0.04 * f * f;
			double cy = y + (c + 0.5) * CUBE;
			if (w < CUBE * 0.6) {
				colors[heatColor(1 - f * 0.9)].addAt(x + sx, cy, z + sz);
				continue;
			}
			for (double ox = -w; ox <= w; ox += CUBE) {
				for (double oz = -w; oz <= w; oz += CUBE) {
					double d = (ox * ox + oz * oz) / (w * w);
					if (d > 1) continue;
					colors[heatColor(1.02 - f * 0.85 - d * 0.25)].addAt(x + sx + ox, cy, z + sz + oz);
				}
			}
		}
	}

	/**
	 * The surface of a rolling, churning ball of fire, on the cube grid (a closed skin about 1.5 cubes thick): it
	 * rolls about {@code axis} by {@code roll} radians, swells and sinks in lumps ({@code churn}, a share of the
	 * radius), and with a {@code dir} (the way it moves; {@link Vec3#ZERO} for none) its sides curl back. Calls
	 * {@code out} with each cube, how far towards the side it is (0 at the front or back, 1 at the side) and a lump
	 * value from -1 to 1 that rolls with the surface (for patches of colour).
	 */
	private static void billowShell(Vec3 c, double r, Vec3 axis, double roll, Vec3 dir, double churn, double seed, ShellPoint out) {
		if (r < CUBE * 0.6) {
			out.at(c.x, c.y, c.z, 0, 0);
			return;
		}
		// Far away: built from 2 by 2 by 2 blocks of cubes (see VoxelLod).
		int step = VoxelLod.coarse(c.x, c.y, c.z) ? 2 : 1;
		boolean moving = dir != Vec3.ZERO;
		double thick = CUBE * 1.6 * step;
		double curl = moving ? r * 0.35 : 0;
		double reach = r * (1 + churn) + CUBE + curl;
		double inner = Math.max(0, r * (1 - churn) - thick - curl);
		// The surface lies between these (the lumps swell it by at most churn), after curling back: cells outside are
		// left out before the costly roll and lump math.
		double shellMin = Math.max(0, r * (1 - churn) - thick), shellMax = r * (1 + churn);
		double shellMin2 = shellMin * shellMin, shellMax2 = shellMax * shellMax;
		double cr = Math.cos(-roll), sr = Math.sin(-roll);
		int x0 = WaterVoxels.cell(c.x - reach) & -step, x1 = WaterVoxels.cell(c.x + reach);
		int y0 = WaterVoxels.cell(c.y - reach) & -step, y1 = WaterVoxels.cell(c.y + reach);
		int z0 = WaterVoxels.cell(c.z - reach) & -step, z1 = WaterVoxels.cell(c.z + reach);
		// The middle of a cell (or of a 2 by 2 by 2 block of them).
		double half = step * 0.5 * CUBE;
		WaterVoxels.coarse = step == 2;
		for (int ix = x0; ix <= x1; ix += step) {
			double qx0 = ix * CUBE + half - c.x;
			for (int iy = y0; iy <= y1; iy += step) {
				double qy0 = iy * CUBE + half - c.y;
				for (int iz = z0; iz <= z1; iz += step) {
					double qz0 = iz * CUBE + half - c.z;
					double d2 = qx0 * qx0 + qy0 * qy0 + qz0 * qz0;
					if (d2 > reach * reach || d2 < inner * inner || d2 < 1.0E-8) continue;
					double qx = qx0, qy = qy0, qz = qz0, side = 0;
					if (moving) {
						// The sides trail behind the front: look the point up where it was before curling back.
						double d0 = Math.sqrt(d2);
						double front = (qx * dir.x + qy * dir.y + qz * dir.z) / d0;
						side = 1 - front * front;
						double back = curl * side * side;
						qx += dir.x * back;
						qy += dir.y * back;
						qz += dir.z * back;
					}
					double dq2 = qx * qx + qy * qy + qz * qz;
					if (dq2 > shellMax2 || dq2 < shellMin2) continue;
					double d = Math.sqrt(dq2);
					if (d < 1.0E-6) continue;
					double ux = qx / d, uy = qy / d, uz = qz / d;
					// Turn back by the roll, so the lumps roll with the surface (Rodrigues).
					double dot = axis.x * ux + axis.y * uy + axis.z * uz;
					double cx = axis.y * uz - axis.z * uy, cy = axis.z * ux - axis.x * uz, cz = axis.x * uy - axis.y * ux;
					double mx = ux * cr + cx * sr + axis.x * dot * (1 - cr);
					double my = uy * cr + cy * sr + axis.y * dot * (1 - cr);
					double mz = uz * cr + cz * sr + axis.z * dot * (1 - cr);
					double lump = 0.6 * Math.sin(mx * 3.1 + seed) * Math.cos(my * 3.7 - seed * 0.7) + 0.4 * Math.sin(mz * 5.3 + my * 2.1 + seed * 1.3);
					double rr = r * (1 + churn * lump);
					if (d > rr || d < rr - thick) continue;
					out.at(ix * CUBE + half, iy * CUBE + half, iz * CUBE + half, side, lump);
				}
			}
		}
		WaterVoxels.coarse = false;
	}

	private interface ShellPoint {
		void at(double x, double y, double z, double side, double lump);
	}

	/** Fire Stream: rolling billows pouring out of the owner's hands where they look, widening to the tip, with sparks and smoke. */
	private static void stream(FireStreamEntity s, float partial, double dt) {
		Entity owner = level.getEntity(s.ownerId());
		if (owner == null) return;
		Vec3 look = owner.getViewVector(partial);
		Vec3 hands = owner.getPosition(partial).add(0, owner.getEyeHeight() - 0.45, 0).add(look.scale(0.5));
		double reach = s.reach();
		double speed = 14, life = Math.max(0.1, reach / speed * 1.25);
		double tipWidth = FireStreamEntity.START_WIDTH + FireStreamEntity.WIDEN * reach;
		for (int i = count(80, dt); i > 0; i--) {
			Vec3 v = look.scale(speed).add(jitter(FireStreamEntity.WIDEN * speed * 1.4));
			addBillow(new Billow(hands.add(jitter(FireStreamEntity.START_WIDTH * 0.6)), v, life * (0.8 + RANDOM.nextDouble() * 0.3),
					0.08, tipWidth * 0.55, 1.05, 0.5));
		}
		for (int i = count(40, dt); i > 0; i--) {
			addFlame(new Flame(hands.add(jitter(0.15)), look.scale(speed * 1.2).add(jitter(4)), life * 0.6, 1, 0));
		}
		Vec3 tip = hands.add(look.scale(reach));
		for (int i = count(8, dt); i > 0; i--) {
			addFlame(new Flame(tip.add(jitter(tipWidth)), new Vec3(0, 1.4, 0).add(jitter(0.6)), 0.9 + RANDOM.nextDouble() * 0.5, 0.25, -1));
		}
		for (int i = count(6, dt); i > 0; i--) shimmer(hands.add(look.scale(reach * RANDOM.nextDouble())).add(0, 0.5, 0), 0.4);
		FireLight.request(hands.add(look.scale(reach * 0.4)), 12);
		FireLight.request(tip, 13);
	}

	/** Fire Comet: a big churning ball of rolling fire with a long trail of billows that cool into smoke. */
	private static void comet(WaterVoxels[] colors, FireCometEntity c, float partial, double now, double dt) {
		Vec3 at = c.getPosition(partial).add(0, FireCometEntity.RADIUS, 0);
		double r = FireCometEntity.RADIUS;
		Vec3 v = c.getDeltaMovement();
		Vec3 dir = v.lengthSqr() < 1.0E-6 ? new Vec3(0, -1, 0) : v.normalize();
		Vec3 axis = dir.cross(new Vec3(0, 1, 0));
		axis = axis.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : axis.normalize();
		// It rolls forward and churns, in patches from white-hot to orange.
		billowShell(at, r, axis, now * 5, Vec3.ZERO, 0.15, c.getId(), (x, y, z, side, lump) -> colors[heatColor(0.74 + 0.3 * lump)].addAt(x, y, z));
		Vec3 back = dir.scale(-2.5);
		for (int i = count(55, dt); i > 0; i--) {
			addBillow(new Billow(at.add(jitter(r * 1.2)), back.add(jitter(1.2)), 0.45 + RANDOM.nextDouble() * 0.4, 0.3, 0.6, 0.95, 0.6));
		}
		for (int i = count(25, dt); i > 0; i--) {
			addFlame(new Flame(at.add(back.scale(0.4)).add(jitter(r)), new Vec3(0, 1, 0).add(jitter(0.6)), 1.4, 0.3, -1));
		}
		for (int i = count(10, dt); i > 0; i--) shimmer(at.add(0, r, 0), r);
		FireLight.request(at, 15);
	}

	/** The dragons' bodies: the path each head took, newest first. Keyed by entity id * 2 + dragon. */
	private static final Map<Integer, ArrayDeque<Vec3>> BODIES = new HashMap<>();
	private static final Set<Integer> SEEN = new HashSet<>();
	/** How long a dragon's body is at size 1, in blocks. */
	private static final double BODY_LENGTH = 3.4;

	/**
	 * Dancing Dragon: long snaking bodies of fire following their heads (one red-orange, one yellow-gold), spiraling up
	 * from above the owner's head, gliding into the circle around them, and at the end spiraling up to explode high above.
	 * Small tongues of fire lick up off their backs. A lash darts the head out to the target and back.
	 */
	private static void dragons(WaterVoxels[] colors, DancingDragonEntity d, float partial, double now) {
		Entity owner = level.getEntity(d.ownerId());
		if (owner == null) return;
		double age = d.tickCount + partial;
		double size = d.size();
		Vec3 base = owner.getPosition(partial);
		double length = BODY_LENGTH * size;
		for (int i = 0; i < d.dragons(); i++) {
			Vec3 head = DancingDragonEntity.headPosition(base, owner.getYRot(), i, age, size, d.life());
			int target = d.target(i);
			if (target >= 0 && age < d.life()) {
				Entity prey = level.getEntity(target);
				double k = (age - d.lashStart(i)) / DancingDragonEntity.LASH_TICKS;
				if (prey != null && k >= 0 && k <= 1) {
					// The head darts out and back, twirling round the straight line on the way (a corkscrew).
					Vec3 aim = prey.getBoundingBox().getCenter();
					Vec3 line = aim.subtract(head);
					Vec3 across = line.cross(new Vec3(0, 1, 0));
					across = across.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : across.normalize();
					Vec3 up = across.cross(line).normalize();
					double out = Math.sin(Math.PI * k), twirl = 4 * Math.PI * k, wide = 0.7 * size * out;
					head = head.lerp(aim, out).add(across.scale(Math.cos(twirl) * wide)).add(up.scale(Math.sin(twirl) * wide));
				}
			}
			int key = d.getId() * 2 + i;
			SEEN.add(key);
			ArrayDeque<Vec3> body = BODIES.computeIfAbsent(key, k -> new ArrayDeque<>());
			if (body.isEmpty() || body.peekFirst().distanceToSqr(head) > 0.0025) body.addFirst(head);
			// Keep only the last few blocks of the path.
			double kept = 0;
			Vec3 prev = null;
			Iterator<Vec3> it = body.iterator();
			while (it.hasNext()) {
				Vec3 p = it.next();
				if (prev != null) kept += p.distanceTo(prev);
				if (kept > length) it.remove();
				prev = p;
			}
			int inner = i == 0 ? ORANGE : CORE, outer = i == 0 ? RED : YELLOW;
			// The body: a tube getting thinner towards the tail, with tongues licking up off its back.
			double along = 0, nextTongue = 0;
			prev = null;
			for (Vec3 p : body) {
				if (prev != null) {
					double seg = p.distanceTo(prev);
					double s = 0;
					while (s < seg) {
						double k = (along + s) / length;
						double r = (0.2 - 0.14 * k) * size;
						Vec3 at = prev.lerp(p, s / seg);
						fireBall(colors, at, r, inner, outer);
						if (along + s >= nextTongue) {
							double seed = (along + s) * 7.1 + i * 3;
							double flick = 0.5 + 0.5 * Math.sin(now * 9 + seed);
							tongue(colors, at.x, at.y + r * 0.6, at.z, (0.12 + 0.18 * flick) * size * (1 - k * 0.6), Math.max(CUBE, r * 0.7), now, seed);
							nextTongue = along + s + 0.3 * size;
						}
						s += Math.max(CUBE, r * 0.45);
					}
					along += seg;
				}
				prev = p;
			}
			// The head: bigger, with two horns pointing back.
			fireBall(colors, head, 0.28 * size, inner, outer);
			Vec3 dir = body.size() > 2 ? head.subtract(body.stream().skip(2).findFirst().get()).normalize() : new Vec3(0, 1, 0);
			Vec3 side = dir.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
			for (int h = -1; h <= 1; h += 2) {
				int hornCubes = (int) Math.round(3 * size);
				for (int c = 1; c <= hornCubes; c++) {
					double f = c / (double) hornCubes;
					Vec3 horn = head.add(side.scale(h * 0.12 * size)).add(0, (0.2 + 0.18 * f) * size, 0).subtract(dir.scale(0.24 * f * size));
					colors[outer].addAt(horn.x, horn.y, horn.z);
				}
			}
			if (RANDOM.nextDouble() < 0.5 * size && body.size() > 3) {
				Vec3 p = body.stream().skip(RANDOM.nextInt(body.size())).findFirst().get();
				addFlame(new Flame(p.add(jitter(0.2 * size)), new Vec3(0, 0.8, 0).add(jitter(0.8)), 0.3, 0.8, 0));
			}
			// Much more smoke than other fire (2026-12-11): it rolls off the whole body.
			int puffs = (int) (1.5 * size + RANDOM.nextDouble());
			for (int s = 0; s < puffs && body.size() > 3; s++) {
				Vec3 p = body.stream().skip(RANDOM.nextInt(body.size())).findFirst().get();
				addFlame(new Flame(p.add(jitter(0.25 * size)), new Vec3(0, 0.9, 0).add(jitter(0.6)), 1.2 + RANDOM.nextDouble() * 0.8, 0.3, -1));
			}
			FireLight.request(head, 13);
		}
	}

	/** A ball of fire: {@code inner} colour in the middle, {@code outer} on the surface (with a few gaps to show the inside). */
	private static void fireBall(WaterVoxels[] colors, Vec3 at, double r, int inner, int outer) {
		if (r < CUBE * 0.5) {
			colors[outer].addAt(at.x, at.y, at.z);
			return;
		}
		if (r < CUBE * 2.5) {
			// Small: fill it.
			for (double x = -r; x <= r; x += CUBE) {
				for (double y = -r; y <= r; y += CUBE) {
					for (double z = -r; z <= r; z += CUBE) {
						double d = (x * x + y * y + z * z) / (r * r);
						if (d <= 1) colors[d < 0.35 ? inner : outer].addAt(at.x + x, at.y + y, at.z + z);
					}
				}
			}
			return;
		}
		// Big: only the surface (the middle can't be seen anyway), in patches of both colours.
		billowShell(at, r, new Vec3(0, 1, 0), 0, Vec3.ZERO, 0.08, at.x * 0.3, (x, y, z, side, lump) -> colors[lump > 0.35 ? inner : outer].addAt(x, y, z));
	}

	private static Vec3 jitter(double s) {
		return new Vec3((RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s, (RANDOM.nextDouble() - 0.5) * s);
	}

	private interface Effect {
		boolean draw(WaterVoxels[] colors, double now, float partial, double dt);
	}

	/**
	 * Fire Blast: a cone of fire. A hot head flies from the hands to the end, leaving rolling billows that grow wider
	 * the further out they are, so together they make a cone; it bursts at the end.
	 */
	private static final class Cone implements Effect {
		static final double START_WIDTH = 0.3;
		final double start, travel, endWidth, dist;
		final Vec3 from, to, dir, axis;
		boolean done;

		Cone(double start, Vec3 from, Vec3 to, double travel, double endWidth) {
			this.start = start;
			this.from = from;
			this.to = to;
			this.travel = travel;
			this.endWidth = endWidth;
			this.dist = from.distanceTo(to);
			this.dir = dist < 1.0E-4 ? new Vec3(0, 0, 1) : to.subtract(from).normalize();
			Vec3 a = dir.cross(new Vec3(0, 1, 0));
			this.axis = a.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : a.normalize();
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double k = (now - start) / travel;
			if (k >= 1) {
				if (!done) {
					burst(to, Math.max(0.5, endWidth * 0.5), 1);
					done = true;
				}
				return false;
			}
			k = Math.max(0, k);
			Vec3 at = from.lerp(to, k);
			double w = START_WIDTH + (endWidth - START_WIDTH) * k;
			// The head: a hot rolling ball.
			double hr = Math.max(0.18, w * 0.4);
			billowShell(at, hr, axis, now * 14, dir, 0.15, start, (x, y, z, side, lump) -> colors[heatColor(1 - side * 0.3 + 0.1 * lump)].addAt(x, y, z));
			// Billows left behind, growing and rolling outward.
			for (int i = count(90, dt); i > 0; i--) {
				Vec3 j = jitter(2);
				Vec3 out = j.subtract(dir.scale(j.dot(dir)));
				out = out.lengthSqr() < 1.0E-4 ? axis : out.normalize();
				Vec3 v = dir.scale(dist / travel * 0.12).add(out.scale(w * 1.1));
				addBillow(new Billow(at.add(jitter(w * 0.35)), v, 0.3 + RANDOM.nextDouble() * 0.2, w * 0.2, w * 0.55, 1, 0.4));
			}
			for (int i = count(25, dt); i > 0; i--) {
				addFlame(new Flame(at.add(jitter(w * 0.5)), dir.scale(-1.5).add(jitter(1.2)), 0.25 + RANDOM.nextDouble() * 0.2, 0.85, 0));
			}
			FireLight.request(at, 13);
			return true;
		}
	}

	/** Ground flames: tongues of fire licking up from a patch of ground, dying down at the end, with heat shimmer. */
	private static final class Patch implements Effect {
		final double start, radius, seconds;
		final Vec3 center;
		final double[][] tongues;

		Patch(double start, Vec3 center, double radius, double seconds) {
			this.start = start;
			this.center = center;
			this.radius = radius;
			this.seconds = seconds;
			int n = (int) Math.max(3, radius * radius * 9);
			tongues = new double[n][5];
			for (double[] t : tongues) {
				double a = RANDOM.nextDouble() * Math.PI * 2, r = Math.sqrt(RANDOM.nextDouble()) * radius;
				t[0] = center.x + Math.cos(a) * r;
				t[2] = center.z + Math.sin(a) * r;
				t[1] = groundY(t[0], center.y, t[2]);
				t[3] = RANDOM.nextDouble() * 100;
				// Tongues in the middle are a bit bigger.
				t[4] = 0.8 + 0.4 * (1 - r / Math.max(0.1, radius)) + RANDOM.nextDouble() * 0.3;
			}
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double t = now - start;
			if (t > seconds) return false;
			double life = Math.min(1, Math.min(t / 0.15, (seconds - t) / 0.6));
			for (double[] tg : tongues) {
				if (Double.isNaN(tg[1])) continue;
				double flick = 0.5 + 0.5 * Math.sin(now * 11 + tg[3]) * Math.sin(now * 6.7 + tg[3] * 1.7);
				double height = (0.22 + 0.45 * flick) * life * tg[4];
				tongue(colors, tg[0], tg[1] + 0.001, tg[2], height, 0.22 * tg[4] * (0.6 + 0.4 * life), now, tg[3]);
				if (RANDOM.nextDouble() < 0.5 * dt) {
					addFlame(new Flame(new Vec3(tg[0], tg[1] + height + 0.1, tg[2]), new Vec3(0, 1, 0).add(jitter(0.4)), 0.8, 0.25, -1));
				}
				if (RANDOM.nextDouble() < 1.2 * dt) shimmer(new Vec3(tg[0], tg[1] + height + 0.2, tg[2]), 0.2);
			}
			if (life > 0.3) {
				FireLight.request(new Vec3(center.x, center.y + 0.3, center.z), radius > 1.5 ? 12 : 10);
				if (radius > 1.5) {
					for (int i = 0; i < 4; i++) {
						double a = Math.PI / 2 * i;
						FireLight.request(new Vec3(center.x + Math.cos(a) * radius * 0.7, center.y + 0.3, center.z + Math.sin(a) * radius * 0.7), 10);
					}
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

	/**
	 * Fire Arc: the spinning low kick. The foot sweeps once all the way round (starting in front), and a low ring of
	 * fire spreads out from it to the full range, flames licking up along it, then dies down.
	 */
	private static final class Ring implements Effect {
		private static final double SPIN = 0.13, SPREAD = 0.35, FADE = 0.25;
		final double start, range;
		final Vec3 feet, dir;

		Ring(double start, Vec3 feet, Vec3 dir, double range) {
			this.start = start;
			this.feet = feet;
			Vec3 flat = new Vec3(dir.x, 0, dir.z);
			this.dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
			this.range = range;
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double t = now - start;
			if (t > SPREAD + FADE) return false;
			double cover = Math.min(1, t / SPIN) * Math.PI * 2;
			double k = Math.min(1, t / SPREAD);
			double r = 0.5 + (range - 0.5) * (1 - (1 - k) * (1 - k));
			double fade = t > SPREAD ? 1 - (t - SPREAD) / FADE : 1;
			double step = CUBE / Math.max(0.5, r);
			double y = feet.y + 0.05;
			for (double a = 0; a <= cover; a += step) {
				double c = Math.cos(a), s = Math.sin(a);
				double dx = dir.x * c - dir.z * s, dz = dir.x * s + dir.z * c;
				double flick = 0.5 + 0.5 * Math.sin(a * 9 + now * 14) * Math.sin(a * 5 - now * 9);
				double h = (0.2 + 0.4 * flick) * fade;
				int layers = (int) Math.max(1, Math.round(h / CUBE));
				// Two cubes thick: the outer edge (the front of the wave) is the hottest.
				for (int ring = 0; ring < 2; ring++) {
					double rr = r - ring * CUBE;
					double x = feet.x + dx * rr, z = feet.z + dz * rr;
					for (int l = 0; l < layers; l++) {
						double f = l / (double) layers;
						colors[heatColor((ring == 0 ? 1 : 0.85) - f * 0.6 - (1 - fade) * 0.3)].addAt(x, y + l * CUBE, z);
					}
				}
				if (RANDOM.nextDouble() < 0.05) {
					addFlame(new Flame(new Vec3(feet.x + dx * r, y + 0.1, feet.z + dz * r), new Vec3(dx * 2, 1.2, dz * 2).add(jitter(0.6)), 0.35, 0.85, 0));
				}
			}
			// The kicking foot throws a billow of fire as it sweeps round.
			if (t < SPIN) {
				double a = cover;
				Vec3 foot = feet.add((dir.x * Math.cos(a) - dir.z * Math.sin(a)) * 0.7, 0.4, (dir.x * Math.sin(a) + dir.z * Math.cos(a)) * 0.7);
				for (int i = count(90, dt); i > 0; i--) {
					addBillow(new Billow(foot.add(jitter(0.2)), foot.subtract(feet).multiply(1, 0, 1).scale(6).add(jitter(1)), 0.2, 0.1, 0.25, 1, 0.3));
				}
			}
			for (int i = 0; i < 4; i++) {
				double a = Math.PI / 2 * i;
				FireLight.request(new Vec3(feet.x + Math.cos(a) * r, y + 0.3, feet.z + Math.sin(a) * r), 11);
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
					addFlame(new Flame(foot.add(jitter(0.1)), new Vec3(back.x * 0.3, -6, back.z * 0.3).add(jitter(1.5)), 0.18 + RANDOM.nextDouble() * 0.1, 1, 0));
				}
				for (int i = count(30, dt); i > 0; i--) {
					addBillow(new Billow(foot.add(jitter(0.1)), new Vec3(back.x * 0.2, -4, back.z * 0.2).add(jitter(1)), 0.25, 0.08, 0.2, 1, 0.4));
				}
			}
			FireLight.request(feet, 12);
			return true;
		}
	}

	/** A fire dart: a blade of fire spinning end over end, with a bright trail behind it, bursting where it lands. */
	private static final class Dart implements Effect {
		private static final double BLADE = 0.7, TRAIL = 1.6, SPIN = 38;
		final double start, travel, dist;
		final Vec3 from, to, dir, side, up;

		Dart(double start, Vec3 from, Vec3 to, double travel) {
			this.start = start;
			this.from = from;
			this.to = to;
			this.travel = travel;
			this.dist = from.distanceTo(to);
			this.dir = dist < 1.0E-4 ? new Vec3(0, 0, 1) : to.subtract(from).normalize();
			Vec3 s = dir.cross(new Vec3(0, 1, 0));
			this.side = s.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : s.normalize();
			this.up = side.cross(dir).normalize();
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			double k = (now - start) / travel;
			if (k >= 1) {
				burst(to, 0.5, 0.6);
				sparks(to, 6);
				return false;
			}
			k = Math.max(0, k);
			Vec3 at = from.lerp(to, k);
			// The blade, spinning end over end.
			double angle = (now - start) * SPIN;
			Vec3 axis = dir.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
			for (double u = -BLADE / 2; u <= BLADE / 2; u += CUBE * 0.7) {
				Vec3 p = at.add(axis.scale(u));
				double edge = Math.abs(2 * u / BLADE);
				int color = edge < 0.3 ? CORE : edge < 0.65 ? YELLOW : ORANGE;
				colors[color].addAt(p.x, p.y, p.z);
				if (edge < 0.55) {
					colors[color].addAt(p.x + side.x * CUBE, p.y + side.y * CUBE, p.z + side.z * CUBE);
					colors[color].addAt(p.x - side.x * CUBE, p.y - side.y * CUBE, p.z - side.z * CUBE);
				}
			}
			// The bright trail.
			double back = Math.min(TRAIL, dist * k);
			for (double b = CUBE; b < back; b += CUBE) {
				if (RANDOM.nextDouble() < 0.15) continue;
				Vec3 p = at.subtract(dir.scale(b));
				double f = b / TRAIL;
				colors[f < 0.25 ? CORE : f < 0.55 ? YELLOW : f < 0.8 ? ORANGE : RED].addAt(p.x, p.y, p.z);
			}
			if (RANDOM.nextDouble() < 0.6) addFlame(new Flame(at.add(jitter(0.15)), dir.scale(-1.5).add(jitter(1.2)), 0.2, 0.9, 0));
			FireLight.request(at, 9);
			return true;
		}
	}

	/** A short flash of light (explosions, a dagger lighting up). */
	private static final class Flash implements Effect {
		final double start, seconds;
		final Vec3 at;
		final int light;

		Flash(double start, Vec3 at, int light, double seconds) {
			this.start = start;
			this.at = at;
			this.light = light;
			this.seconds = seconds;
		}

		@Override
		public boolean draw(WaterVoxels[] colors, double now, float partial, double dt) {
			if (now - start > seconds) return false;
			FireLight.request(at, light);
			return true;
		}
	}

	/**
	 * A rolling billow of fire: a ball that flies, grows, rolls about its side axis and churns, its sides curling
	 * back, cooling from white-yellow through orange and red to smoke.
	 */
	private static final class Billow {
		double x, y, z, vx, vy, vz, age, camDist;
		final double life, r0, r1, heat, drag, seed;
		final Vec3 axis, dir;

		/**
		 * @param heat how hot it starts (1 = white-yellow)
		 * @param drag how much of its speed it keeps per second (0 to 1)
		 */
		Billow(Vec3 at, Vec3 v, double life, double r0, double r1, double heat, double drag) {
			x = at.x;
			y = at.y;
			z = at.z;
			vx = v.x;
			vy = v.y;
			vz = v.z;
			this.life = life;
			this.r0 = r0;
			this.r1 = r1;
			this.heat = heat;
			this.drag = drag;
			this.seed = RANDOM.nextDouble() * 100;
			this.dir = v.lengthSqr() < 1.0E-6 ? Vec3.ZERO : v.normalize();
			Vec3 a = dir == Vec3.ZERO ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0));
			this.axis = a.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : a.normalize();
		}

		boolean step(double dt) {
			age += dt;
			x += vx * dt;
			y += vy * dt;
			z += vz * dt;
			double d = Math.pow(drag, dt);
			vx *= d;
			vz *= d;
			vy = vy * d + 1.2 * dt; // hot air rises
			return age < life;
		}

		void draw(WaterVoxels[] colors) {
			double t = age / life;
			double r = r0 + (r1 - r0) * (1 - (1 - t) * (1 - t));
			double h = heat * (1 - t * 0.95);
			// As it cools it breaks up into lumps.
			double gone = -1.1 + t * 1.4;
			billowShell(new Vec3(x, y, z), r, axis, age * 9, dir, 0.2, seed, (px, py, pz, side, lump) -> {
				if (lump < gone) return;
				colors[heatColor(h + 0.18 * lump - side * 0.2)].addAt(px, py, pz);
			});
		}
	}

	/**
	 * One flame: a cube flying and cooling down, its colour going from hot to red and then smoke, which drifts up.
	 * {@code kind}: 0 fire, -1 smoke only, -2 steam only, -3 heat shimmer (faint, wavering).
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
			if (kind == -3) {
				// Shimmer wavers side to side.
				vx += Math.sin(age * 17 + y * 5) * 1.5 * dt;
				vz += Math.cos(age * 13 + x * 5) * 1.5 * dt;
			}
			return age < life;
		}

		void draw(WaterVoxels[] colors) {
			double k = age / life;
			int color = switch (kind) {
				case -1 -> SMOKE;
				case -2 -> STEAM;
				case -3 -> HEAT;
				default -> heatColor(startHeat * (1 - k));
			};
			colors[color].addAt(x, y, z);
			if (kind == 0 && k < 0.5) colors[color].addAt(x - vx * 0.01, y - vy * 0.01, z - vz * 0.01);
		}
	}
}
