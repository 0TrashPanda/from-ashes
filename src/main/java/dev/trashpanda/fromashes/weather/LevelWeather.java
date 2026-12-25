package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Seasons;
import net.minecraft.world.level.Level;

import java.util.concurrent.atomic.AtomicReferenceArray;

/** The weather of one loaded world, on the server or in a player's game. Remembers what it worked out in the last second. */
final class LevelWeather {
	/** One second. The edge of a shower moves three blocks in that time. */
	private static final int FRESH = 20;
	private static final int REMEMBERED = 1 << 12;

	final WeatherClock clock;
	final RainLand land;
	private final WeatherPattern pattern;
	private final AtomicReferenceArray<Look> looks = new AtomicReferenceArray<>(REMEMBERED);
	private volatile Moment moment = new Moment(Long.MIN_VALUE, null);
	/** Whether any player has rain or a thunderstorm close by. For questions that do not say where. */
	volatile boolean rainsSomewhere;
	volatile boolean thundersSomewhere;

	private record Look(int chunkX, int chunkZ, long second, Sky sky) {
	}

	private record Moment(long clock, YearDay day) {
	}

	LevelWeather(final WeatherClock clock, final RainLand land) {
		this.clock = clock;
		this.land = land;
		this.pattern = new WeatherPattern(clock.seed(), clock.blocksFromHotToCold());
	}

	YearDay moment(final Level level, final long clock) {
		Moment last = this.moment;
		if (last.clock != clock) {
			last = new Moment(clock, YearDay.of(Seasons.at(level, clock), clock));
			this.moment = last;
		}

		return last.day;
	}

	/** Exactly here, exactly now. */
	void at(final Level level, final double x, final double z, final Sky out) {
		this.pattern.at(x, z, this.clock.now(level), this.moment(level, level.getOverworldClockTime()), this.land, out);
	}

	void at(final double x, final double z, final long now, final YearDay moment, final Sky out) {
		this.pattern.at(x, z, now, moment, this.land, out);
	}

	/** As it was some ticks ago. */
	void before(final Level level, final double x, final double z, final long ago, final Sky out) {
		long clock = level.getOverworldClockTime() - ago;
		this.pattern.at(x, z, this.clock.now(level) - ago, YearDay.of(Seasons.at(level, clock), clock), this.land, out);
	}

	/** Good enough for rules: the middle of the chunk, at most a second ago. Do not change what it gives. */
	Sky near(final Level level, final int x, final int z) {
		int chunkX = x >> 4;
		int chunkZ = z >> 4;
		long second = Math.floorDiv(this.clock.now(level), FRESH);
		int slot = chunkX * 31 + chunkZ * 1_009 & REMEMBERED - 1;
		Look look = this.looks.get(slot);
		if (look == null || look.chunkX != chunkX || look.chunkZ != chunkZ || look.second != second) {
			Sky sky = new Sky();
			this.at(level, (chunkX << 4) + 8.0, (chunkZ << 4) + 8.0, sky);
			look = new Look(chunkX, chunkZ, second, sky);
			this.looks.set(slot, look);
		}

		return look.sky;
	}
}
