package dev.trashpanda.fromashes.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a campfire has left, without the game.
 *
 * @param fuel   ticks it can still burn
 * @param embers ticks in which tinder is enough to relight it
 * @param clock  the world's clock when this was right. The clock jumps when a night is slept through, and runs on while nobody is near
 */
public record Hearth(int fuel, int embers, long clock) {
	public static final Codec<Hearth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.fieldOf("fuel").forGetter(Hearth::fuel),
		Codec.INT.optionalFieldOf("embers", 0).forGetter(Hearth::embers),
		Codec.LONG.optionalFieldOf("clock", 0L).forGetter(Hearth::clock)
	).apply(instance, Hearth::new));

	/** A day and a night: enough to sleep through the night without getting up. */
	public static final int MOST_FUEL = 24_000;
	/** What a new campfire is built of keeps it going for a minute. */
	static final int KINDLING = 1_200;
	static final int EMBERS_GLOW = 3_600;
	private static final int RAIN_BURNS = 4;
	private static final float EASIER_EACH_TIME = 0.35F;

	/** The chance that this attempt with a fire tool works, after some that failed. */
	static float chanceToLight(final float first, final int failures) {
		return Math.min(1.0F, first * (1.0F + EASIER_EACH_TIME * failures));
	}

	static Hearth fresh(final long clock) {
		return new Hearth(KINDLING, 0, clock);
	}

	/** Time passes. A clock that was set back counts as one step. */
	Hearth after(final long now, final int step, final boolean lit, final boolean rain) {
		int passed = (int) Math.clamp(now - this.clock, step, MOST_FUEL);
		if (!lit) {
			return new Hearth(this.fuel, rain ? 0 : Math.max(0, this.embers - passed), now);
		}

		int left = this.fuel - passed * (rain ? RAIN_BURNS : 1);
		return left > 0 ? new Hearth(left, 0, now) : new Hearth(0, Math.max(0, EMBERS_GLOW + left), now);
	}

	boolean hasRoomFor(final int extra) {
		// The last log may stick out a little, or a full fire could never be topped up.
		return this.fuel + extra / 2 <= MOST_FUEL;
	}

	Hearth fed(final int extra) {
		return new Hearth(Math.min(MOST_FUEL, this.fuel + extra), this.embers, this.clock);
	}
}
