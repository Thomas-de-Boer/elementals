package com.elementals.ability;

import com.elementals.ability.earth.EarthArmorAbility;
import com.elementals.ability.earth.EarthPillarAbility;
import com.elementals.ability.earth.EarthTrapAbility;
import com.elementals.ability.earth.EarthWallAbility;
import com.elementals.ability.earth.RockThrowAbility;
import com.elementals.ability.earth.ShockwaveAbility;
import com.elementals.ability.water.FreezeAbility;
import com.elementals.ability.water.IceSpikesAbility;
import com.elementals.ability.water.IceWallAbility;
import com.elementals.ability.water.PushPullAbility;
import com.elementals.ability.water.WaterBallAbility;
import com.elementals.ability.water.WaterWallAbility;
import com.elementals.ability.water.WaterWhipAbility;
import com.elementals.bending.BendingData;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All abilities, by id, in wheel order. Loaded on both client (for the wheel) and server. */
public final class Abilities {
	private static final Map<Identifier, Ability> ABILITIES = new LinkedHashMap<>();

	// Water: starter abilities. See docs/Bending Styles/Water Abilities.md.
	public static final Ability PUSH_PULL = register(new PushPullAbility());
	public static final Ability WATER_WHIP = register(new WaterWhipAbility());
	public static final Ability WATER_BALL = register(new WaterBallAbility());
	public static final Ability WATER_WALL = register(new WaterWallAbility());
	// Water: learned from skill books.
	public static final Ability FREEZE = register(new FreezeAbility());
	public static final Ability ICE_WALL = register(new IceWallAbility());
	public static final Ability ICE_SPIKES = register(new IceSpikesAbility());

	// Earth: starter abilities. See docs/Bending Styles/Earth Abilities.md.
	public static final Ability ROCK_THROW = register(new RockThrowAbility());
	public static final Ability EARTH_WALL = register(new EarthWallAbility());
	public static final Ability EARTH_PILLAR = register(new EarthPillarAbility());
	public static final Ability SHOCKWAVE = register(new ShockwaveAbility());
	// Earth: learned from skill books.
	public static final Ability EARTH_ARMOR = register(new EarthArmorAbility());
	public static final Ability EARTH_TRAP = register(new EarthTrapAbility());

	// Air: starter abilities. See docs/Bending Styles/Air Abilities.md.
	public static final Ability AIR_BLAST = register(new com.elementals.ability.air.AirBlastAbility());
	public static final Ability AIR_SWIPE = register(new com.elementals.ability.air.AirSwipeAbility());
	public static final Ability AIR_JUMP = register(new com.elementals.ability.air.AirJumpAbility());
	// Air: learned from skill books.
	public static final Ability TORNADO = register(new com.elementals.ability.air.TornadoAbility());
	public static final Ability AIR_SUCTION = register(new com.elementals.ability.air.AirSuctionAbility());
	public static final Ability TORNADO_SHIELD = register(new com.elementals.ability.air.TornadoShieldAbility());

	// Fire: starter abilities. See docs/Bending Styles/Fire/Fire Abilities.md.
	public static final Ability FIRE_BLAST = register(new com.elementals.ability.fire.FireBlastAbility());
	public static final Ability FIRE_STREAM = register(new com.elementals.ability.fire.FireStreamAbility());
	public static final Ability FIRE_ARC = register(new com.elementals.ability.fire.FireArcAbility());
	public static final Ability FIRE_JET = register(new com.elementals.ability.fire.FireJetAbility());
	// Fire: learned from skill books.
	public static final Ability DANCING_DRAGON = register(new com.elementals.ability.fire.DancingDragonAbility());
	public static final Ability FIRE_DAGGERS = register(new com.elementals.ability.fire.FireDaggersAbility());
	public static final Ability FIRE_COMET = register(new com.elementals.ability.fire.FireCometAbility());

	private Abilities() {
	}

	public static <T extends Ability> T register(T ability) {
		if (ABILITIES.putIfAbsent(ability.id(), ability) != null) {
			throw new IllegalStateException("Duplicate ability " + ability.id());
		}
		return ability;
	}

	/**
	 * The sequence decides the ability (no wheel), so within one style no two sequences may be the same (one
	 * may be the start of another: the ability is only decided on the click). Checked at startup.
	 */
	private static void checkSequences() {
		for (Ability a : ABILITIES.values()) {
			for (Ability b : ABILITIES.values()) {
				if (a == b || a.style() != b.style() || !a.hasSequence() || !b.hasSequence()) continue;
				if (a.sequence().equals(b.sequence())) {
					throw new IllegalStateException("Sequence of " + a.id() + " is the same as " + b.id());
				}
			}
		}
	}

	public static Ability get(Identifier id) {
		return ABILITIES.get(id);
	}

	public static Collection<Ability> all() {
		return Collections.unmodifiableCollection(ABILITIES.values());
	}

	/** Abilities with a sequence this player can use. */
	public static List<Ability> availableTo(BendingData data) {
		List<Ability> list = new ArrayList<>();
		for (Ability ability : ABILITIES.values()) {
			if (ability.hasSequence() && ability.isAvailableTo(data)) list.add(ability);
		}
		return list;
	}

	public static void init() {
		// Loads the class so the abilities are registered.
		checkSequences();
	}
}
