package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
import com.elementals.earth.EarthMaterials;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * A thrown rock (Rock Throw). It first pops up out of the ground (rising from under the ground to chest height), then
 * it is thrown. Hard: it breaks through a Water Wall at half damage and is a big hit on an Ice Wall. The client draws
 * it as a rough boulder made of the ground it came from: grass on top in grassy areas, stone underneath.
 * See docs/Bending Styles/Earth Abilities/Rock Throw.md.
 */
public class RockEntity extends BendingProjectile {
	/** The radius when none is given (the debug and failure rocks). */
	public static final double RADIUS = 0.4;
	private static final double KNOCKBACK = 0.4;

	private static final EntityDataAccessor<Integer> DATA_TOP = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE2 = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE2 = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.FLOAT);
	/** Popping up: from where (under the ground) to where (chest height), over how many ticks (0 = not popping). */
	private static final EntityDataAccessor<Vector3fc> DATA_POP_FROM = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3fc> DATA_POP_TO = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Integer> DATA_POP_TICKS = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);

	/** Server side: what happens when it is up (it is thrown). */
	private Consumer<RockEntity> onPopped;

	public RockEntity(EntityType<? extends RockEntity> type, Level level) {
		super(type, level);
	}

	public RockEntity(LivingEntity owner, Level level, float damage, BlockState block) {
		this(owner, level, damage, EarthMaterials.of(block), RADIUS);
	}

	public RockEntity(LivingEntity owner, Level level, float damage, EarthMaterials materials, double radius) {
		super(ModEntities.ROCK, owner, level, damage);
		int[] ids = materials.ids();
		entityData.set(DATA_TOP, ids[0]);
		entityData.set(DATA_SURFACE, ids[1]);
		entityData.set(DATA_SURFACE2, ids[2]);
		entityData.set(DATA_STONE, ids[3]);
		entityData.set(DATA_STONE2, ids[4]);
		entityData.set(DATA_RADIUS, (float) radius);
		refreshDimensions();
	}

	/** What the rock is made of. */
	public EarthMaterials materials() {
		return EarthMaterials.fromIds(entityData.get(DATA_TOP), entityData.get(DATA_SURFACE), entityData.get(DATA_SURFACE2),
				entityData.get(DATA_STONE), entityData.get(DATA_STONE2));
	}

	/** Its main material (for the pieces when it breaks). */
	public BlockState block() {
		return materials().surface();
	}

	public double radius() {
		return entityData.get(DATA_RADIUS);
	}

	/**
	 * Pops up from {@code from} (under the ground) to {@code to} over {@code ticks}, then runs {@code then} (which
	 * throws it). Server side, before it is added to the world.
	 */
	public void pop(Vec3 from, Vec3 to, int ticks, Consumer<RockEntity> then) {
		entityData.set(DATA_POP_FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
		entityData.set(DATA_POP_TO, new Vector3f((float) to.x, (float) to.y, (float) to.z));
		entityData.set(DATA_POP_TICKS, ticks);
		onPopped = then;
		setNoGravity(true);
		setPos(from);
	}

	/** True while it is still popping up. */
	public boolean popping(float partialTick) {
		return tickCount + partialTick < entityData.get(DATA_POP_TICKS);
	}

	/** Where the middle of the rock is while popping up: fast out of the ground, slowing down at the top. */
	public Vec3 popPosition(float partialTick) {
		Vector3fc a = entityData.get(DATA_POP_FROM), b = entityData.get(DATA_POP_TO);
		double k = Math.min(1, (tickCount + partialTick) / Math.max(1, entityData.get(DATA_POP_TICKS)));
		k = 1 - (1 - k) * (1 - k);
		return new Vec3(a.x() + (b.x() - a.x()) * k, a.y() + (b.y() - a.y()) * k, a.z() + (b.z() - a.z()) * k);
	}

	@Override
	public void tick() {
		int pop = entityData.get(DATA_POP_TICKS);
		if (!level().isClientSide() && pop > 0 && tickCount <= pop) {
			// Popping up: no flight yet.
			setDeltaMovement(Vec3.ZERO);
			setPos(popPosition(0).subtract(0, getBbHeight() / 2, 0));
			if (tickCount == pop && onPopped != null) {
				setNoGravity(false);
				onPopped.accept(this);
				onPopped = null;
			}
		}
		super.tick();
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		float size = (float) (radius() * 1.6);
		return EntityDimensions.fixed(size, size);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_RADIUS)) refreshDimensions();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		int[] ids = EarthMaterials.DEFAULT.ids();
		builder.define(DATA_TOP, ids[0]);
		builder.define(DATA_SURFACE, ids[1]);
		builder.define(DATA_SURFACE2, ids[2]);
		builder.define(DATA_STONE, ids[3]);
		builder.define(DATA_STONE2, ids[4]);
		builder.define(DATA_RADIUS, (float) RADIUS);
		builder.define(DATA_POP_FROM, new Vector3f());
		builder.define(DATA_POP_TO, new Vector3f());
		builder.define(DATA_POP_TICKS, 0);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.AIR;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.015;
	}

	/** Rock is hard: it breaks through a Water Wall, at half damage. */
	@Override
	public WallReaction wallReaction() {
		return WallReaction.PIERCE;
	}

	/** A big hit on an Ice Wall or Earth Wall. */
	@Override
	public int iceDamage() {
		return WaterWallEntity.BIG_HIT;
	}

	@Override
	public void hitWall(ServerLevel level, Vec3 at) {
		EarthFx.breakRock(level, at, 10, block());
		discard();
	}

	@Override
	protected void affect(ServerLevel level, Entity target) {
		Vec3 v = getDeltaMovement().normalize();
		target.push(v.x * KNOCKBACK, 0.1, v.z * KNOCKBACK);
		target.needsSync = true;
	}

	@Override
	protected void impact(ServerLevel level, HitResult hit) {
		EarthFx.breakRock(level, hit.getLocation(), 12, block());
		EarthFx.dust(level, hit.getLocation(), 0.6f, block());
	}
}
