package dev.trashpanda.fromashes.disease;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What the body remembers about how it was treated.
 *
 * @param exposure seconds of being cold, wet ones count double
 * @param stale    ticks since the last fresh food, roughly
 * @param clock    world time of the last look, to notice a slept night
 */
record Course(int exposure, int stale, long clock) {
	static final Codec<Course> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("exposure", 0).forGetter(Course::exposure),
		Codec.INT.optionalFieldOf("stale", 0).forGetter(Course::stale),
		Codec.LONG.fieldOf("clock").forGetter(Course::clock)
	).apply(instance, Course::new));

	static final int DAY = 24_000;
	/** Three minutes of shivering, or half of that when soaked. */
	static final int CATCHES_CHILL = 180;
	/** A whole season without anything fresh. */
	static final int SCURVY = 12 * DAY;
	static final int BAD_SCURVY = 18 * DAY;
	static final int WARNING = 10 * DAY;
	private static final int WORST = 21 * DAY;
	/** One helping keeps you going this long. */
	private static final int HELPING = 5 * DAY;
	private static final float SHIVERS = -0.5F;
	private static final float SOAKED = 0.3F;

	Course after(final long now, final float warmth, final float wetness) {
		int passed = (int) Math.clamp(now - this.clock, 0L, DAY / 2);
		int seconds = Math.min(60, Math.max(1, passed / 20));
		int change = warmth < SHIVERS ? seconds * (wetness > SOAKED ? 2 : 1) : -seconds;
		return new Course(Math.clamp(this.exposure + change, 0, CATCHES_CHILL), Math.min(WORST, this.stale + passed), now);
	}

	Course ateFresh() {
		return new Course(this.exposure, Math.max(0, this.stale - HELPING), this.clock);
	}

	Course caughtChill() {
		return new Course(0, this.stale, this.clock);
	}

	/** -1 healthy, 0 sick, 1 very sick. */
	int scurvy() {
		return this.stale >= BAD_SCURVY ? 1 : this.stale >= SCURVY ? 0 : -1;
	}
}
