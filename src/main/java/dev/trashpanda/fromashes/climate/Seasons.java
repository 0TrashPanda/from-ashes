package dev.trashpanda.fromashes.climate;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.world.level.Level;

import java.util.Locale;

/** The one place the rest of the mod asks for the season. */
public final class Seasons {
	private static final SeasonProvider CALENDAR = new SeasonProvider() {
		@Override
		public SeasonTime now(final Level level) {
			return this.at(level, level.getOverworldClockTime());
		}

		@Override
		public SeasonTime at(final Level level, final long clock) {
			AshesConfig config = AshesConfig.get();
			return SeasonTime.at(clock, config.daysPerSeason, Season.byId(config.startSeason));
		}
	};
	private static SeasonProvider provider = CALENDAR;

	private Seasons() {
	}

	public static SeasonTime now(final Level level) {
		return provider.now(level);
	}

	public static SeasonTime at(final Level level, final long clock) {
		return provider.at(level, clock);
	}

	/** The date in words, for whoever builds or tests. */
	public static String date(final Level level) {
		SeasonTime time = now(level);
		return String.format(Locale.ROOT, "Date: day %d of %d, %s, year %d", time.day(), AshesConfig.get().daysPerSeason, time.season().id(), time.year());
	}

	public static void use(final SeasonProvider replacement) {
		provider = replacement;
	}
}
