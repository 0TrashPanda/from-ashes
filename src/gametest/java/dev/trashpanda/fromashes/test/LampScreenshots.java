package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Lamps by day in every state, and one in a dark room next to what a torch does there. */
public class LampScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set 6000");
			server.runCommand("tp @a 0.0 -60 0.2 0 50");
			for (int fat = 0; fat <= 3; fat++) {
				server.runCommand("setblock " + (1 - fat) + " -60 3 from-ashes:fat_lamp[lit=false,fat=" + fat + "]");
				if (fat > 0) {
					server.runCommand("setblock " + (1 - fat) + " -60 2 from-ashes:fat_lamp[lit=true,fat=" + fat + "]{left:" + 24_000 * fat + "}");
				}
			}

			server.runCommand("item replace entity @a hotbar.0 with from-ashes:fat_lamp");
			server.runCommand("item replace entity @a hotbar.1 with from-ashes:fat_lamp[from-ashes:lamp_fuel=48000]");
			server.runCommand("item replace entity @a hotbar.2 with from-ashes:fat 8");
			server.runCommand("item replace entity @a hotbar.3 with honeycomb 8");
			server.runCommand("item replace entity @a hotbar.4 with from-ashes:honey_bowl");
			context.waitTicks(30);
			world.getConnection().waitForChunksRender();
			shot(context, "lamps");

			server.runCommand("fill -5 -60 1 5 -60 4 air");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(8));
			server.runCommand("time set 18000");
			server.runCommand("fill -5 -61 -1 5 -56 9 oak_planks hollow");
			server.runCommand("tp @a 0.5 -60 0.5 0 20");
			for (String light : new String[]{"fat_lamp[lit=true,fat=3]{left:72000}", "torch[lit=true]", "fat_lamp[lit=false,fat=3]{left:72000}"}) {
				server.runCommand("setblock 1 -60 4 from-ashes:" + light);
				context.waitTicks(20);
				world.getConnection().waitForChunksRender();
				shot(context, "lamp_room_" + (light.startsWith("torch") ? "torch" : light.contains("lit=true") ? "lit" : "out"));
			}
		}

		Screenshots.showHud(context, false);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
