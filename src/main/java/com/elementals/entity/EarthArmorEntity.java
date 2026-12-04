package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
import com.elementals.earth.EarthMaterials;
import com.elementals.effect.ModEffects;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * The rock plates of Earth Armor, drawn on the wearer while they have the effect: a chest and a back plate, shoulder
 * pads, forearm and shin guards that move with the arms and legs, mostly stone with the ground's surface material
 * mixed in. At a high level in the ability a few rocks also circle the wearer. It follows the wearer and crumbles off
 * when the effect ends. Only for the look: the effect does the work (see {@link ModEffects#EARTH_ARMOR}).
 * See docs/Bending Styles/Earth Abilities/Earth Armor.md.
 */
public class EarthArmorEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_TOP = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE2 = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE2 = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	/** True if rocks circle the wearer (from level 25 to 30 in the ability a growing chance, always from 30). */
	private static final EntityDataAccessor<Boolean> DATA_ROCKS = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.BOOLEAN);

	public EarthArmorEntity(EntityType<? extends EarthArmorEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Puts the plates on {@code wearer} (or changes them if they already have them). */
	public static void cover(ServerLevel level, LivingEntity wearer, EarthMaterials materials, boolean rocks) {
		List<EarthArmorEntity> existing = level.getEntitiesOfClass(EarthArmorEntity.class, wearer.getBoundingBox().inflate(2),
				a -> a.ownerId() == wearer.getId());
		EarthArmorEntity armor = existing.isEmpty() ? new EarthArmorEntity(ModEntities.EARTH_ARMOR, level) : existing.getFirst();
		int[] ids = materials.ids();
		armor.entityData.set(DATA_TOP, ids[0]);
		armor.entityData.set(DATA_SURFACE, ids[1]);
		armor.entityData.set(DATA_SURFACE2, ids[2]);
		armor.entityData.set(DATA_STONE, ids[3]);
		armor.entityData.set(DATA_STONE2, ids[4]);
		armor.entityData.set(DATA_ROCKS, rocks);
		if (!existing.isEmpty()) return;
		armor.setPos(wearer.position());
		armor.entityData.set(DATA_OWNER, wearer.getId());
		level.addFreshEntity(armor);
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public EarthMaterials materials() {
		return EarthMaterials.fromIds(entityData.get(DATA_TOP), entityData.get(DATA_SURFACE), entityData.get(DATA_SURFACE2),
				entityData.get(DATA_STONE), entityData.get(DATA_STONE2));
	}

	/** The main material (for the pieces when it crumbles off). */
	public BlockState block() {
		return materials().stone();
	}

	public boolean circlingRocks() {
		return entityData.get(DATA_ROCKS);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		Entity owner = level.getEntity(ownerId());
		if (!(owner instanceof LivingEntity wearer) || !wearer.isAlive() || !wearer.hasEffect(ModEffects.EARTH_ARMOR)) {
			// The plates crumble and fall off.
			EarthFx.crumble(level, owner != null ? owner.position().add(0, 1, 0) : position(), 20, block());
			discard();
			return;
		}
		setPos(wearer.position());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		int[] ids = EarthMaterials.DEFAULT.ids();
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_TOP, ids[0]);
		builder.define(DATA_SURFACE, ids[1]);
		builder.define(DATA_SURFACE2, ids[2]);
		builder.define(DATA_STONE, ids[3]);
		builder.define(DATA_STONE2, ids[4]);
		builder.define(DATA_ROCKS, false);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE_ENTITY;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}
}
