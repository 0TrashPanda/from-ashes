package dev.trashpanda.fromashes.climate;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;

/** The sun of the overworld: lower in winter, and up for a shorter time. The clock never changes, only what the sky makes of it. */
public final class Sun {
	private Sun() {
	}

	/** Degrees that the path of the sun leans to the south. The same everywhere, so that shadows can be compared. */
	public static float tilt(final Level level) {
		return level.dimension() == Level.OVERWORLD && AshesConfig.get().seasonalSun ? SunPath.tilt(Seasons.now(level).warmth()) : 0.0F;
	}

	/** Degrees that the sun has turned since noon, as the sky shows it. */
	public static float angle(final Level level, final BlockPos pos) {
		return level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, pos);
	}

	/** The clock for everything that follows the light: the sky, beds, bees. */
	public static ClockManager skyClock(final Level level, final ClockManager clocks) {
		return level.dimension() == Level.OVERWORLD ? clock -> new SkyClock(level, clocks.getInstance(clock)) : clocks;
	}

	/** When somebody who sleeps now wakes up. In midwinter the night still goes on after the date has changed. */
	public static long wakeTime(final Level level, final long clock) {
		long today = clock - Math.floorMod(clock, SeasonTime.TICKS_PER_DAY);
		long wake = today + wakeTick(level, today);
		if (clock < wake) {
			return wake;
		}

		long tomorrow = today + SeasonTime.TICKS_PER_DAY;
		return tomorrow + wakeTick(level, tomorrow);
	}

	/** A new world starts when it gets light. Its clock starts at 0, and early in spring that is still night. */
	public static void startInTheLight(final MinecraftServer server) {
		Level level = server.overworld();
		if (AshesConfig.get().seasonalDayLength && level.getOverworldClockTime() == 0L) {
			server.clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), wakeTick(level, 0L));
		}
	}

	private static int wakeTick(final Level level, final long day) {
		return SunPath.wakeTime(Seasons.at(level, day).warmth());
	}

	private record SkyClock(Level level, ClockInstance clock) implements ClockInstance {
		@Override
		public long totalTicks() {
			long ticks = this.clock.totalTicks();
			return AshesConfig.get().seasonalDayLength ? SunPath.skyTime(ticks, Seasons.at(this.level, ticks).warmth()) : ticks;
		}

		@Override
		public float partialTick() {
			return this.clock.partialTick();
		}

		@Override
		public float rate() {
			return this.clock.rate();
		}

		@Override
		public boolean isPaused() {
			return this.clock.isPaused();
		}
	}
}
