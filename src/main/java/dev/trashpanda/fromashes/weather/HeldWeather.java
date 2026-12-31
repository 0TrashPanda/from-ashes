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
		sky.cover = this.cover(sky);
		sky.rain = this.rain(sky);
		sky.thunder = this.thunder(sky);
		sky.mist *= this.natural * (1.0F - this.rain);
	}

	float cover(final Sky sky) {
		return Math.max(sky.cover * this.natural, Math.min(1.0F, this.rain * 2.0F));
	}

	/** Below the clouds. */
	float rain(final Sky sky) {
		return Math.max(sky.rain * this.natural, this.rain);
	}

	float thunder(final Sky sky) {
		return Math.max(sky.thunder * this.natural, this.thunder);
	}

	float cloudBase(final Sky sky) {
		return CloudHeight.base(sky.fairBase, this.cover(sky), this.rain(sky));
	}

	float cloudTop(final Sky sky) {
		return this.cloudBase(sky) + CloudHeight.thickness(this.cover(sky), this.rain(sky), this.thunder(sky));
	}

	/** The same as {@link Sky#falls}, without changing a sky that others look at too. */
	float falls(final Sky sky, final double y) {
		return y < CloudHeight.LOWEST ? 1.0F : CloudHeight.falls(y, this.cloudBase(sky), CloudHeight.thickness(this.cover(sky), this.rain(sky), this.thunder(sky)));
	}
}
