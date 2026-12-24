package dev.trashpanda.fromashes.climate;

import net.minecraft.world.level.Level;

/** Where the date comes from. The mod has its own calendar; a season mod can take over by calling {@link Seasons#use}. */
@FunctionalInterface
public interface SeasonProvider {
	SeasonTime now(Level level);

	/** The date at another moment. A season mod that cannot tell gives the present one. */
	default SeasonTime at(final Level level, final long clock) {
		return this.now(level);
	}
}
