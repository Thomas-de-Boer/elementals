package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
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
	public static final int LIFE_TICKS = 8 * 20;

	private int damage;

	public EarthWallEntity(EntityType<? extends EarthWallEntity> type, Level level) {
		super(type, level);
	}

	public static EarthWallEntity create(Level level, Vec3 base, float yaw, float height, int life, BlockState block) {
		EarthWallEntity wall = new EarthWallEntity(ModEntities.EARTH_WALL, level);
		wall.setup(base, yaw, height, life, block);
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

	/** The wall as a box shape (for blocking attacks): its middle, facing the way it was raised. */
	public WaterWallEntity.Pose pose() {
		Vec3 center = base().add(0, shapeHeight() / 2.0, 0);
		return WaterWallEntity.Pose.fromAxes(center, forward(), new Vec3(0, 1, 0));
	}

	@Override
	protected void buildColumns(List<Column> out) {
		Vec3 base = base(), fw = forward(), side = new Vec3(-fw.z, 0, fw.x);
		int groundBase = baseGroundCell();
		int topBase = groundBase + (int) Math.round(shapeHeight() * N) - 1;
		int fromBlock = (int) Math.floor(base.y) + 1;
		double reach = HALF_WIDTH + 0.5;
		for (int x = cellOf(base.x - reach); x <= cellOf(base.x + reach); x++) {
			for (int z = cellOf(base.z - reach); z <= cellOf(base.z + reach); z++) {
				double rx = (x + 0.5) * S - base.x, rz = (z + 0.5) * S - base.z;
				double a = rx * side.x + rz * side.z, b = rx * fw.x + rz * fw.z;
				if (Math.abs(a) > HALF_WIDTH || Math.abs(b) > HALF_DEPTH) continue;
				int ground = groundCell(x, z, fromBlock);
				if (ground == Integer.MIN_VALUE) continue;
				// A rough top: some columns are a cube or two lower, more so towards the ends.
				int top = topBase - (rough(x, 0, z) < 0.35 ? 1 : 0) - (Math.abs(a) > HALF_WIDTH - 0.3 && rough(x, 1, z) < 0.5 ? 1 : 0);
				if (top >= ground) out.add(new Column(x, z, ground, top));
			}
		}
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
