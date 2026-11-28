package com.elementals.ability;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The 3 custom bending keys used in key sequences. Default binds are Z, X and C (set on the client).
 * See docs/Mechanics/Controls.md.
 */
public enum BendKey {
	FIRST,
	SECOND,
	THIRD;

	public static final StreamCodec<ByteBuf, BendKey> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], BendKey::ordinal);
}
