package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** What minerals are good for besides dye: whitewash, ochre on hides, grains in clay, mica round a flame, and a stone that finds north. */
public class TwoUsesScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode creative @a");
			Screenshots.showHud(context, false);
			server.runCommand("time set 438000");
			server.runCommand("tp @a 0.5 -60 0.5 0 12");
			String[] walls = {"mud_bricks", "from-ashes:limestone_cobble", "from-ashes:sandstone_bricks", "from-ashes:granite_cobble", "from-ashes:basalt_bricks"};
			for (int i = 0; i < walls.length; i++) {
				int x = 7 - 3 * i;
				String white = walls[i].equals("mud_bricks") ? "from-ashes:whitewashed_mud" : walls[i].replace(":", ":whitewashed_");
				server.runCommand("fill " + (x - 2) + " -60 9 " + x + " -57 9 " + walls[i]);
				server.runCommand("fill " + (x - 2) + " -59 9 " + (x - 1) + " -57 9 " + white);
			}

			context.waitTicks(60);
			world.getConnection().waitForChunksRender();
			shot(context, "whitewash");

			server.runCommand("fill -9 -60 1 9 -56 9 air");
			for (int i = 0; i < 4; i++) {
				String stage = new String[]{"fleshed", "bare", "drying_fur", "drying_bare"}[i];
				for (boolean ochred : new boolean[]{false, true}) {
					server.runCommand("setblock " + (4 - 2 * i - (ochred ? 1 : 0)) + " -60 4 from-ashes:hide_frame[facing=north,stage=" + stage + ",ochred=" + ochred + "]{clock:438000L}");
				}
			}

			for (int i = 0; i < 4; i++) {
				String shape = new String[]{"pot", "jar", "jug", "bowl"}[i];
				server.runCommand("setblock " + (3 - i) + " -60 2 from-ashes:unfired_pottery[shape=" + shape + ",stage=" + (i % 2 == 0 ? "wet" : "dry") + ",tempered=true]");
			}

			server.runCommand("setblock -1 -60 2 from-ashes:clay_work[clay=6,tempered=false]");
			server.runCommand("setblock -2 -60 2 from-ashes:clay_work[clay=6,tempered=true]");
			server.runCommand("tp @a 0.5 -60 -0.6 0 28");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "hides_and_clay");

			server.runCommand("fill -9 -60 1 9 -56 9 air");
			for (int i = 0; i < 3; i++) {
				server.runCommand("setblock " + (1 - i) + " -60 2 from-ashes:fat_lamp[lit=" + (i > 0) + ",fat=2,shaded=" + (i < 2) + "]{left:48000}");
			}

			server.runCommand("tp @a 0.5 -60 0.4 0 45");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "shaded_lamps");

			server.runCommand("fill -9 -60 1 9 -56 9 air");
			server.runCommand("item replace entity @a hotbar.0 with from-ashes:hanging_lodestone");
			server.runCommand("item replace entity @a hotbar.1 with from-ashes:lime 4");
			server.runCommand("item replace entity @a hotbar.2 with from-ashes:fat_lamp[from-ashes:lamp_shade=true]");
			Screenshots.showHud(context, true);
			for (String look : new String[]{"north 180", "east -90", "south 0"}) {
				server.runCommand("tp @a 0.5 -60 0.5 " + look.split(" ")[1] + " 5");
				context.waitTicks(80);
				context.takeScreenshot(TestScreenshotOptions.of("lodestone_" + look.split(" ")[0]).disableCounterPrefix());
			}
		}

		Screenshots.showHud(context, false);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
