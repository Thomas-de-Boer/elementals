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

	public static final EntityType<WaterOrbitEntity> WATER_ORBIT = register("water_orbit",
			EntityType.Builder.<WaterOrbitEntity>of(WaterOrbitEntity::new, MobCategory.MISC).sized(2.4f, 0.5f));

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Elementals.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder
				.noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(10).build(key));
	}

	public static void init() {
		// Loads the class so the entity types are registered.
	}
}
