package com.elementals.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Earth Pillar: a column of rock 1 by 1 and 3 blocks high (2 when weak) that shoots up out of the ground, lifting
 * what stands on it, stays 5 seconds and sinks back. See docs/Bending Styles/Earth Abilities/Earth Pillar.md.
 */
public class EarthPillarEntity extends EarthShapeEntity {
	public static final int LIFE_TICKS = 5 * 20;

	public EarthPillarEntity(EntityType<? extends EarthPillarEntity> type, Level level) {
		super(type, level);
	}

	/** A pillar standing on the ground block {@code ground} (its base is the middle of that block's top). */
	public static EarthPillarEntity create(Level level, net.minecraft.core.BlockPos ground, float height, BlockState block) {
		EarthPillarEntity pillar = new EarthPillarEntity(ModEntities.EARTH_PILLAR, level);
		pillar.setup(new Vec3(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5), 0, height, LIFE_TICKS, block);
		return pillar;
	}

	@Override
	protected boolean solid() {
		return true;
	}

	@Override
	public boolean sinksBack() {
		return true;
	}

	@Override
	protected void buildColumns(List<Column> out) {
		Vec3 base = base();
		int ground = baseGroundCell();
		int x0 = (int) Math.floor((base.x - 0.5) / S), z0 = (int) Math.floor((base.z - 0.5) / S);
		int top = ground + (int) Math.round(shapeHeight() * N) - 1;
		for (int x = x0; x < x0 + N; x++) {
			for (int z = z0; z < z0 + N; z++) {
				boolean edge = x == x0 || x == x0 + N - 1 || z == z0 || z == z0 + N - 1;
				// Rough sides: some edge columns are missing a little lower down or end lower.
				int t = top - (rough(x, 2, z) < 0.3 ? 1 : 0) - (edge && rough(x, 3, z) < 0.4 ? 1 : 0);
				if (edge && rough(x, 4, z) < 0.12) continue;
				out.add(new Column(x, z, ground, t));
			}
		}
	}
}
