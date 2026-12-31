package dev.trashpanda.fromashes.debug;

import com.mojang.brigadier.context.CommandContext;
import dev.trashpanda.fromashes.balance.Balance;
import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** {@code /fromashes here}, {@code /fromashes animals} and {@code /fromashes survey}: look behind the scenes while tuning the world. For operators. */
public final class AshesCommand implements AshesModule {
	@Override
	public void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(TimeCommands.build()));
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(Commands.literal("fromashes")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("here").executes(AshesCommand::here))
			.then(Commands.literal("animals").executes(AshesCommand::animals))
			.then(Commands.literal("survey").then(Commands.argument("chunks", IntegerArgument.integer(0, 12)).executes(AshesCommand::survey)))));
	}

	private static int here(final CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getLevel();
		BlockPos pos = BlockPos.containing(source.getPosition());
		Geology.Column column = WorldGeology.of(level).column(pos.getX(), pos.getZ());
		StringBuilder text = new StringBuilder(String.join("\n", Climate.describe(level, pos)));
		text.append(String.format(Locale.ROOT, "%nRock below: %s", column.rock(pos.getY() - 1)));
		Sky sky = LocalWeather.sky(level, pos.getX(), pos.getZ());
		text.append(String.format(Locale.ROOT, "%n%s: clouds %.2f, rain %.2f, thunder %.2f, mist %.2f, wind %.2f to %.0f degrees from east over south",
			sky.kind(), sky.cover, sky.rain, sky.thunder, sky.mist, sky.wind(), Math.toDegrees(Math.atan2(sky.windZ, sky.windX))));
		text.append(String.format(Locale.ROOT, "%nClouds from y %.0f to %.0f, falling here: %.2f", sky.cloudBase(), sky.cloudTop(), sky.rain * sky.falls(pos.getY())));
		if (source.getPlayer() != null) {
			text.append(String.format(Locale.ROOT, "%nFeels like %.1f C, body warmth %.2f, wetness %.2f, water %.1f",
				Warmth.feelsLike(source.getPlayer()), Warmth.of(source.getPlayer()), Warmth.wetness(source.getPlayer()), Thirst.of(source.getPlayer())));
		}

		for (Mineral mineral : Mineral.WITH_BODIES) {
			text.append(String.format(Locale.ROOT, "%n%s: area %.2f, here %.2f", mineral, column.field(mineral), column.concentration(mineral, pos.getY() - 1)));
		}

		RockVariety below = GeologyBlocks.variety(level.getBlockState(pos.below()));
		if (below != null) {
			text.append(String.format(Locale.ROOT, "%nThe block below: %s, percent %s", below, below.percent()));
		}

		source.sendSuccess(() -> Component.literal(text.toString()), false);
		return 1;
	}

	private static int animals(final CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		String text = Balance.describe(source.getLevel(), BlockPos.containing(source.getPosition()));
		source.sendSuccess(() -> Component.literal(text), false);
		return 1;
	}

	/** Counts the blocks in the chunks around the source. Loads or generates them first, so large areas take a while. */
	private static int survey(final CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getLevel();
		int radius = IntegerArgument.getInteger(context, "chunks");
		BlockPos center = BlockPos.containing(source.getPosition());
		Map<Block, Long> counts = new HashMap<>();
		int chunks = 0;
		long start = System.nanoTime();

		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				LevelChunk chunk = level.getChunk((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
				chunks++;
				for (var section : chunk.getSections()) {
					section.getStates().count((state, count) -> counts.merge(state.getBlock(), (long) count, Long::sum));
				}
			}
		}

		StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%d chunks in %d ms", chunks, (System.nanoTime() - start) / 1_000_000L));
		counts.entrySet().stream()
			.sorted(Map.Entry.<Block, Long>comparingByValue(Comparator.reverseOrder()))
			.forEach(entry -> text.append("\n  ").append(entry.getValue()).append(' ').append(BuiltInRegistries.BLOCK.getKey(entry.getKey())));
		source.sendSuccess(() -> Component.literal(text.toString()), false);
		return chunks;
	}
}
