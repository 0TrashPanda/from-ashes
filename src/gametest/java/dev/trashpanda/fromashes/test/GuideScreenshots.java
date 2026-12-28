package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;

/** The guide as a new player sees it, and then every chapter with all of its steps. */
public class GuideScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.getInput().resizeWindow(1280, 720);
		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			context.waitTicks(40);
			server.runCommand("give @a from-ashes:granite_chunk");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("guide_step_done").disableCounterPrefix());
			context.getInput().pressKey(InputConstants.KEY_L);
			context.waitTicks(5);
			context.takeScreenshot(TestScreenshotOptions.of("guide_start").disableCounterPrefix());
			// A large screen with a small interface.
			context.runOnClient(client -> client.options.guiScale().set(2));
			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(5);
			context.takeScreenshot(TestScreenshotOptions.of("guide_large_window").disableCounterPrefix());
			context.runOnClient(client -> client.options.guiScale().set(0));
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(2);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			List<String> chapters = List.of("first_day", "hunting", "home", "body", "copper");
			// The game stands still while the screen is open.
			chapters.forEach(chapter -> server.runCommand("advancement grant @a from from-ashes:guide/" + chapter + "/root"));
			context.waitTicks(20);
			context.getInput().pressKey(InputConstants.KEY_L);
			context.waitTicks(5);
			for (String chapter : chapters) {
				context.runOnClient(client -> {
					var advancements = client.player.connection.getAdvancements();
					advancements.setSelectedTab(advancements.get(Ashes.id("guide/" + chapter + "/root")), true);
				});
				context.waitTicks(5);
				context.takeScreenshot(TestScreenshotOptions.of("guide_" + chapter).disableCounterPrefix());
			}

			// Smaller while it is open, and with the mouse on the first step.
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(5);
			context.getInput().setCursorPos(318, 248);
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("guide_small_window").disableCounterPrefix());
			context.getInput().resizeWindow(1280, 720);

			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
		}

		Screenshots.showHud(context, false);
	}
}
