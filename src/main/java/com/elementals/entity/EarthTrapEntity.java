package com.elementals.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.Identifier;
import com.elementals.Elementals;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Earth Trap: rock rises around a mob's feet (about half a block high) and holds it: it can't walk or jump until the
 * trap crumbles (4 seconds, 2 when weak). It can still turn and attack. Not solid itself; the hold is what stops
 * the mob. See docs/Bending Styles/Earth Abilities/Earth Trap.md.
 */
public class EarthTrapEntity extends EarthShapeEntity {
	public static final float HEIGHT = 0.5f;
	private static final double INNER = 0.3, OUTER = 0.75;

	/** Takes the jump away while held. */
	private static final Identifier NO_JUMP = Elementals.id("earth_trap");

	private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(EarthTrapEntity.class, EntityDataSerializers.INT);

	public EarthTrapEntity(EntityType<? extends EarthTrapEntity> type, Level level) {
		super(type, level);
	}

	public static EarthTrapEntity create(Level level, LivingEntity target, int ticks, BlockState block) {
		EarthTrapEntity trap = new EarthTrapEntity(ModEntities.EARTH_TRAP, level);
		Vec3 feet = target.position();
		trap.setup(new Vec3(feet.x, Math.floor(feet.y + 0.01), feet.z), target.getYRot(), HEIGHT, ticks, block);
		trap.entityData.set(DATA_TARGET, target.getId());
		return trap;
	}

	@Override
	protected boolean solid() {
		return false;
	}

	@Override
	public boolean sinksBack() {
		return false;
	}

	@Override
	protected void buildColumns(List<Column> out) {
		Vec3 base = base();
		int ground = baseGroundCell();
		int top = ground + (int) Math.round(shapeHeight() * N) - 1;
		for (int x = (int) Math.floor((base.x - OUTER) / S); x <= (int) Math.floor((base.x + OUTER) / S); x++) {
			for (int z = (int) Math.floor((base.z - OUTER) / S); z <= (int) Math.floor((base.z + OUTER) / S); z++) {
				double r = Math.hypot((x + 0.5) * S - base.x, (z + 0.5) * S - base.z);
				if (r < INNER || r > OUTER - 0.1 * rough(x, 5, z)) continue;
				int t = top + (rough(x, 6, z) < 0.3 ? 1 : 0) - (rough(x, 7, z) < 0.3 ? 1 : 0) - (r > OUTER - 0.15 ? 1 : 0);
				out.add(new Column(x, z, ground, t));
			}
		}
	}

	/** Holds the trapped mob: it can't walk or jump. */
	@Override
	protected void tickStanding(ServerLevel level) {
		Entity e = level.getEntity(entityData.get(DATA_TARGET));
		if (!(e instanceof LivingEntity target) || !target.isAlive()) {
			crumble(level);
			return;
		}
		hold(target);
		// Pushed or knocked away: back to the trap.
		Vec3 base = base();
		double off = Math.hypot(target.getX() - base.x, target.getZ() - base.z);
		if (target instanceof ServerPlayer player) {
			if (off > 0.3) player.teleportTo(base.x, player.getY(), base.z);
		} else if (off > 0.02) {
			target.setPos(base.x, target.getY(), base.z);
		}
	}

	/** Lets a held mob jump again. */
	public static void release(LivingEntity target) {
		AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) jump.removeModifier(NO_JUMP);
	}

	@Override
	protected void onCrumble(ServerLevel level) {
		if (level.getEntity(entityData.get(DATA_TARGET)) instanceof LivingEntity target) release(target);
	}

	/** Keeps a mob in place for the next tick. */
	public static void hold(LivingEntity target) {
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 3, 9, false, false, false));
		AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null && !jump.hasModifier(NO_JUMP)) jump.addTransientModifier(new AttributeModifier(NO_JUMP, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		Vec3 v = target.getDeltaMovement();
		target.setDeltaMovement(0, Math.min(v.y, 0), 0);
		target.needsSync = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_TARGET, -1);
	}
}
