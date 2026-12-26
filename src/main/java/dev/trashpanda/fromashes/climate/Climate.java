package dev.trashpanda.fromashes.climate;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Locale;

public final class Climate implements AshesModule {
	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Ashes.id("latitude"), LatitudeFunction.CODEC);
		Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Ashes.id("season"), SeasonCondition.CODEC);
		SnowAndIce.register();
		SnowCover.register();
		ServerLifecycleEvents.SERVER_STARTED.register(Sun::startInTheLight);
	}

	private static final float NETHER = 45.0F;
	private static final float END = 5.0F;

	/** Air temperature in degrees Celsius. Caves keep the average of the year. */
	public static float temperature(final Level level, final BlockPos pos) {
		return temperature(level, pos, level.getOverworldClockTime());
	}

	/** The temperature at another moment, such as last winter. */
	public static float temperature(final Level level, final BlockPos pos, final long clock) {
		if (level.dimension() != Level.OVERWORLD) {
			return level.dimension() == Level.NETHER ? NETHER : END;
		}

		return underground(level, pos, outside(level, pos, clock));
	}

	/** The temperature of the open air there, even above ground that does not exist yet. For the overworld. */
	public static float outside(final Level level, final BlockPos pos, final long clock) {
		return ClimateMath.temperature(latitude(pos), Seasons.at(level, clock).warmth(), pos.getY(), Math.floorMod(clock, SeasonTime.TICKS_PER_DAY));
	}

	/** Like {@link #outside}, without the difference between day and night. */
	public static float outsideAllDay(final Level level, final BlockPos pos, final long clock) {
		return ClimateMath.dayAverage(latitude(pos), Seasons.at(level, clock).warmth(), pos.getY());
	}

	/** Like {@link #temperature}, without the difference between day and night. */
	public static float allDay(final Level level, final BlockPos pos, final long clock) {
		return level.dimension() == Level.OVERWORLD ? underground(level, pos, outsideAllDay(level, pos, clock)) : temperature(level, pos, clock);
	}

	/** When and where this is, for whoever builds or tests: the date, and whether the cold comes from the season or from the land. */
	public static List<String> describe(final Level level, final BlockPos pos) {
		SeasonTime time = Seasons.now(level);
		String season = time.season().id();
		float average = ClimateMath.yearAverage(latitude(pos), pos.getY());
		return List.of(
			String.format(Locale.ROOT, "Season: %s, day %d of %d, year %d", season, time.day(), AshesConfig.get().daysPerSeason, time.year()),
			String.format(Locale.ROOT, "Climate: %s land, %.0f C now, winter %.0f C, summer %.0f C", ClimateMath.land(average), temperature(level, pos),
				ClimateMath.dayAverage(latitude(pos), -1.0F, pos.getY()), ClimateMath.dayAverage(latitude(pos), 1.0F, pos.getY())));
	}

	private static float underground(final Level level, final BlockPos pos, final float outside) {
		int depth = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - pos.getY();
		return ClimateMath.underground(outside, ClimateMath.yearAverage(latitude(pos), pos.getY()), depth);
	}

	private static float latitude(final BlockPos pos) {
		return ClimateMath.latitude(pos.getZ(), AshesConfig.get().blocksFromHotToCold);
	}
}
