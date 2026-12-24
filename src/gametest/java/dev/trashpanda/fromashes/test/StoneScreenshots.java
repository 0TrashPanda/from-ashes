package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;

/** Each rock as it lies in the ground, the wall you build of it, and what a hammer cuts out of it. */
public class StoneScreenshots implements FabricClientGameTest {
	private static final List<List<String>> ROCKS = List.of(
		List.of("limestone", "flint_limestone[amount=2]", "stone_bricks", "chiseled_stone_bricks", "stone_brick_stairs[facing=south]", "stone_slab"),
		List.of("sandstone", "hematite_sandstone[amount=2]", "cut_red_sandstone", "chiseled_red_sandstone", "red_sandstone_stairs[facing=south]", "red_sandstone_slab"),
		List.of("granite", "pyrite_granite[amount=2]", "polished_granite", "polished_granite", "granite_stairs[facing=south]", "granite_slab"),
		List.of("basalt", "native_copper_basalt[amount=2]", "polished_basalt[axis=y]", "polished_basalt[axis=y]", "polished_basalt[axis=z]", "polished_basalt[axis=x]"));

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set 438000");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			Screenshots.showHud(context, false);
			server.runCommand("tp @a 0.0 201 -3.0 0 4");
			context.waitTicks(40);
			server.runCommand("fill -20 200 -4 20 200 20 grass_block");
			for (int i = 0; i < ROCKS.size(); i++) {
				List<String> rock = ROCKS.get(i);
				int x = 9 - 7 * i;
				// A bit of cliff on the left, the wall in the middle, the cut forms on the right.
				server.runCommand("fill " + (x + 2) + " 201 9 " + (x + 3) + " 203 10 from-ashes:" + rock.get(0));
				server.runCommand("setblock " + (x + 3) + " 201 8 from-ashes:" + rock.get(0));
				server.runCommand("setblock " + (x + 2) + " 202 9 from-ashes:" + rock.get(1));
				server.runCommand("fill " + x + " 201 8 " + (x + 1) + " 202 8 from-ashes:" + rock.get(0));
				server.runCommand("fill " + (x - 2) + " 201 8 " + (x - 1) + " 201 8 " + rock.get(2));
				server.runCommand("setblock " + (x - 1) + " 202 8 " + rock.get(3));
				server.runCommand("setblock " + (x - 2) + " 202 8 " + rock.get(4));
				server.runCommand("setblock " + (x - 1) + " 201 7 " + rock.get(5));
			}

			context.waitTicks(100);
			this.take(context, "stone");
		}
	}

	private void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
