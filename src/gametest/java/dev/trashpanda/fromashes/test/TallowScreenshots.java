package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Fat in the pot from raw to set, the cake from whole to its last piece, and the items. */
public class TallowScreenshots implements FabricClientGameTest {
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
			String[] looks = {"fat", "soft_fat", "golden_fat", "clear_fat", "tallow"};
			for (int i = 0; i < looks.length; i++) {
				server.runCommand("setblock " + (2 - i) + " -60 3 from-ashes:cooking_pot[content=" + looks[i] + "]");
			}

			for (int pieces = 1; pieces <= 8; pieces++) {
				server.runCommand("setblock " + ((pieces - 1) % 4 * -1 + 12) + " -60 " + (pieces > 4 ? 3 : 2) + " from-ashes:tallow_cake[pieces=" + pieces + "]");
			}

			String[] items = {"fat", "tallow", "tallow_cake", "fat_scraps", "cracklings", "wooden_spoon"};
			for (int i = 0; i < items.length; i++) {
				server.runCommand("item replace entity @a hotbar." + i + " with from-ashes:" + items[i]);
			}

			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(5));
			server.runCommand("tp @a 0.5 -60 1.3 0 45");
			context.waitTicks(30);
			world.getConnection().waitForChunksRender();
			shot(context, "tallow_pots");
			server.runCommand("tp @a 11.0 -60 0.4 0 45");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "tallow_cakes");
		}

		Screenshots.showHud(context, false);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
