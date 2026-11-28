package com.elementals.item;

import com.elementals.Elementals;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

import java.util.List;
import java.util.function.UnaryOperator;

/** Item data components. */
public final class ModComponents {
	/** Uses left in a Water Pouch (0-50). */
	public static final DataComponentType<Integer> POUCH_USES = register("pouch_uses", b -> b
			.persistent(Codec.intRange(0, 1000))
			.networkSynchronized(ByteBufCodecs.VAR_INT));

	/**
	 * The vague sequence hint of one skill book copy: bending key numbers 1-3, with 0 for a hidden key.
	 * Rolled once per copy. See docs/Items/Skill Books.md.
	 */
	public static final DataComponentType<List<Integer>> BOOK_HINT = register("book_hint", b -> b
			.persistent(Codec.intRange(0, 3).listOf())
			.networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list())));

	private ModComponents() {
	}

	private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Elementals.id(name), builder.apply(DataComponentType.builder()).build());
	}

	public static void init() {
		// Loads the class so the components are registered.
	}
}
