package dev.trashpanda.fromashes.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How far a piece of food has gone. Time counts in quarter days for everyone at once, so food that was gathered together keeps
 * stacking.
 *
 * @param spent  ticks of its life that are gone, as if it had been warm all along
 * @param period the quarter day up to which that is worked out
 */
public record Freshness(int spent, int period) {
	public static final Codec<Freshness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.fieldOf("spent").forGetter(Freshness::spent),
		Codec.INT.fieldOf("period").forGetter(Freshness::period)
	).apply(instance, Freshness::new));
	public static final StreamCodec<ByteBuf, Freshness> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, Freshness::spent, ByteBufCodecs.VAR_INT, Freshness::period, Freshness::new);

	public static final int DAY = 24_000;
	static final int PERIOD = DAY / 4;

	static int period(final long clock) {
		return (int) Math.floorDiv(clock, (long) PERIOD);
	}

	static Freshness fresh(final int period) {
		return new Freshness(0, period);
	}

	/** Brings it up to date. The rate is the average over the time that passed. A clock that was set back changes nothing. */
	Freshness after(final int now, final float rate) {
		int passed = Math.max(0, now - this.period);
		// In steps of an eighth of a period, so that food from the same chest still stacks.
		int step = PERIOD / 8;
		long spent = this.spent + Math.round((double) passed * PERIOD * rate / step) * step;
		return new Freshness((int) Math.min(Integer.MAX_VALUE, spent), now);
	}

	/** How fast food goes off at a temperature in degrees Celsius. Frost nearly stops it. */
	static float rate(final float temperature) {
		if (temperature <= 0.0F) {
			return 0.125F;
		}

		return temperature <= 7.0F ? 0.25F : temperature <= 14.0F ? 0.5F : temperature <= 26.0F ? 1.0F : 1.5F;
	}

	/** How long food will still keep while it is warm, as somebody would plan with it: today, tomorrow, a day or two, days, many days, a season. */
	public static String keeps(final int left, final int daysPerSeason) {
		return left < DAY / 2 ? "today" : left < DAY * 3 / 2 ? "tomorrow" : left < DAY * 5 / 2 ? "day_or_two" : left < DAY * 5 ? "days" : left < DAY * daysPerSeason ? "many_days" : "season";
	}

	public Stage stage(final int life) {
		float gone = this.spent / (float) life;
		return gone >= 1.0F ? Stage.ROTTEN : gone >= 0.75F ? Stage.ALMOST_ROTTEN : gone >= 0.4F ? Stage.OLD : Stage.FRESH;
	}

	public enum Stage {
		FRESH,
		OLD,
		ALMOST_ROTTEN,
		ROTTEN
	}
}
