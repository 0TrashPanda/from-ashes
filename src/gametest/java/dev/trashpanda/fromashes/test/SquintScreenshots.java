package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** The same view with open and with narrowed eyes. */
public class SquintScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.getInput().resizeWindow(1280, 720);
		try (var world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.waitTicks(20);
			float open = this.view(context, "eyes_open");
			context.getInput().holdKey(InputConstants.KEY_C);
			context.waitTicks(20);
			float narrow = this.view(context, "eyes_narrow");
			context.getInput().releaseKey(InputConstants.KEY_C);
			context.waitTicks(20);
			float after = this.view(context, "eyes_open_again");
			if (Math.abs(narrow / open - 0.7F) > 0.01F || Math.abs(after - open) > 0.1F) {
				throw new AssertionError("view was " + open + ", then " + narrow + ", then " + after);
			}
		}
	}

	private float view(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
		return context.computeOnClient(client -> client.gameRenderer.mainCamera().getFov());
	}
}
