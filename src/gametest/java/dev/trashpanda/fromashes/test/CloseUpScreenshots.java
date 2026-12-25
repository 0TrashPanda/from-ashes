package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** One plant from close by and from many sides, on a meadow with a pond. ASHES_CLOSE names the scenes, such as "willow,banana". */
public class CloseUpScreenshots implements FabricClientGameTest {
	private static final List<String> WANTED = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_CLOSE"), "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final String SUMMER = "438000";
	private static final String WINTER = "1014000";

	/** @param from x, y, z of the feet, and how far to turn and to look down, as for the command tp */
	private record View(String name, String from) {
	}

	private record Scene(String name, List<String> build, List<String> seasons, List<View> views) {
	}

	private static final List<Scene> SCENES = List.of(
		new Scene("willow", List.of(
			"fill 20 218 -6 44 218 14 water", "fill 20 217 -6 44 217 14 dirt",
			"place feature from-ashes:willow_tree 0 219 0",
			"place feature from-ashes:willow_tree 25 219 16", "place feature from-ashes:willow_tree 32 219 18", "place feature from-ashes:willow_tree 40 219 16"
		), List.of(SUMMER, WINTER), List.of(
			new View("side", "0.5 219 -15 0 -12"), new View("corner", "11 220 11 135 -10"), new View("under", "2.5 219 -2.5 35 -25"), new View("strands", "0.5 220 -8.5 0 -5"), new View("water", "31 220 -5 0 -7")
		))
	);

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		AshesConfig.get().blocksFromHotToCold = new AshesConfig().blocksFromHotToCold;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			for (String rule : List.of("send_command_feedback false", "advance_time false", "advance_weather false", "random_tick_speed 0")) {
				server.runCommand("gamerule " + rule);
			}

			server.runCommand("gamemode spectator @a");
			for (Scene scene : SCENES) {
				if (!WANTED.isEmpty() && !WANTED.contains(scene.name)) {
					continue;
				}

				server.runCommand("time set " + SUMMER);
				server.runCommand("tp @a 0.5 223 -15 0 0");
				context.waitTicks(20);
				server.runCommand("fill -45 216 -24 50 218 26 grass_block");
				for (int y = 219; y < 250; y += 6) {
					server.runCommand("fill -45 " + y + " -24 50 " + (y + 5) + " 26 air");
				}

				scene.build.forEach(server::runCommand);
				for (String season : scene.seasons) {
					server.runCommand("time set " + season);
					server.runOnServer(minecraft -> {
						ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
						for (int x = -4; x <= 4; x++) {
							for (int z = -4; z <= 4; z++) {
								SnowAndIce.settle(player.level(), player.level().getChunk(x, z));
							}
						}
					});
					context.waitTicks(200);
					for (View view : scene.views) {
						server.runCommand("tp @a " + view.from);
						context.waitTicks(20);
						world.getConnection().waitForChunksRender();
						context.takeScreenshot(TestScreenshotOptions.of(scene.name + "_" + view.name + (season.equals(WINTER) ? "_winter" : "")).disableCounterPrefix().withSize(1600, 900));
					}
				}
			}
		}
	}
}
