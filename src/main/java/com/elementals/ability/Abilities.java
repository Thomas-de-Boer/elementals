package com.elementals.ability;

import com.elementals.bending.BendingData;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All abilities, by id. Loaded on both client (for the wheel) and server. */
public final class Abilities {
	private static final Map<Identifier, Ability> ABILITIES = new LinkedHashMap<>();

	/** Temporary Phase 1 ability. Remove in Phase 2 (see docs/Tech/Plan of Action.md). */
	public static final Ability TEST_PULSE = register(new TestPulseAbility());

	private Abilities() {
	}

	public static <T extends Ability> T register(T ability) {
		if (ABILITIES.putIfAbsent(ability.id(), ability) != null) {
			throw new IllegalStateException("Duplicate ability " + ability.id());
		}
		return ability;
	}

	public static Ability get(Identifier id) {
		return ABILITIES.get(id);
	}

	public static Collection<Ability> all() {
		return Collections.unmodifiableCollection(ABILITIES.values());
	}

	/** Abilities shown on this player's wheel. */
	public static List<Ability> availableTo(BendingData data) {
		List<Ability> list = new ArrayList<>();
		for (Ability ability : ABILITIES.values()) {
			if (ability.isAvailableTo(data)) list.add(ability);
		}
		return list;
	}

	public static void init() {
		// Loads the class so the abilities are registered.
	}
}
