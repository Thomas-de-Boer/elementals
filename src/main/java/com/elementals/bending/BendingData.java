package com.elementals.bending;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Bending progress saved on the player and synced to that player's client.
 * Chi is kept separately in {@link com.elementals.chi.ChiData} because it changes often.
 *
 * @param style         current bending style, empty until chosen on first join
 * @param abilityXp     XP per ability; its level comes from this (see {@link AbilityLevels})
 * @param learnedSkills skills learned from skill books
 * @param mastered      styles the player has mastered
 * @param receivedGuide whether the player already got the Bending Basics book in this world
 */
public record BendingData(Optional<BendingStyle> style, Map<Identifier, Integer> abilityXp, Set<Identifier> learnedSkills,
						  Set<BendingStyle> mastered, boolean receivedGuide) {
	public static final BendingData DEFAULT = new BendingData(Optional.empty(), Map.of(), Set.of(), Set.of(), false);

	// An old saved "level" is ignored: the level now comes from the ability levels.
	public static final Codec<BendingData> CODEC = RecordCodecBuilder.create(i -> i.group(
			BendingStyle.CODEC.optionalFieldOf("style").forGetter(BendingData::style),
			Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("ability_xp", Map.of()).forGetter(BendingData::abilityXp),
			Identifier.CODEC.listOf().<Set<Identifier>>xmap(Set::copyOf, List::copyOf)
					.optionalFieldOf("learned_skills", Set.of()).forGetter(BendingData::learnedSkills),
			BendingStyle.CODEC.listOf().<Set<BendingStyle>>xmap(Set::copyOf, List::copyOf)
					.optionalFieldOf("mastered", Set.of()).forGetter(BendingData::mastered),
			Codec.BOOL.optionalFieldOf("received_guide", false).forGetter(BendingData::receivedGuide)
	).apply(i, BendingData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, BendingData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.optional(BendingStyle.STREAM_CODEC), BendingData::style,
			ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Integer, Map<Identifier, Integer>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT), BendingData::abilityXp,
			ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Set<Identifier>>collection(HashSet::new, Identifier.STREAM_CODEC), BendingData::learnedSkills,
			ByteBufCodecs.<RegistryFriendlyByteBuf, BendingStyle, Set<BendingStyle>>collection(HashSet::new, BendingStyle.STREAM_CODEC), BendingData::mastered,
			ByteBufCodecs.BOOL, BendingData::receivedGuide,
			BendingData::new);

	public BendingData {
		abilityXp = Map.copyOf(abilityXp);
		learnedSkills = Set.copyOf(learnedSkills);
		mastered = Set.copyOf(mastered);
	}

	/** Your bender level (1-50): the average of your best 5 ability levels of your style. See {@link AbilityLevels#benderLevel}. */
	public int level() {
		return AbilityLevels.benderLevel(this);
	}

	/** XP of one ability. */
	public int xp(Identifier ability) {
		return abilityXp.getOrDefault(AbilityLevels.levelKey(ability), 0);
	}

	/** Level (1-50) of one ability. */
	public int abilityLevel(Identifier ability) {
		return AbilityLevels.level(xp(ability));
	}

	public BendingData withStyle(Optional<BendingStyle> newStyle) {
		return new BendingData(newStyle, abilityXp, learnedSkills, mastered, receivedGuide);
	}

	public BendingData withXp(Identifier ability, int xp) {
		Map<Identifier, Integer> map = new HashMap<>(abilityXp);
		map.put(AbilityLevels.levelKey(ability), Math.max(0, xp));
		return new BendingData(style, map, learnedSkills, mastered, receivedGuide);
	}

	public BendingData withLearnedSkill(Identifier skill, boolean learned) {
		Set<Identifier> skills = new HashSet<>(learnedSkills);
		if (learned) skills.add(skill);
		else skills.remove(skill);
		return new BendingData(style, abilityXp, skills, mastered, receivedGuide);
	}

	public BendingData withReceivedGuide(boolean received) {
		return new BendingData(style, abilityXp, learnedSkills, mastered, received);
	}
}
