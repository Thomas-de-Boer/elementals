package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import com.elementals.earth.EarthMaterials;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Earth Wall: a wall of rock 3 wide, 3 high (2 when weak) and 1 thick that rises out of the ground, stands for 8
 * seconds and crumbles. Solid, and stops attacks from both sides; 3 big hits (small hits are a third) break it early.
 * See docs/Bending Styles/Earth Abilities/Earth Wall.md.
 */
public class EarthWallEntity extends EarthShapeEntity implements AttackBlocker {
	public static final double HALF_WIDTH = 1.5, HALF_DEPTH = 0.5;
	/** The shape (suggested): 3.4 wide and 1.5 thick at the base, 2.7 wide and 0.7 thick at the top, rounded top corners. */
	private static final double BASE_HALF_WIDTH = 1.7, TOP_HALF_WIDTH = 1.35, BASE_HALF_DEPTH = 0.75, TOP_HALF_DEPTH = 0.35, CORNER = 0.45;
	public static final int LIFE_TICKS = 8 * 20;

	private int damage;

	public EarthWallEntity(EntityType<? extends EarthWallEntity> type, Level level) {
		super(type, level);
	}

	public static EarthWallEntity create(Level level, Vec3 base, float yaw, float height, int life, EarthMaterials materials) {
		EarthWallEntity wall = new EarthWallEntity(ModEntities.EARTH_WALL, level);
		wall.setup(base, yaw, height, life, materials);
		return wall;
	}

	@Override
	protected boolean solid() {
		return true;
	}

	@Override
	public boolean sinksBack() {
		return false;
	}

	@Override
	protected float shake() {
		return com.elementals.ability.earth.EarthFx.SHAKE_STRONG;
	}

	@Override
	protected float dustRadius() {
		return 1.9f;
	}

	/** The wall as a box shape (for blocking attacks): its middle, facing the way it was raised. */
	public WaterWallEntity.Pose pose() {
		Vec3 center = base().add(0, shapeHeight() / 2.0, 0);
		return WaterWallEntity.Pose.fromAxes(center, forward(), new Vec3(0, 1, 0));
	}

	@Override
	protected void buildColumns(List<Column> out) {
		Vec3 base = base(), fw = forward(), side = new Vec3(-fw.z, 0, fw.x);
		int groundBase = baseGroundCell();
		double h = shapeHeight();
		int fromBlock = (int) Math.floor(base.y) + 1;
		double reach = BASE_HALF_WIDTH + 0.2;
		for (int x = cellOf(base.x - reach); x <= cellOf(base.x + reach); x++) {
			for (int z = cellOf(base.z - reach); z <= cellOf(base.z + reach); z++) {
				double rx = (x + 0.5) * S - base.x, rz = (z + 0.5) * S - base.z;
				double a = Math.abs(rx * side.x + rz * side.z), b = Math.abs(rx * fw.x + rz * fw.z);
				if (a > BASE_HALF_WIDTH || b > BASE_HALF_DEPTH) continue;
				// Wider at the bottom than at the top: the sides slope in, front, back and ends.
				double height = Math.min(slope(b, BASE_HALF_DEPTH, TOP_HALF_DEPTH, h), slope(a, BASE_HALF_WIDTH, TOP_HALF_WIDTH, h));
				// Rounded top corners at the ends.
				double into = a - (TOP_HALF_WIDTH - CORNER);
				if (into > 0) height = Math.min(height, h - CORNER + Math.sqrt(Math.max(0, CORNER * CORNER - into * into)));
				int ground = groundCell(x, z, fromBlock);
				if (ground == Integer.MIN_VALUE) continue;
				// Never a single cube sticking out: the surface is a cube lower only in wide patches.
				int dip = EarthMaterials.hash(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 11) < 0.3 ? 1 : 0;
				int top = groundBase + (int) Math.round(height * N) - 1 - dip;
				if (top >= ground) out.add(new Column(x, z, ground, top));
			}
		}
	}

	/** Height where a sloping side is {@code d} from the middle: full up to {@code top}, down to 0 at {@code base}. */
	static double slope(double d, double base, double top, double h) {
		if (d <= top) return h;
		return h * (base - d) / (base - top);
	}

	private static int cellOf(double world) {
		return (int) Math.floor(world / S);
	}

	@Override
	protected void tickStanding(ServerLevel level) {
		WaterWallEntity.Pose p = pose();
		double halfHeight = shapeHeight() / 2.0;
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, p.bounds(HALF_WIDTH + 3, halfHeight + 3, HALF_DEPTH + 3))) {
			Vec3 v = proj.getDeltaMovement(), at = proj.position();
			WallCrossing hit = WallCrossing.of(p, HALF_WIDTH, halfHeight, HALF_DEPTH, at.subtract(v), at.add(v), true);
			if (hit == null) continue;
			if (proj instanceof BendingProjectile bp) {
				bp.hitWall(level, hit.at());
			} else {
				proj.setPos(hit.at().add(p.forward().scale(0.05 * hit.side())));
				proj.setDeltaMovement(new Vec3(0, -0.05, 0));
				proj.needsSync = true;
			}
			struck(level, hit, proj instanceof BendingProjectile bp ? bp.iceDamage() : WaterWallEntity.SMALL_HIT);
			if (isCrumbling()) return;
		}
	}

	@Override
	public WallCrossing blockAttack(Vec3 from, Vec3 to) {
		if (isCrumbling() || progress(0) < 0.5) return null;
		return WallCrossing.of(pose(), HALF_WIDTH, shapeHeight() / 2.0, HALF_DEPTH, from, to, true);
	}

	/** A hit: some pieces fly off, and 3 big hits (in thirds) make it crumble early. */
	@Override
	public void struck(ServerLevel level, WallCrossing hit, int amount) {
		damage += amount;
		EarthFx.breakRock(level, hit.at(), amount >= WaterWallEntity.BIG_HIT ? 8 : 3, block());
		level.playSound(null, hit.at().x, hit.at().y, hit.at().z, SoundEvents.STONE_HIT, SoundSource.PLAYERS, 1f, 1f);
		if (damage >= WaterWallEntity.BREAK_AT) crumble(level);
	}
}
