package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Places where stained soil comes to the surface, a hole dug there, and every soil in front of its rock. */
public class SoilScreenshots implements FabricClientGameTest {
	private static final Map<String, String> SPOTS = new LinkedHashMap<>();
	private static final List<String> SOILS = List.of("limestone_soil", "sandstone_soil", "granite_soil", "basalt_soil", "iron_stained_soil", "copper_stained_soil");
	private static final List<String> ROCKS = List.of("limestone", "sandstone", "granite", "basalt", "sandstone", "basalt");

	static {
		SPOTS.put("forest", "-288 70 -297");
		SPOTS.put("forest_bank", "-336 71 -369");
		SPOTS.put("clearing", "552 70 -297");
		SPOTS.put("meadow", "-2396 69 272");
		SPOTS.put("copper", "-1296 67 -1250");
	}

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
			server.runCommand("time set 438000");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			Screenshots.showHud(context, false);
			SPOTS.forEach((name, spot) -> {
				server.runCommand("tp @a " + spot + " 0 20");
				context.waitTicks(300);
				this.take(context, "soil_" + name);
			});

			// A hole dug through the patch in the clearing.
			server.runCommand("tp @a 552 70 -295 0 30");
			context.waitTicks(200);
			server.runCommand("fill 547 67 -294 557 69 -288 air");
			context.waitTicks(60);
			this.take(context, "soil_dug");

			server.runCommand("tp @a 0.5 202 -8.5 0 18");
			context.waitTicks(100);
			server.runCommand("fill -16 199 -10 16 199 12 dirt");
			server.runCommand("fill -16 200 -10 16 200 12 grass_block");
			for (int i = 0; i < SOILS.size(); i++) {
				int x = -11 + 4 * i;
				String rock = ROCKS.get(i);
				server.runCommand("fill " + x + " 200 -1 " + (x + 2) + " 200 2 from-ashes:" + SOILS.get(i));
				server.runCommand("fill " + x + " 201 3 " + (x + 2) + " 201 3 from-ashes:" + rock);
				server.runCommand("setblock " + x + " 201 1 short_grass");
				server.runCommand("setblock " + (x + 1) + " 201 0 from-ashes:loose_" + rock);
				server.runCommand("setblock " + (x + 2) + " 201 1 from-ashes:loose_flint");
			}

			server.runCommand("fill -1 200 -5 1 200 -3 dirt");
			context.waitTicks(100);
			this.take(context, "soil_and_rock");
		}
	}

	private void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
