package com.elementals.bending;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** The four main bending styles. See docs/Progression.md. */
public enum BendingStyle implements StringRepresentable {
	WATER("water"),
	EARTH("earth"),
	FIRE("fire"),
	AIR("air");

	public static final Codec<BendingStyle> CODEC = StringRepresentable.fromEnum(BendingStyle::values);
	public static final StreamCodec<ByteBuf, BendingStyle> STREAM_CODEC =
			ByteBufCodecs.idMapper(i -> values()[i], BendingStyle::ordinal);

	private final String name;

	BendingStyle(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public String translationKey() {
		return "bending_style.elementals." + name;
	}

	public Component displayName() {
		return Component.translatable(translationKey());
	}
}
