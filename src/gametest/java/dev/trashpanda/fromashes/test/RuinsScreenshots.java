package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.ruins.Ruins;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Objects;

/** Makes sure a real world has no ruins, then brings some back, visits them and searches all of them. */
public class RuinsScreenshots implements FabricClientGameTest {
	private static final int SIZE = 60;
	private static final List<String> VISITED = List.of("minecraft:ruined_portals", "minecraft:shipwrecks", "minecraft:mineshafts");

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = newWorld(context)) {
			world.getServer().runOnServer(minecraft -> {
				var sets = minecraft.overworld().getChunkSource().getGeneratorState().possibleStructureSets();
				if (!sets.isEmpty()) {
					throw new AssertionError("still built: " + sets);
				}
			});
		}

		AshesConfig config = AshesConfig.get();
		List<String> leftOut = config.structuresLeftOut;
		config.structuresLeftOut = leftOut.stream().filter(name -> !VISITED.contains(name)).toList();
		try {
			visit(context);
		} finally {
			config.structuresLeftOut = leftOut;
		}
	}

	private static TestSingleplayerContext newWorld(final ClientGameTestContext context) {
		return context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create();
	}

	private static void visit(final ClientGameTestContext context) {
		try (var world = newWorld(context)) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			// These two come from templates, the mine is built piece by piece.
			search(context, world, StructureTags.RUINED_PORTAL);
			search(context, world, StructureTags.SHIPWRECK);
			search(context, world, StructureTags.MINESHAFT);
			BlockPos rail = server.computeOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				var carts = player.level().getEntitiesOfClass(MineCart.class, player.getBoundingBox().inflate(SIZE, 80.0, SIZE));
				return carts.isEmpty() ? null : carts.getFirst().blockPosition();
			});
			if (rail == null) {
				throw new AssertionError("no carts at all");
			}

			server.runCommand("effect give @a night_vision infinite 0 true");
			server.runCommand("tp @p %d %d %d facing %d %d %d".formatted(rail.getX() + 1, rail.getY(), rail.getZ() + 2, rail.getX(), rail.getY(), rail.getZ()));
			Screenshots.showHud(context, false);
			context.waitTicks(40);
			context.takeScreenshot(TestScreenshotOptions.of("old_mine").disableCounterPrefix().withSize(1280, 720));
		}
	}

	/** Goes to the nearest of a kind of ruin and looks for anything that should have been gone by now. */
	private static void search(final ClientGameTestContext context, final TestSingleplayerContext world, final TagKey<Structure> kind) {
		var server = world.getServer();
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			BlockPos ruin = Objects.requireNonNull(player.level().findNearestMapStructure(kind, BlockPos.ZERO, 100, false), "none of " + kind);
			player.teleportTo(ruin.getX(), 20.0, ruin.getZ());
		});
		context.waitTicks(200);
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			var level = player.level();
			int built = 0;
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-SIZE, -80, -SIZE), player.blockPosition().offset(SIZE, 120, SIZE))) {
				var state = level.getBlockState(pos);
				if (state != Ruins.aged(state)) {
					throw new AssertionError(kind.location() + ": " + state + " at " + pos);
				}

				built += state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS) || state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) ? 1 : 0;
			}

			if (built == 0) {
				throw new AssertionError("nothing stands at " + kind.location());
			}

			if (!level.getEntitiesOfClass(MinecartChest.class, player.getBoundingBox().inflate(SIZE, 80.0, SIZE)).isEmpty()) {
				throw new AssertionError("a chest minecart");
			}

			System.out.println("ruins: " + kind.location() + " at " + player.blockPosition() + ", " + built + " blocks");
		});
	}
}
