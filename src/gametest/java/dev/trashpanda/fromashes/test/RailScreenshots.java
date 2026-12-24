package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** The same piece of track three times: wood on the left, copper on wood in the middle, vanilla's iron on the right. */
public class RailScreenshots implements FabricClientGameTest {
	private static final String[] RAILS = {"from-ashes:wooden_rail", "from-ashes:copper_topped_rail", "rail"};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 30");
			server.runCommand("execute at @p run fill ~-8 ~ ~-2 ~8 ~6 ~12 air");
			server.runCommand("execute at @p run fill ~-8 ~-1 ~-2 ~8 ~-1 ~12 from-ashes:basalt_soil");
			server.runCommand("execute at @p run fill ~-8 ~ ~6 ~8 ~ ~12 from-ashes:basalt_soil");
			for (int kind = 0; kind < RAILS.length; kind++) {
				int x = 3 - 3 * kind;
				rail(server, kind, x, 0, 2, "north_south");
				rail(server, kind, x, 0, 3, "north_south");
				rail(server, kind, x, 0, 4, "north_south");
				rail(server, kind, x, 0, 5, "ascending_south");
				rail(server, kind, x, 1, 6, "north_south");
				rail(server, kind, x, 1, 7, "north_west");
				rail(server, kind, x - 1, 1, 7, "east_west");
			}

			server.runCommand("execute at @p run summon from-ashes:mine_cart ~ ~0.06 ~4");
			Screenshots.showHud(context, false);
			context.waitTicks(80);
			shoot(context, "rails");
			server.runCommand("kill @e[type=from-ashes:mine_cart]");
			server.runCommand("execute as @p at @s run tp @s ~1.5 ~ ~1 0 40");
			context.waitTicks(20);
			shoot(context, "rails_flat");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~2 0 25");
			context.waitTicks(20);
			shoot(context, "rails_slope");
			server.runCommand("execute as @p at @s run tp @s ~-1 ~1 ~5.4 180 40");
			context.waitTicks(20);
			shoot(context, "rails_curve");
		}
	}

	private static void rail(final TestServerContext server, final int kind, final int x, final int y, final int z, final String shape) {
		server.runCommand("execute at @p run setblock ~" + x + " ~" + y + " ~" + z + " " + RAILS[kind] + "[shape=" + shape + "]");
	}

	private static void shoot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}
}
