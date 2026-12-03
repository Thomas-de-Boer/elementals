package com.elementals.ability;

import com.elementals.bending.BendingData;
import com.elementals.bending.BendingStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shared base for all bending abilities. Abilities run on the server only.
 * The player picks one on the ability wheel, then enters its key sequence (max 5 keys).
 * See docs/Mechanics/Controls.md.
 */
public abstract class Ability {
	public static final int MAX_SEQUENCE_LENGTH = 5;

	private final Identifier id;
	private final BendingStyle style;
	private final float chiCost;
	private final List<BendKey> sequence;
	private final boolean requiresLearning;

	/**
	 * @param style            the style this ability belongs to
	 * @param chiCost          chi used when the ability goes off
	 * @param sequence         the key sequence, 1 to 5 keys
	 * @param requiresLearning false for starter abilities, true for abilities learned from a skill book
	 */
	protected Ability(Identifier id, BendingStyle style, float chiCost, List<BendKey> sequence, boolean requiresLearning) {
		// Empty is allowed for abilities done another way (the Ice Wall: right click), see hasSequence().
		if (sequence.size() > MAX_SEQUENCE_LENGTH) {
			throw new IllegalArgumentException("Sequence for " + id + " must be at most " + MAX_SEQUENCE_LENGTH + " keys");
		}
		this.id = id;
		this.style = style;
		this.chiCost = chiCost;
		this.sequence = List.copyOf(sequence);
		this.requiresLearning = requiresLearning;
	}

	public Identifier id() {
		return id;
	}

	public BendingStyle style() {
		return style;
	}

	public float chiCost() {
		return chiCost;
	}

	public List<BendKey> sequence() {
		return sequence;
	}

	/** False for abilities without a key sequence (like the Ice Wall, done with right click): not on the wheel, never fired. */
	public boolean hasSequence() {
		return !sequence.isEmpty();
	}

	/** True if this ability must be learned from a skill book before it shows on the wheel. */
	public boolean requiresLearning() {
		return requiresLearning;
	}

	public String translationKey() {
		return "ability." + id.getNamespace() + "." + id.getPath();
	}

	public Component displayName() {
		return Component.translatable(translationKey());
	}

	/** The first key of a sequence for this ability was typed (water: the water may start circling you). */
	public void onTypingStarted(ServerPlayer player) {
	}

	/** The typed sequence for this ability ended: fired, burned or switched away. */
	public void onTypingEnded(ServerPlayer player) {
	}

	/** This player's level in this ability. */
	public int level(net.minecraft.world.entity.player.Player player) {
		return com.elementals.bending.BendingAttachments.get(player).abilityLevel(id);
	}

	/** Damage and strength factor at this player's level (about 37% at level 1, 100% at 50). See AbilityLevels. */
	public double power(net.minecraft.world.entity.player.Player player) {
		return com.elementals.bending.AbilityLevels.power(level(player));
	}

	/** Range and size factor at this player's level (about 61% at level 1, 100% at 50). */
	public double size(net.minecraft.world.entity.player.Player player) {
		return com.elementals.bending.AbilityLevels.size(level(player));
	}

	/** Whether this player can use the ability: it must be their style, and learned if it needs learning. */
	public boolean isAvailableTo(BendingData data) {
		if (data.style().isEmpty() || data.style().get() != style) return false;
		return !requiresLearning || data.learnedSkills().contains(id);
	}

	/**
	 * Checked before any chi is used. Return false (and tell the player why) to stop the ability,
	 * for example when there is no water nearby.
	 */
	protected boolean canFire(ServerPlayer player) {
		return true;
	}

	/** Called right after chi is used for this ability, for extra costs such as water pouch uses. */
	protected void onChiUsed(ServerPlayer player) {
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
