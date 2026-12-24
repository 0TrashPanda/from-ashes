package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Shows what the body feels like, in a flat world. Without a size, because the HUD does not scale along. */
public class HudScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set noon");
			float[] states = {-1.0F, -0.6F, -0.3F, 0.0F, 0.5F, 0.8F};
			for (int i = 0; i < states.length; i++) {
				float warmth = states[i];
				float wetness = i % 2;
				for (int tick = 0; tick < 25; tick++) {
					server.runOnServer(minecraft -> Warmth.set(minecraft.getPlayerList().getPlayers().getFirst(), warmth, wetness));
					context.waitTick();
				}

				context.takeScreenshot(TestScreenshotOptions.of("body_" + i).disableCounterPrefix());
			}
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set noon");
			server.runCommand("tp @a 0.5 -60 0.5 0 40");
			server.runCommand("fill -2 -61 2 2 -61 5 water");
			server.runOnServer(minecraft -> Thirst.set(minecraft.getPlayerList().getPlayers().getFirst(), 5.0F));
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("thirsty").disableCounterPrefix());
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(62);
			context.takeScreenshot(TestScreenshotOptions.of("drinking").disableCounterPrefix());
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			float water = server.computeOnServer(minecraft -> Thirst.of(minecraft.getPlayerList().getPlayers().getFirst()));
			if (water < 9.0F || water > 13.0F) {
				throw new AssertionError("three seconds of drinking left " + water);
			}

			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				int slot = 0;
				for (WaterQuality quality : WaterQuality.values()) {
					player.getInventory().setItem(slot++, Drinking.bowlOf(quality));
				}
			});
			context.waitTicks(10);
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("bowls").disableCounterPrefix());
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		}

		Screenshots.showHud(context, false);
	}
}
