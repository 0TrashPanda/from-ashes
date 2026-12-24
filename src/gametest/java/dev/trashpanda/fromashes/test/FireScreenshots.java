package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Drills a fire like a player would, and shows torches in every state. */
public class FireScreenshots implements FabricClientGameTest {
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
			server.runCommand("time set 13500");
			server.runCommand("tp @a 0.5 -60 0.5 0 35");
			server.runCommand("setblock 0 -60 2 campfire[lit=false]");
			server.runCommand("fill -4 -60 6 4 -58 6 oak_planks");
			String[] torches = {"lit=false,age=0", "lit=true,age=0", "lit=true,age=15", "lit=false,age=15"};
			for (int i = 0; i < torches.length; i++) {
				server.runCommand("setblock " + (3 - 2 * i) + " -60 4 from-ashes:torch[" + torches[i] + "]");
				server.runCommand("setblock " + (3 - 2 * i) + " -59 5 from-ashes:wall_torch[facing=north," + torches[i] + "]");
			}

			String[] items = {"hand_drill", "bow_drill", "flint_and_pyrite", "torch", "lit_torch[damage=400]", "plant_fibre", "pyrite_chunk"};
			for (int i = 0; i < items.length; i++) {
				server.runCommand("item replace entity @a hotbar." + i + " with from-ashes:" + items[i]);
			}

			server.runCommand("item replace entity @a hotbar.7 with oak_log 8");
			context.waitTicks(30);
			world.getConnection().waitForChunksRender();
			String[] tools = {"drill", "bow", "sparks"};
			for (int i = 0; i < tools.length; i++) {
				int slot = i;
				context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
				context.waitTicks(10);
				context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				for (int moment = 0; moment < 3; moment++) {
					context.waitTicks(moment == 0 ? 20 : 4);
					shot(context, "fire_" + tools[i] + moment);
				}

				context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				context.waitTicks(3);
				server.runCommand("setblock 0 -60 2 campfire[lit=false]");
			}

			server.runCommand("setblock 0 -60 2 campfire[lit=true]");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(7));
			context.waitTicks(10);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			shot(context, "fire_fed");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(4));
			server.runCommand("tp @a 0.5 -60 0.5 0 12");
			context.waitTicks(20);
			shot(context, "fire_torches");
		}

		Screenshots.showHud(context, false);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
