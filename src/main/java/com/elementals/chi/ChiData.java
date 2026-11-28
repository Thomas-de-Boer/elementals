package com.elementals.chi;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Current chi. {@link #FULL} means "full" and is clamped to the max when read.
 * The max is not stored: it comes from the level, see {@link Chi#max}.
 */
public record ChiData(float current) {
	public static final ChiData FULL = new ChiData(Float.MAX_VALUE);
	public static final Codec<ChiData> CODEC = Codec.FLOAT.xmap(ChiData::new, ChiData::current);
	public static final StreamCodec<ByteBuf, ChiData> STREAM_CODEC = ByteBufCodecs.FLOAT.map(ChiData::new, ChiData::current);
}
