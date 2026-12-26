package dev.trashpanda.fromashes.weather;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;

/**
 * Everything a player's game needs to work out the same weather as the server. It only changes when somebody stops or moves the time, so
 * hardly anything is ever sent.
 *
 * @param seed                made from the seed of the world, which it does not give away
 * @param blocksFromHotToCold the server's setting
 * @param offset              what has to be added to the clock of the pace
 */
public record WeatherClock(long seed, int blocksFromHotToCold, Pace pace, long offset) {
	enum Pace {
		/** The weather of this world never moved. The sky is clear, as in vanilla without {@code advance_weather}. */
		NEVER_STARTED,
		/** The usual. A slept night or {@code /time set} moves the weather too. */
		WITH_THE_SUN,
		/** The sun stands still and the weather does not. */
		ON_ITS_OWN,
		/** Without {@code advance_weather} every place keeps the sky it has. */
		STILL
	}

	private static final Codec<Pace> PACE = Codec.INT.xmap(i -> Pace.values()[Math.floorMod(i, Pace.values().length)], Pace::ordinal);
	static final Codec<WeatherClock> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.LONG.fieldOf("seed").forGetter(WeatherClock::seed),
		Codec.INT.fieldOf("blocks_from_hot_to_cold").forGetter(WeatherClock::blocksFromHotToCold),
		PACE.fieldOf("pace").forGetter(WeatherClock::pace),
		Codec.LONG.fieldOf("offset").forGetter(WeatherClock::offset)
	).apply(i, WeatherClock::new));
	static final StreamCodec<ByteBuf, WeatherClock> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.LONG, WeatherClock::seed,
		ByteBufCodecs.VAR_INT, WeatherClock::blocksFromHotToCold,
		ByteBufCodecs.VAR_INT.map(i -> Pace.values()[Math.floorMod(i, Pace.values().length)], Pace::ordinal), WeatherClock::pace,
		ByteBufCodecs.LONG, WeatherClock::offset,
		WeatherClock::new
	);

	boolean runs() {
		return this.pace != Pace.NEVER_STARTED;
	}

	/** The time of the weather. */
	long now(final Level level) {
		return this.offset + base(level, this.pace);
	}

	/** The same moment, counted on from here in another way. */
	WeatherClock at(final Level level, final Pace wanted, final long now) {
		return new WeatherClock(this.seed, this.blocksFromHotToCold, wanted, now - base(level, wanted));
	}

	private static long base(final Level level, final Pace pace) {
		return switch (pace) {
			case WITH_THE_SUN -> level.getOverworldClockTime();
			case ON_ITS_OWN -> level.getGameTime();
			case STILL, NEVER_STARTED -> 0L;
		};
	}
}
