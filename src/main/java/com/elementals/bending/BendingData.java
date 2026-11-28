package com.elementals.bending;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Bending progress saved on the player and synced to that player's client.
 * Chi is kept separately in {@link com.elementals.chi.ChiData} because it changes often.
 *
 * @param style         current bending style, empty until chosen on first join
 * @param level         bending level, 1-50
 * @param learnedSkills skills learned (from skill books, later phases)
 * @param mastered      styles the player has mastered
 * @param receivedGuide whether the player already got the Bending Basics book in this world
 */
public record BendingData(Optional<BendingStyle> style, int level, Set<Identifier> learnedSkills, Set<BendingStyle> mastered,
						  boolean receivedGuide) {
	public static final BendingData DEFAULT = new BendingData(Optional.empty(), BendingLevels.MIN_LEVEL, Set.of(), Set.of(), false);

	public static final Codec<BendingData> CODEC = RecordCodecBuilder.create(i -> i.group(
			BendingStyle.CODEC.optionalFieldOf("style").forGetter(BendingData::style),
			Codec.INT.optionalFieldOf("level", BendingLevels.MIN_LEVEL).forGetter(BendingData::level),
			Identifier.CODEC.listOf().<Set<Identifier>>xmap(Set::copyOf, List::copyOf)
					.optionalFieldOf("learned_skills", Set.of()).forGetter(BendingData::learnedSkills),
			BendingStyle.CODEC.listOf().<Set<BendingStyle>>xmap(Set::copyOf, List::copyOf)
					.optionalFieldOf("mastered", Set.of()).forGetter(BendingData::mastered),
			Codec.BOOL.optionalFieldOf("received_guide", false).forGetter(BendingData::receivedGuide)
	).apply(i, BendingData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, BendingData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.optional(BendingStyle.STREAM_CODEC), BendingData::style,
			ByteBufCodecs.VAR_INT, BendingData::level,
			ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Set<Identifier>>collection(HashSet::new, Identifier.STREAM_CODEC), BendingData::learnedSkills,
			ByteBufCodecs.<RegistryFriendlyByteBuf, BendingStyle, Set<BendingStyle>>collection(HashSet::new, BendingStyle.STREAM_CODEC), BendingData::mastered,
			ByteBufCodecs.BOOL, BendingData::receivedGuide,
			BendingData::new);

	public BendingData {
		level = BendingLevels.clamp(level);
		learnedSkills = Set.copyOf(learnedSkills);
		mastered = Set.copyOf(mastered);
	}

	public BendingData withStyle(Optional<BendingStyle> newStyle) {
		return new BendingData(newStyle, level, learnedSkills, mastered, receivedGuide);
	}

	public BendingData withLevel(int newLevel) {
		return new BendingData(style, newLevel, learnedSkills, mastered, receivedGuide);
	}

	public BendingData withLearnedSkill(Identifier skill, boolean learned) {
		Set<Identifier> skills = new HashSet<>(learnedSkills);
		if (learned) skills.add(skill);
		else skills.remove(skill);
		return new BendingData(style, level, skills, mastered, receivedGuide);
	}

	public BendingData withReceivedGuide(boolean received) {
		return new BendingData(style, level, learnedSkills, mastered, received);
	}
}
