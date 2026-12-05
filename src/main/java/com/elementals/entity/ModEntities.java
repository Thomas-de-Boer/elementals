package com.elementals.entity;

import com.elementals.Elementals;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types. */
public final class ModEntities {
	public static final EntityType<WaterBallEntity> WATER_BALL = register("water_ball",
			EntityType.Builder.<WaterBallEntity>of(WaterBallEntity::new, MobCategory.MISC).sized(0.4f, 0.4f));
	public static final EntityType<WaterWallEntity> WATER_WALL = register("water_wall",
			EntityType.Builder.<WaterWallEntity>of(WaterWallEntity::new, MobCategory.MISC).sized(3f, 3f));
	public static final EntityType<SpillWaveEntity> SPILL_WAVE = register("spill_wave",
			EntityType.Builder.<SpillWaveEntity>of(SpillWaveEntity::new, MobCategory.MISC).sized(10f, 0.5f));
	public static final EntityType<IceShardEntity> ICE_SHARD = register("ice_shard",
			EntityType.Builder.<IceShardEntity>of(IceShardEntity::new, MobCategory.MISC).sized(0.25f, 0.25f));

	public static final EntityType<RockEntity> ROCK = register("rock",
			EntityType.Builder.<RockEntity>of(RockEntity::new, MobCategory.MISC).sized(0.6f, 0.6f));

	public static final EntityType<EarthWallEntity> EARTH_WALL = register("earth_wall",
			EntityType.Builder.<EarthWallEntity>of(EarthWallEntity::new, MobCategory.MISC).sized(3f, 3f));
	public static final EntityType<EarthPillarEntity> EARTH_PILLAR = register("earth_pillar",
			EntityType.Builder.<EarthPillarEntity>of(EarthPillarEntity::new, MobCategory.MISC).sized(1f, 3f));
	public static final EntityType<EarthTrapEntity> EARTH_TRAP = register("earth_trap",
			EntityType.Builder.<EarthTrapEntity>of(EarthTrapEntity::new, MobCategory.MISC).sized(1.5f, 0.5f));

	public static final EntityType<EarthArmorEntity> EARTH_ARMOR = register("earth_armor",
			EntityType.Builder.<EarthArmorEntity>of(EarthArmorEntity::new, MobCategory.MISC).sized(0.6f, 1.8f));

	public static final EntityType<WaterPuddleEntity> WATER_PUDDLE = register("water_puddle",
			EntityType.Builder.<WaterPuddleEntity>of(WaterPuddleEntity::new, MobCategory.MISC).sized(1.5f, 0.2f));

	public static final EntityType<HeldWaterEntity> HELD_WATER = register("held_water",
			EntityType.Builder.<HeldWaterEntity>of(HeldWaterEntity::new, MobCategory.MISC).sized(0.8f, 0.8f));

	// Fire: drawn from the owner, synced every tick.
	public static final EntityType<FireStreamEntity> FIRE_STREAM = register("fire_stream",
			EntityType.Builder.<FireStreamEntity>of(FireStreamEntity::new, MobCategory.MISC).sized(1f, 1f), 1);

	public static final EntityType<FireCometEntity> FIRE_COMET = register("fire_comet",
			EntityType.Builder.<FireCometEntity>of(FireCometEntity::new, MobCategory.MISC).sized(1.5f, 1.5f), 1);
	public static final EntityType<DancingDragonEntity> DANCING_DRAGON = register("dancing_dragon",
			EntityType.Builder.<DancingDragonEntity>of(DancingDragonEntity::new, MobCategory.MISC).sized(1f, 1f), 1);

	// Air: they move every tick, so they are synced every tick.
	public static final EntityType<TornadoEntity> TORNADO = register("tornado",
			EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC).sized(1.5f, 4f), 1);
	public static final EntityType<TornadoShieldEntity> TORNADO_SHIELD = register("tornado_shield",
			EntityType.Builder.<TornadoShieldEntity>of(TornadoShieldEntity::new, MobCategory.MISC).sized(4f, 4f), 1);

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		return register(name, builder, 10);
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder, int updateInterval) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Elementals.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder
				.noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(updateInterval).build(key));
	}

	public static void init() {
		// Loads the class so the entity types are registered.
	}
}
