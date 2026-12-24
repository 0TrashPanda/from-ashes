package dev.trashpanda.fromashes.corpse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How a new body starts. Dying again within a day makes it worse, so it never pays to die instead of eating.
 *
 * @param deaths deaths in a row, at most a day apart
 * @param clock  world time of the last one
 */
record Weakness(int deaths, long clock) {
	static final Weakness NONE = new Weakness(0, 0L);
	static final Codec<Weakness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.fieldOf("deaths").forGetter(Weakness::deaths),
		Codec.LONG.fieldOf("clock").forGetter(Weakness::clock)
	).apply(instance, Weakness::new));

	private static final long DAY = 24_000L;
	private static final int WORST = 3;

	Weakness afterDeath(final long now) {
		boolean recent = this.deaths > 0 && now >= this.clock && now - this.clock < DAY;
		return new Weakness(recent ? Math.min(WORST, this.deaths + 1) : 1, now);
	}

	/** Half hearts: 12, 9, 6. */
	int health() {
		return 15 - 3 * this.deaths;
	}

	/** For food and water: 10, 8, 6. Less would take away sprinting. */
	int reserves() {
		return 12 - 2 * this.deaths;
	}
}
