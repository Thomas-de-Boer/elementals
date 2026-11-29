package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * The rock plates of Earth Armor, drawn on the wearer while they have the effect. It follows the wearer and crumbles
 * off when the effect ends. Only for the look: the effect does the work (see {@link ModEffects#EARTH_ARMOR}).
 * See docs/Bending Styles/Earth Abilities/Earth Armor.md.
 */
public class EarthArmorEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BLOCK = SynchedEntityData.defineId(EarthArmorEntity.class, EntityDataSerializers.INT);

	public EarthArmorEntity(EntityType<? extends EarthArmorEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Puts the plates on {@code wearer} (or changes their look if they already have them). */
	public static void cover(ServerLevel level, LivingEntity wearer, BlockState block) {
		List<EarthArmorEntity> existing = level.getEntitiesOfClass(EarthArmorEntity.class, wearer.getBoundingBox().inflate(2),
				a -> a.ownerId() == wearer.getId());
		if (!existing.isEmpty()) {
			existing.getFirst().entityData.set(DATA_BLOCK, Block.getId(block));
			return;
		}
		EarthArmorEntity armor = new EarthArmorEntity(ModEntities.EARTH_ARMOR, level);
		armor.setPos(wearer.position());
		armor.entityData.set(DATA_OWNER, wearer.getId());
		armor.entityData.set(DATA_BLOCK, Block.getId(block));
		level.addFreshEntity(armor);
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public BlockState block() {
		return Block.stateById(entityData.get(DATA_BLOCK));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		Entity owner = level.getEntity(ownerId());
		if (!(owner instanceof LivingEntity wearer) || !wearer.isAlive() || !wearer.hasEffect(ModEffects.EARTH_ARMOR)) {
			// The plates crumble and fall off.
			EarthFx.crumble(level, owner != null ? owner.position().add(0, 1, 0) : position(), 14, block());
			discard();
			return;
		}
		setPos(wearer.position());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_BLOCK, Block.getId(Blocks.STONE.defaultBlockState()));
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
