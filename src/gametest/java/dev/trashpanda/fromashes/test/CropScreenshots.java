package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;

/** Fields of every crop, young, half grown and ripe, to see whether they belong together. */
public class CropScreenshots implements FabricClientGameTest {
	private static final int WIDE = 3;
	private static final int LONG = 3;

	/** @param ages young, half grown, ripe */
	private record Crop(String block, List<Integer> ages) {
	}

	private static final List<Crop> CROPS = List.of(
		new Crop("wheat", List.of(1, 4, 7)), new Crop("carrots", List.of(1, 4, 7)), new Crop("potatoes", List.of(1, 4, 7)),
		new Crop("beetroots", List.of(0, 2, 3)), new Crop("from-ashes:flax_crop", List.of(1, 4, 7))
	);

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamerule advance_time false");
			server.runCommand("time set noon");
			server.runCommand("gamemode spectator @a");
			Screenshots.showHud(context, false);
			server.runCommand("tp @a 0 100 0 0 0");
			context.waitTicks(20);
			server.runCommand("fill -16 99 -10 16 99 20 grass_block");
			for (int crop = 0; crop < CROPS.size(); crop++) {
				int x = 8 - crop * (WIDE + 1);
				for (int age = 0; age < 3; age++) {
					int z = 2 + age * (LONG + 1);
					server.runCommand("fill %d 99 %d %d 99 %d farmland[moisture=7]".formatted(x - WIDE + 1, z, x, z + LONG - 1));
					server.runCommand("fill %d 100 %d %d 100 %d %s[age=%d]".formatted(x - WIDE + 1, z, x, z + LONG - 1, CROPS.get(crop).block(), CROPS.get(crop).ages().get(age)));
				}
			}

			this.shot(context, world, "crops", "-0.5 101.5 -3 0 24");
			for (int crop = 0; crop < CROPS.size(); crop++) {
				this.shot(context, world, "crop_" + crop, "%.1f 100 -0.8 0 14".formatted(8.0 - crop * (WIDE + 1) - 0.5));
			}

			// A whole field of wheat, of each age, seen the way a farmer does.
			for (int age = 0; age < 8; age++) {
				server.runCommand("fill -4 99 2 4 99 12 farmland[moisture=7]");
				server.runCommand("fill -16 100 2 16 100 14 air");
				server.runCommand("fill -4 100 2 4 100 12 wheat[age=%d]".formatted(age));
				if (age % 2 == 1) {
					this.shot(context, world, "wheat_field_" + age, "0.5 100 -0.5 0 12");
				}
			}
		}
	}

	private void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name, final String from) {
		world.getServer().runCommand("tp @a " + from);
		context.waitTicks(20);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}
}
