package dev.trashpanda.fromashes.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;

/**
 * Seasons and years in vanilla's {@code /time}: {@code query season}, {@code set winter}, {@code set winter 3}, {@code set year 2}, {@code add 1 season} and
 * {@code add 2 years}. They only go forward, because everything that grows, dries and rots counts by the clock.
 */
final class TimeCommands {
	private static final int MOST = 1000;
	private static final int SEASONS = Season.values().length;

	private TimeCommands() {
	}

	/** Joins what vanilla has under the same words. */
	static LiteralArgumentBuilder<CommandSourceStack> build() {
		LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set");
		for (Season season : Season.values()) {
			set.then(Commands.literal(season.id())
				.executes(context -> setSeason(context.getSource(), season, AshesConfig.get().daysPerSeason / 2 + 1))
				.then(Commands.argument("day", IntegerArgument.integer(1))
					.executes(context -> setSeason(context.getSource(), season, IntegerArgument.getInteger(context, "day")))));
		}

		set.then(Commands.literal("year").then(Commands.argument("year", IntegerArgument.integer(1, MOST))
			.executes(context -> setYear(context.getSource(), IntegerArgument.getInteger(context, "year")))));
		var count = Commands.argument("count", IntegerArgument.integer(1, MOST));
		for (String word : new String[]{"season", "seasons"}) {
			count.then(Commands.literal(word).executes(context -> addSeasons(context.getSource(), IntegerArgument.getInteger(context, "count"))));
		}

		for (String word : new String[]{"year", "years"}) {
			count.then(Commands.literal(word).executes(context -> addSeasons(context.getSource(), SEASONS * IntegerArgument.getInteger(context, "count"))));
		}

		return Commands.literal("time")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("query")
				.then(Commands.literal("season").executes(context -> query(context.getSource())))
				.then(Commands.literal("year").executes(context -> query(context.getSource()))))
			.then(set)
			.then(Commands.literal("add").then(count));
	}

	private static int query(final CommandSourceStack source) {
		String text = String.join("\n", Climate.describe(source.getServer().overworld(), BlockPos.containing(source.getPosition())));
		source.sendSuccess(() -> Component.literal(text), false);
		return 1;
	}

	/** Without a day, to the middle of the season, where it is at its warmest or coldest. */
	private static int setSeason(final CommandSourceStack source, final Season season, final int day) {
		AshesConfig config = AshesConfig.get();
		if (day > config.daysPerSeason) {
			source.sendFailure(Component.literal("A season has " + config.daysPerSeason + " days"));
			return 0;
		}

		long clock = source.getServer().overworld().getOverworldClockTime();
		return move(source, SeasonTime.until(clock, config.daysPerSeason, Season.byId(config.startSeason), season, day));
	}

	private static int setYear(final CommandSourceStack source, final int year) {
		int now = Seasons.now(source.getServer().overworld()).year();
		if (year <= now) {
			source.sendFailure(Component.literal("It is year " + now + " already, and time only goes forward"));
			return 0;
		}

		return addSeasons(source, SEASONS * (year - now));
	}

	private static int addSeasons(final CommandSourceStack source, final int count) {
		return move(source, (long) count * AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY);
	}

	private static int move(final CommandSourceStack source, final long ticks) {
		ServerLevel level = source.getServer().overworld();
		source.getServer().clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), level.getOverworldClockTime() + ticks);
		String text = Climate.describe(level, BlockPos.containing(source.getPosition())).getFirst();
		source.sendSuccess(() -> Component.literal(text), true);
		return 1;
	}
}
