package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Objects;

/** The same forest through the year. */
public class GrowingScreenshots implements FabricClientGameTest {
	private static final String[][] MOMENTS = {
		{"spring", "78000"}, {"summer", "438000"}, {"autumn_early", "678000"}, {"autumn_full", "726000"}, {"autumn_late", "798000"}, {"winter", "1014000"}, {"spring_again", "1158000"}
	};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set " + MOMENTS[0][1]);
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				var found = player.level().findClosestBiome3d(biome -> biome.is(BiomeTags.IS_FOREST), new BlockPos(0, 64, 0), 6400, 32, 64);
				BlockPos pos = Objects.requireNonNull(found, "no forest").getFirst();
				int y = player.level().getChunk(pos).getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX() & 15, pos.getZ() & 15);
				player.connection.teleport(pos.getX(), y + 16.0, pos.getZ(), 0.0F, 28.0F);
			});
			context.waitTicks(40);
			world.getConnection().waitForChunksRender();
			for (String[] moment : MOMENTS) {
				server.runCommand("time set " + moment[1]);
				server.runCommand("weather " + (moment[0].equals("winter") ? "rain" : "clear"));
				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					int cx = player.blockPosition().getX() >> 4;
					int cz = player.blockPosition().getZ() >> 4;
					for (int x = -7; x <= 7; x++) {
						for (int z = -7; z <= 7; z++) {
							SnowAndIce.settle(player.level(), player.level().getChunk(cx + x, cz + z));
						}
					}
				});
				context.waitTicks(200);
				world.getConnection().waitForChunksRender();
				context.takeScreenshot(TestScreenshotOptions.of("year_" + moment[0]).disableCounterPrefix().withSize(1280, 720));
			}

			server.runCommand("time set 1014000");
			server.runCommand("weather clear");
			context.waitTicks(200);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot(TestScreenshotOptions.of("year_winter_clear").disableCounterPrefix().withSize(1920, 1080));

			// Vines on trees that are still bare in early spring, and on some that are not.
			server.runCommand("time set 1158000");
			server.runCommand("execute as @a at @s run tp @s 0 224 -10 0 5");
			context.waitTicks(20);
			server.runCommand("fill -12 224 0 12 228 0 oak_leaves[persistent=true]");
			server.runCommand("fill -12 224 -1 12 228 -1 vine[south=true]");
			context.waitTicks(200);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot(TestScreenshotOptions.of("vines_in_spring").disableCounterPrefix().withSize(1280, 720));
			server.runCommand("fill -12 224 -1 12 228 0 air");

			// A bed of frozen crops between living ones.
			server.runCommand("time set 1014000");
			server.runCommand("weather clear");
			server.runCommand("execute as @a at @s run tp @s 0 220 -4 0 32");
			context.waitTicks(20);
			server.runCommand("fill -6 218 -6 6 218 6 grass_block");
			server.runCommand("fill -3 218 -1 3 218 0 farmland[moisture=7]");
			server.runCommand("fill -3 219 -1 0 219 0 from-ashes:withered_crop");
			server.runCommand("fill 1 219 -1 2 219 0 wheat[age=4]");
			server.runCommand("fill 3 219 -1 3 219 0 " + Ashes.id("flax_crop") + "[age=5]");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("frozen_crops").disableCounterPrefix());
		}
	}
}
