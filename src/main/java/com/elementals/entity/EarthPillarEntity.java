package com.elementals.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import com.elementals.earth.EarthMaterials;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Earth Pillar: a round column of rock, wider at the base (1.5 across) than at the top (1 across), 3 blocks high (2 when weak) that shoots up out of the ground, lifting
 * what stands on it, stays 5 seconds and sinks back. See docs/Bending Styles/Earth Abilities/Earth Pillar.md.
 */
public class EarthPillarEntity extends EarthShapeEntity {
	public static final int LIFE_TICKS = 5 * 20;
	/** The shape (suggested): 1.5 blocks across at the base, 1 at the top, with a rounded top edge. */
	private static final double BASE_RADIUS = 0.75, TOP_RADIUS = 0.5, EDGE = 0.2;

	public EarthPillarEntity(EntityType<? extends EarthPillarEntity> type, Level level) {
		super(type, level);
	}

	/** A pillar standing on the ground block {@code ground} (its base is the middle of that block's top). */
	public static EarthPillarEntity create(Level level, net.minecraft.core.BlockPos ground, float height, EarthMaterials materials) {
		EarthPillarEntity pillar = new EarthPillarEntity(ModEntities.EARTH_PILLAR, level);
		pillar.setup(new Vec3(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5), 0, height, LIFE_TICKS, materials);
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
		int groundBase = baseGroundCell();
		double h = shapeHeight();
		int fromBlock = (int) Math.floor(base.y) + 1;
		for (int x = (int) Math.floor((base.x - BASE_RADIUS) / S); x <= (int) Math.floor((base.x + BASE_RADIUS) / S); x++) {
			for (int z = (int) Math.floor((base.z - BASE_RADIUS) / S); z <= (int) Math.floor((base.z + BASE_RADIUS) / S); z++) {
				double r = Math.hypot((x + 0.5) * S - base.x, (z + 0.5) * S - base.z);
				if (r > BASE_RADIUS) continue;
				// Wider at the bottom: the side slopes in from the base to the top, with a rounded top edge.
				double height = EarthWallEntity.slope(r, BASE_RADIUS, TOP_RADIUS, h);
				double into = r - (TOP_RADIUS - EDGE);
				if (into > 0) height = Math.min(height, h - EDGE + Math.sqrt(Math.max(0, EDGE * EDGE - into * into)));
				int ground = groundCell(x, z, fromBlock);
				if (ground == Integer.MIN_VALUE) ground = groundBase;
				int dip = EarthMaterials.hash(Math.floorDiv(x, 3), 1, Math.floorDiv(z, 3), 12) < 0.25 ? 1 : 0;
				int top = groundBase + (int) Math.round(height * N) - 1 - dip;
				if (top >= ground) out.add(new Column(x, z, ground, top));
			}
		}
	}

	@Override
	protected float shake() {
		return com.elementals.ability.earth.EarthFx.SHAKE_MEDIUM;
	}
}
