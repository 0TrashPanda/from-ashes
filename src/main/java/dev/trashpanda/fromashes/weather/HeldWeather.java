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
		sky.grown = this.grown(sky);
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

	/** What was ordered has no edge and no heart. */
	private float grown(final Sky sky) {
		return Math.max(sky.grown * this.natural, 0.7F * this.rain);
	}

	float cloudTop(final Sky sky) {
		return sky.cloudBase + this.thickness(sky);
	}

	private float thickness(final Sky sky) {
		return CloudHeight.thickness(this.cover(sky), this.rain(sky), this.thunder(sky), this.grown(sky));
	}

	/** The same as {@link Sky#falls}, without changing a sky that others look at too. */
	float falls(final Sky sky, final double y) {
		return y < CloudHeight.LOWEST ? 1.0F : CloudHeight.falls(y, sky.cloudBase, this.thickness(sky));
	}
}
