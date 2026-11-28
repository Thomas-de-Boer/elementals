package com.elementals.client;

import com.elementals.Elementals;
import com.elementals.ability.BendKey;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Keybinds, changeable in Options > Controls. See docs/Mechanics/Controls.md. */
public final class ModKeys {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Elementals.id("bending"));

	/** Hold to open the ability wheel. */
	public static final KeyMapping ABILITY_WHEEL = register("ability_wheel", InputConstants.KEY_R);
	public static final KeyMapping BEND_1 = register("bend_1", InputConstants.KEY_Z);
	public static final KeyMapping BEND_2 = register("bend_2", InputConstants.KEY_X);
	public static final KeyMapping BEND_3 = register("bend_3", InputConstants.KEY_C);

	private ModKeys() {
	}

	private static KeyMapping register(String name, int key) {
		return KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.elementals." + name, key, CATEGORY));
	}

	public static KeyMapping forBendKey(BendKey key) {
		return switch (key) {
			case FIRST -> BEND_1;
			case SECOND -> BEND_2;
			case THIRD -> BEND_3;
		};
	}

	public static void init() {
		// Loads the class so the keys are registered.
	}
}
