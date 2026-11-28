package com.elementals.ability;

import com.elementals.bending.BendingData;
import com.elementals.bending.BendingStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Shared base for all bending abilities. Abilities run on the server only.
 * The player picks one on the ability wheel, then enters its key sequence (max 5 keys).
 * See docs/Mechanics/Controls.md.
 */
public abstract class Ability {
	public static final int MAX_SEQUENCE_LENGTH = 5;

	private final Identifier id;
	private final Optional<BendingStyle> style;
	private final float chiCost;
	private final List<BendKey> sequence;

	/**
	 * @param style    the style this ability belongs to, or empty for any style (only for the test ability)
	 * @param chiCost  chi used when the ability goes off
	 * @param sequence the key sequence, 1 to 5 keys
	 */
	protected Ability(Identifier id, Optional<BendingStyle> style, float chiCost, List<BendKey> sequence) {
		if (sequence.isEmpty() || sequence.size() > MAX_SEQUENCE_LENGTH) {
			throw new IllegalArgumentException("Sequence for " + id + " must be 1-" + MAX_SEQUENCE_LENGTH + " keys");
		}
		this.id = id;
		this.style = style;
		this.chiCost = chiCost;
		this.sequence = List.copyOf(sequence);
	}

	public Identifier id() {
		return id;
	}

	public Optional<BendingStyle> style() {
		return style;
	}

	public float chiCost() {
		return chiCost;
	}

	public List<BendKey> sequence() {
		return sequence;
	}

	public String translationKey() {
		return "ability." + id.getNamespace() + "." + id.getPath();
	}

	public Component displayName() {
		return Component.translatable(translationKey());
	}

	/** Whether this player can use the ability. Later this will also check learned skills. */
	public boolean isAvailableTo(BendingData data) {
		if (data.style().isEmpty()) return false;
		return style.isEmpty() || style.equals(data.style());
	}

	/** Sequence done right: the ability does exactly what it should. */
	protected abstract void onSuccess(ServerPlayer player);

	/** Wrong sequence: you hit yourself. */
	protected abstract void onBackfire(ServerPlayer player);

	/** Wrong sequence: you completely miss. */
	protected abstract void onMiss(ServerPlayer player);

	/** Wrong sequence: the ability fires in {@code direction} (a random unit vector) instead. */
	protected abstract void onRandomDirection(ServerPlayer player, Vec3 direction);

	/** Wrong sequence: the element goes wild around you. */
	protected abstract void onSpill(ServerPlayer player);

	/** Wrong sequence: the ability works, but much weaker than normal. */
	protected abstract void onWeak(ServerPlayer player);

	/** Wrong sequence: nothing happens, but chi is used. Override to add effects such as a puff of smoke. */
	protected void onFizzle(ServerPlayer player) {
	}

	void runFailure(ServerPlayer player, FailureOutcome outcome) {
		switch (outcome) {
			case BACKFIRE -> onBackfire(player);
			case MISS -> onMiss(player);
			case RANDOM_DIRECTION -> {
				var random = player.getRandom();
				Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
				onRandomDirection(player, dir.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : dir.normalize());
			}
			case SPILL -> onSpill(player);
			case FIZZLE -> onFizzle(player);
			case WEAK -> onWeak(player);
			case NOTHING -> {
			}
		}
	}
}
