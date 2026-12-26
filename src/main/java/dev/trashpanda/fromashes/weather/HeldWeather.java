package dev.trashpanda.fromashes.weather;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What {@code /weather} asked for. It lies over the whole world, and fades in and out like vanilla's.
 *
 * @param rain    vanilla's own rain level
 * @param natural how much of the weather that belongs here still comes through
 */
public record HeldWeather(float rain, float thunder, float natural) {
	static final HeldWeather NONE = new HeldWeather(0.0F, 0.0F, 1.0F);
	static final StreamCodec<ByteBuf, HeldWeather> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, HeldWeather::rain,
		ByteBufCodecs.FLOAT, HeldWeather::thunder,
		ByteBufCodecs.FLOAT, HeldWeather::natural,
		HeldWeather::new
	);

	void over(final Sky sky) {
		sky.cover = Math.max(sky.cover * this.natural, Math.min(1.0F, this.rain * 2.0F));
		sky.rain = Math.max(sky.rain * this.natural, this.rain);
		sky.thunder = Math.max(sky.thunder * this.natural, this.thunder);
		sky.mist *= this.natural * (1.0F - this.rain);
	}
}
