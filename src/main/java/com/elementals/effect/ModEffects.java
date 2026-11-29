package com.elementals.effect;

import com.elementals.Elementals;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Status effects. */
public final class ModEffects {
	/** Earth Armor: +8 armor, 15% slower. See docs/Bending Styles/Earth Abilities/Earth Armor.md. */
	public static final Holder<MobEffect> EARTH_ARMOR = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Elementals.id("earth_armor"),
			new BendingEffect(MobEffectCategory.BENEFICIAL, 0x7A5C3E)
					.addAttributeModifier(Attributes.ARMOR, Elementals.id("earth_armor"), 8, AttributeModifier.Operation.ADD_VALUE)
					.addAttributeModifier(Attributes.MOVEMENT_SPEED, Elementals.id("earth_armor"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

	private ModEffects() {
	}

	public static void init() {
		// Loads the class so the effects are registered.
	}

	/** A plain effect (MobEffect's constructor isn't public). */
	private static final class BendingEffect extends MobEffect {
		BendingEffect(MobEffectCategory category, int color) {
			super(category, color);
		}
	}
}
