package dev.trashpanda.fromashes.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

/**
 * Seasons and years in vanilla's {@code /time}: {@code query date}, {@code set date 3 winter 4} for the third day of winter in year 4, {@code add season 1}
 * and {@code add year 2}. They only go forward, because everything that grows, dries and rots counts by the clock.
 *
 * <p>In a date {@code ~} stays as it is now and {@code ~1} is one more, as in coordinates. What is left out stays as well, only the year may be the next one.
 */
final class TimeCommands {
	private static final int MOST = 1000;
	private static final int SEASONS = Season.values().length;
	private static final DynamicCommandExceptionType WRONG = new DynamicCommandExceptionType(text -> Component.literal(String.valueOf(text)));

	private TimeCommands() {
	}

	/** Joins what vanilla has under the same words. */
	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("time")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("query").then(Commands.literal("date").executes(context -> tell(context.getSource(), false))))
			.then(Commands.literal("set").then(Commands.literal("date").then(Commands.argument("day season year", StringArgument.greedyString())
				.suggests(SuggestionProviders.serverOnly((server, context, builder) -> suggest(builder)))
				.executes(context -> set(context.getSource(), StringArgument.getString(context, "day season year"))))))
			.then(Commands.literal("add")
				.then(Commands.literal("season").then(Commands.argument("seasons", IntegerArgument.integer(1, MOST))
					.executes(context -> add(context.getSource(), IntegerArgument.getInteger(context, "seasons")))))
				.then(Commands.literal("year").then(Commands.argument("years", IntegerArgument.integer(1, MOST))
					.executes(context -> add(context.getSource(), SEASONS * IntegerArgument.getInteger(context, "years"))))));
	}

	private static CompletableFuture<Suggestions> suggest(final SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		SuggestionsBuilder word = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
		if (typed.chars().filter(letter -> letter == ' ').count() == 1) {
			for (Season season : Season.values()) {
				if (season.id().startsWith(word.getRemaining())) {
					word.suggest(season.id());
				}
			}
		}

		if (word.getRemaining().isEmpty() && typed.chars().filter(letter -> letter == ' ').count() < 3) {
			word.suggest("~");
		}

		return word.buildFuture();
	}

	private static int set(final CommandSourceStack source, final String date) throws CommandSyntaxException {
		ServerLevel level = source.getServer().overworld();
		long now = level.getOverworldClockTime();
		AshesConfig config = AshesConfig.get();
		return move(source, clock(date, now, config.daysPerSeason, Season.byId(config.startSeason)) - now);
	}

	private static int add(final CommandSourceStack source, final int seasons) {
		return move(source, (long) seasons * AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY);
	}

	/** The clock at a date, at the time of day that it is now. */
	private static long clock(final String date, final long now, final int daysPerSeason, final Season first) throws CommandSyntaxException {
		String[] words = date.trim().split(" +");
		if (words.length > 3) {
			throw WRONG.create("A date is a season, a day and a year, like 3 winter 4");
		}

		SeasonTime today = SeasonTime.at(now, daysPerSeason, first);
		int season = Math.floorMod(today.season().ordinal() - first.ordinal(), SEASONS);
		String word = words.length < 2 ? "~" : words[1];
		Season named = Arrays.stream(Season.values()).filter(each -> each.id().equals(word)).findFirst().orElse(null);
		if (named != null) {
			season = Math.floorMod(named.ordinal() - first.ordinal(), SEASONS);
		} else if (word.startsWith("~")) {
			season += number(word, 0);
		} else {
			throw WRONG.create("There is no season called " + word);
		}

		int day = number(words[0], today.day());
		if (day < 1 || day > daysPerSeason && !words[0].startsWith("~")) {
			throw WRONG.create("A season has " + daysPerSeason + " days");
		}

		long year = words.length < 3 ? today.year() : number(words[2], today.year());
		long clock = (((year - 1) * SEASONS + season) * daysPerSeason + day - 1) * SeasonTime.TICKS_PER_DAY + now % SeasonTime.TICKS_PER_DAY;
		if (words.length < 3 && clock <= now) {
			clock += (long) SEASONS * daysPerSeason * SeasonTime.TICKS_PER_DAY;
		}

		if (clock <= now) {
			throw WRONG.create("That is not ahead, and time only goes forward");
		}

		return clock;
	}

	/** Like a coordinate: {@code 3}, or from what it is now {@code ~} and {@code ~3}. */
	private static int number(final String word, final int now) throws CommandSyntaxException {
		boolean relative = word.startsWith("~");
		String digits = relative ? word.substring(1) : word;
		if (relative && digits.isEmpty()) {
			return now;
		}

		if (!digits.matches("\\d{1,4}")) {
			throw WRONG.create(word + " is not a number");
		}

		return (relative ? now : 0) + Integer.parseInt(digits);
	}

	private static int move(final CommandSourceStack source, final long ticks) {
		ServerLevel level = source.getServer().overworld();
		source.getServer().clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), level.getOverworldClockTime() + ticks);
		return tell(source, true);
	}

	private static int tell(final CommandSourceStack source, final boolean toOthers) {
		String text = Seasons.date(source.getServer().overworld());
		source.sendSuccess(() -> Component.literal(text), toOthers);
		return 1;
	}
}
