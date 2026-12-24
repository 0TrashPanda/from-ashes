package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;

/** Sandstone cliffs from the ground, and sandstone next to everything it should not be mistaken for. */
public class SandstoneScreenshots implements FabricClientGameTest {
	/** Walls of three by three blocks. */
	private static final List<String> WALLS = List.of("limestone", "sandstone", "hematite_sandstone[amount=1]", "hematite_sandstone[amount=2]",
		"hematite_sandstone[amount=3]", "hematite_sandstone[amount=4]", "sandstone_soil", "iron_stained_soil", "limestone_soil");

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
			server.runCommand("time set noon");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			Screenshots.showHud(context, false);
			context.runOnClient(client -> client.options.renderDistance().set(12));
			server.runCommand("tp @a -4540 131 -4860 -45 8");
			// Waiting for the chunks to render never ends once the view distance was changed.
			context.waitTicks(600);
			this.take(context, "sandstone_cliffs");

			for (int i = 0; i < WALLS.size(); i++) {
				int x = -4550 + 3 * i;
				String wall = WALLS.get(i);
				server.runCommand("fill " + x + " 220 -4850 " + (x + 2) + " 222 -4850 from-ashes:" + wall);
				server.runCommand("fill " + x + " 219 -4853 " + (x + 2) + " 219 -4851 from-ashes:" + (i < 6 ? "sandstone_soil" : wall));
			}

			List<String> loose = List.of("limestone", "sandstone", "hematite", "flint", "granite", "basalt");
			for (int i = 0; i < loose.size(); i++) {
				server.runCommand("setblock " + (-4549 + 3 * i) + " 220 -4852 from-ashes:loose_" + loose.get(i));
			}

			server.runCommand("tp @a -4536.5 221.5 -4862 0 8");
			context.waitTicks(100);
			this.take(context, "sandstone_beside");
		}
	}

	private void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
