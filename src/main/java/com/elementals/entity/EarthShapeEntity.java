package com.elementals.entity;

import com.elementals.earth.EarthMaterials;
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
	/** Up (overshooting a little) in this many ticks, then it settles back over as many again, with a thud. */
	public static final int RISE_TICKS = 4, SETTLE_TICKS = 4;
	/** How far it overshoots, as a part of its height. */
	public static final double OVERSHOOT = 0.1;
	public static final int CRUMBLE_TICKS = 10;
	protected static final int N = WaterGrid.CELLS_PER_BLOCK;
	protected static final double S = WaterGrid.CUBE;

	/** What it is made of (see {@link EarthMaterials}): top, surface, surface2, stone, stone2. */
	private static final EntityDataAccessor<Integer> DATA_TOP = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURFACE2 = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STONE2 = SynchedEntityData.defineId(EarthShapeEntity.class, EntityDataSerializers.INT);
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
	/** {@link #standingBoxes()}, for these columns. */
	private List<AABB> standingBoxes;
	private List<Column> standingBoxesFor;
	/** {@link #materials()}, worked out once (it is asked for every cube). */
	private EarthMaterials materials;
	private int crumbleStart = -1;
	/** Client side: the crumbling pieces were already thrown off. */
	public boolean clientCrumbled;

	protected EarthShapeEntity(EntityType<? extends EarthShapeEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Sets where and how it stands (server side, before it is added to the world). */
	protected void setup(Vec3 base, float yaw, float height, int life, EarthMaterials materials) {
		setPos(base);
		entityData.set(DATA_BASE, new Vector3f((float) base.x, (float) base.y, (float) base.z));
		entityData.set(DATA_YAW, yaw);
		entityData.set(DATA_HEIGHT, height);
		entityData.set(DATA_LIFE, life);
		int[] ids = materials.ids();
		entityData.set(DATA_TOP, ids[0]);
		entityData.set(DATA_SURFACE, ids[1]);
		entityData.set(DATA_SURFACE2, ids[2]);
		entityData.set(DATA_STONE, ids[3]);
		entityData.set(DATA_STONE2, ids[4]);
	}

	/** What it is made of. */
	public EarthMaterials materials() {
		if (materials != null) return materials;
		return materials = EarthMaterials.fromIds(entityData.get(DATA_TOP), entityData.get(DATA_SURFACE), entityData.get(DATA_SURFACE2),
				entityData.get(DATA_STONE), entityData.get(DATA_STONE2));
	}

	/** Its main material (for loose pieces). */
	public BlockState block() {
		return materials().surface();
	}

	/** The material of a cube: stone at the base, the surface material above, grass on top (see EarthMaterials). */
	public BlockState materialAt(Column c, int y) {
		double height = (y - baseGroundCell()) / Math.max(1.0, shapeHeight() * N);
		return materials().pick(c.x(), y, c.z(), height, y == c.top());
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
		// Shoots up fast (easing out), overshoots a little, then settles back with a thud.
		if (age < RISE_TICKS) {
			double k = age / RISE_TICKS;
			return (1 - (1 - k) * (1 - k)) * (1 + OVERSHOOT);
		}
		return 1 + OVERSHOOT * (1 - smooth((age - RISE_TICKS) / SETTLE_TICKS));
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
		if (!isCrumbling() && tickCount == RISE_TICKS + SETTLE_TICKS / 2) onSettle(level);
		if (!isCrumbling()) tickStanding(level);
	}

	/** Server side, every tick while it stands. */
	protected void tickStanding(ServerLevel level) {
	}

	/** How hard the camera shakes when it settles (0 = not at all). */
	protected float shake() {
		return 0;
	}

	/** It settles with a thud: a heavy slam, dust at the base and the camera shake. */
	protected void onSettle(ServerLevel level) {
		com.elementals.ability.earth.EarthFx.thud(level, base(), dustRadius(), block(), shake());
	}

	/** How wide the dust ring at the base is. */
	protected float dustRadius() {
		return 1.2f;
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
		double p = progress(0), before = progress(-1);
		AABB area = new AABB(base(), base()).inflate(2.5, 0, 2.5).expandTowards(0, shapeHeight() + 1, 0);
		for (Entity e : level().getEntitiesOfClass(Entity.class, area.inflate(0, 1, 0), e -> !(e instanceof EarthShapeEntity) && !e.noPhysics)) {
			boolean mine = level().isClientSide() ? e instanceof Player && e.isLocalInstanceAuthoritative() : !(e instanceof Player);
			if (!mine) continue;
			AABB box = e.getBoundingBox();
			double standTop = Double.NEGATIVE_INFINITY, lastTop = Double.NEGATIVE_INFINITY;
			for (Column c : columns()) {
				double x0 = c.x() * S, z0 = c.z() * S;
				if (box.maxX <= x0 || box.minX >= x0 + S || box.maxZ <= z0 || box.minZ >= z0 + S) continue;
				standTop = Math.max(standTop, (topAt(c, p) + 1) * S);
				lastTop = Math.max(lastTop, (topAt(c, Math.max(0, before)) + 1) * S);
			}
			if (standTop == Double.NEGATIVE_INFINITY) continue;
			// On (or sinking into) the rising top: move up onto it. It rises fast, so compare with where the top was a
			// tick ago.
			if (box.minY < standTop && box.minY > Math.min(standTop, lastTop) - 1.2) {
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
		// Standing at full height: a few merged boxes (asked for by every entity moving nearby, every tick).
		if (p == 1) {
			for (AABB box : standingBoxes()) {
				if (box.intersects(area)) out.add(Shapes.create(box));
			}
			return;
		}
		for (Column c : columns()) {
			double x0 = c.x() * S, z0 = c.z() * S;
			if (area.maxX <= x0 || area.minX >= x0 + S || area.maxZ <= z0 || area.minZ >= z0 + S) continue;
			int top = topAt(c, p);
			AABB box = new AABB(x0, bottom(c) * S, z0, x0 + S, (top + 1) * S, z0 + S);
			if (top >= bottom(c) && box.intersects(area)) out.add(Shapes.create(box));
		}
	}

	/** The shape at full height as boxes: neighbouring columns with the same bottom and top merged into rectangles. */
	private List<AABB> standingBoxes() {
		List<Column> cols = columns();
		if (standingBoxes != null && standingBoxesFor == cols) return standingBoxes;
		// Columns by their (bottom, top), then each group cut into rectangles over x and z.
		java.util.Map<Long, java.util.Set<Long>> groups = new java.util.HashMap<>();
		for (Column c : cols) {
			if (c.top() < bottom(c)) continue;
			groups.computeIfAbsent(((long) bottom(c) << 32) | (c.top() & 0xFFFFFFFFL), k -> new java.util.HashSet<>()).add(columnKey(c.x(), c.z()));
		}
		List<AABB> boxes = new ArrayList<>();
		for (var group : groups.entrySet()) {
			int y0 = (int) (group.getKey() >> 32), y1 = (int) (long) group.getKey();
			java.util.Set<Long> left = new java.util.HashSet<>(group.getValue());
			List<Long> sorted = new ArrayList<>(left);
			sorted.sort((a, b) -> WallShape.kx(a) != WallShape.kx(b) ? Integer.compare(WallShape.kx(a), WallShape.kx(b)) : Integer.compare(WallShape.kz(a), WallShape.kz(b)));
			for (long k : sorted) {
				if (!left.contains(k)) continue;
				int x = WallShape.kx(k), z = WallShape.kz(k);
				int dz = 1;
				while (left.contains(columnKey(x, z + dz))) dz++;
				int dx = 1;
				grow:
				while (true) {
					for (int j = 0; j < dz; j++) if (!left.contains(columnKey(x + dx, z + j))) break grow;
					dx++;
				}
				for (int i = 0; i < dx; i++) for (int j = 0; j < dz; j++) left.remove(columnKey(x + i, z + j));
				boxes.add(new AABB(x * S, y0 * S, z * S, (x + dx) * S, (y1 + 1) * S, (z + dz) * S));
			}
		}
		standingBoxes = boxes;
		standingBoxesFor = cols;
		return boxes;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		// The shape depends on the synced values (also a subclass's), so it is worked out again.
		if (!accessor.equals(DATA_CRUMBLING)) {
			columns = null;
			materials = null;
		}
		if (accessor.equals(DATA_CRUMBLING) && isCrumbling() && crumbleStart < 0) crumbleStart = tickCount;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		int[] ids = EarthMaterials.DEFAULT.ids();
		builder.define(DATA_TOP, ids[0]);
		builder.define(DATA_SURFACE, ids[1]);
		builder.define(DATA_SURFACE2, ids[2]);
		builder.define(DATA_STONE, ids[3]);
		builder.define(DATA_STONE2, ids[4]);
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
