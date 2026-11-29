package com.elementals.entity;

import com.elementals.water.WallShape;
import com.elementals.water.WaterGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * A shape of rock that rises out of the ground, stands for a while and then crumbles or sinks back (the Earth Wall,
 * Earth Pillar and Earth Trap). It is made of columns of cubes on the shared 1/8-block grid, worked out the same
 * way on server and client from the synced values, so what is drawn is what is solid. Entities standing on top
 * are lifted while it rises. The terrain never changes. See docs/Bending Styles/Earth Abilities.md.
 */
public abstract class EarthShapeEntity extends Entity implements SolidShape {
	public static final int RISE_TICKS = 5;
	public static final int CRUMBLE_TICKS = 10;
	protected static final int N = WaterGrid.CELLS_PER_BLOCK;
	protected static final double S = WaterGrid.CUBE;

	private static final EntityDataAccessor<Integer> DATA_BLOCK = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	/** Where it stands: (x, ground top y, z). */
	private static final EntityDataAccessor<Vector3fc> DATA_BASE = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.FLOAT);
	/** Full height in blocks. */
	private static final EntityDataAccessor<Float> DATA_HEIGHT = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.FLOAT);
	/** Ticks before it crumbles (rising included). */
	private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_CRUMBLING = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.BOOLEAN);

	/** One column of cubes: x, z, the cube its ground is at, and its top cube at full height. */
	public record Column(int x, int z, int ground, int top) {
	}

	private List<Column> columns;
	private int crumbleStart = -1;
	/** Client side: the crumbling pieces were already thrown off. */
	public boolean clientCrumbled;

	protected EarthShapeEntity(EntityType<? extends EarthShapeEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Sets where and how it stands (server side, before it is added to the world). */
	protected void setup(Vec3 base, float yaw, float height, int life, BlockState block) {
		setPos(base);
		entityData.set(DATA_BASE, new Vector3f((float) base.x, (float) base.y, (float) base.z));
		entityData.set(DATA_YAW, yaw);
		entityData.set(DATA_HEIGHT, height);
		entityData.set(DATA_LIFE, life);
		entityData.set(DATA_BLOCK, Block.getId(block));
	}

	public BlockState block() {
		return Block.stateById(entityData.get(DATA_BLOCK));
	}

	public Vec3 base() {
		Vector3fc b = entityData.get(DATA_BASE);
		return new Vec3(b.x(), b.y(), b.z());
	}

	public float yaw() {
		return entityData.get(DATA_YAW);
	}

	public float shapeHeight() {
		return entityData.get(DATA_HEIGHT);
	}

	public boolean isCrumbling() {
		return entityData.get(DATA_CRUMBLING);
	}

	/** Its forward direction (level), from the yaw it was raised with. */
	public Vec3 forward() {
		double yaw = Math.toRadians(yaw());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	/** True if it is solid to walk against. */
	protected abstract boolean solid();

	/** True if it sinks back into the ground at the end (a pillar); otherwise it crumbles into pieces. */
	public abstract boolean sinksBack();

	/** The columns at full height. Called once, the same on both sides. */
	protected abstract void buildColumns(List<Column> out);

	/** The columns at full height (cached). */
	public List<Column> columns() {
		if (columns == null) {
			List<Column> list = new ArrayList<>();
			buildColumns(list);
			columns = list;
		}
		return columns;
	}

	/** How far up it is now, 0 (in the ground) to 1 (full height). */
	public double progress(float partialTick) {
		double age = tickCount + partialTick;
		if (isCrumbling()) {
			if (!sinksBack()) return 0;
			double c = Math.max(0, age - crumbleStart) / CRUMBLE_TICKS;
			return 1 - smooth(c);
		}
		return smooth(age / RISE_TICKS);
	}

	private static double smooth(double v) {
		v = Math.max(0, Math.min(1, v));
		return v * v * (3 - 2 * v);
	}

	/** The top cube of a column at this progress. */
	public static int topAt(Column c, double progress) {
		return c.ground() - 1 + (int) Math.round((c.top() - c.ground() + 1) * progress);
	}

	/** The cube where a column starts: a block into the ground, so it looks grown out of it on slopes. */
	public static int bottom(Column c) {
		return c.ground() - N;
	}

	/** The ground (in cubes) under a column: the top of the first solid block from {@code fromBlockY} down (4 blocks at most). */
	protected int groundCell(int cellX, int cellZ, int fromBlockY) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Math.floorDiv(cellX, N), fromBlockY, Math.floorDiv(cellZ, N));
		for (int i = 0; i < 6; i++) {
			if (level().getBlockState(pos).isSolid()) return (pos.getY() + 1) * N;
			pos.move(0, -1, 0);
		}
		return Integer.MIN_VALUE;
	}

	/** The cube of the base ground. */
	protected int baseGroundCell() {
		return (int) Math.round(base().y * N);
	}

	/** A stable pseudo-random number in [0, 1) for a cube, for rough edges. */
	protected double rough(int x, int y, int z) {
		double h = Math.sin(x * 127.1 + y * 311.7 + z * 74.7 + 13.3) * 43758.5453;
		return h - Math.floor(h);
	}

	@Override
	public void tick() {
		super.tick();
		liftStanding();
		if (!(level() instanceof ServerLevel level)) return;
		if (!isCrumbling() && tickCount >= entityData.get(DATA_LIFE)) crumble(level);
		if (isCrumbling() && tickCount - crumbleStart >= CRUMBLE_TICKS) {
			discard();
			return;
		}
		if (!isCrumbling()) tickStanding(level);
	}

	/** Server side, every tick while it stands. */
	protected void tickStanding(ServerLevel level) {
	}

	/** Called once when it starts crumbling (server). */
	protected void onCrumble(ServerLevel level) {
	}

	/** Starts crumbling (or sinking back). */
	public void crumble(ServerLevel level) {
		if (isCrumbling()) return;
		entityData.set(DATA_CRUMBLING, true);
		crumbleStart = tickCount;
		onCrumble(level);
		level.playSound(null, getX(), getY(), getZ(), sinksBack() ? SoundEvents.GRAVEL_STEP : SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1f, 0.8f);
	}

	/**
	 * Lifts what stands on top while it rises. The server moves mobs; each client moves its own player (players
	 * move themselves).
	 */
	private void liftStanding() {
		if (!solid() || isCrumbling()) return;
		double p = progress(0);
		AABB area = new AABB(base(), base()).inflate(2.5, 0, 2.5).expandTowards(0, shapeHeight() + 1, 0);
		for (Entity e : level().getEntitiesOfClass(Entity.class, area.inflate(0, 1, 0), e -> !(e instanceof EarthShapeEntity) && !e.noPhysics)) {
			boolean mine = level().isClientSide() ? e instanceof Player && e.isLocalInstanceAuthoritative() : !(e instanceof Player);
			if (!mine) continue;
			AABB box = e.getBoundingBox();
			double standTop = Double.NEGATIVE_INFINITY;
			for (Column c : columns()) {
				double x0 = c.x() * S, z0 = c.z() * S;
				if (box.maxX <= x0 || box.minX >= x0 + S || box.maxZ <= z0 || box.minZ >= z0 + S) continue;
				standTop = Math.max(standTop, (topAt(c, p) + 1) * S);
			}
			if (standTop == Double.NEGATIVE_INFINITY) continue;
			// On (or sinking into) the rising top: move up onto it.
			if (box.minY < standTop && box.minY > standTop - 1.2) {
				e.setPos(e.getX(), standTop, e.getZ());
				Vec3 v = e.getDeltaMovement();
				if (v.y < 0) e.setDeltaMovement(v.x, 0, v.z);
				e.setOnGround(true);
			}
		}
	}

	@Override
	public void addCollisions(AABB area, List<VoxelShape> out) {
		if (!solid()) return;
		double p = progress(0);
		if (p <= 0) return;
		for (Column c : columns()) {
			double x0 = c.x() * S, z0 = c.z() * S;
			if (area.maxX <= x0 || area.minX >= x0 + S || area.maxZ <= z0 || area.minZ >= z0 + S) continue;
			int top = topAt(c, p);
			AABB box = new AABB(x0, bottom(c) * S, z0, x0 + S, (top + 1) * S, z0 + S);
			if (top >= bottom(c) && box.intersects(area)) out.add(Shapes.create(box));
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_BASE) || accessor.equals(DATA_YAW) || accessor.equals(DATA_HEIGHT)) columns = null;
		if (accessor.equals(DATA_CRUMBLING) && isCrumbling() && crumbleStart < 0) crumbleStart = tickCount;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_BLOCK, Block.getId(Blocks.STONE.defaultBlockState()));
		builder.define(DATA_BASE, new Vector3f());
		builder.define(DATA_YAW, 0f);
		builder.define(DATA_HEIGHT, 3f);
		builder.define(DATA_LIFE, 100);
		builder.define(DATA_CRUMBLING, false);
	}

	/** Key of a column, for lookups. */
	protected static long columnKey(int x, int z) {
		return WallShape.key(x, 0, z);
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
