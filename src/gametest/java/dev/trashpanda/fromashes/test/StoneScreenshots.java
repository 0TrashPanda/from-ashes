package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;

/** Each rock as it lies in the ground, the wall you build of it, and what a hammer cuts out of it. */
public class StoneScreenshots implements FabricClientGameTest {
	private static final List<List<String>> ROCKS = List.of(set("limestone", "flinty_limestone"), set("sandstone", "rusty_sandstone"), set("granite", "pyrite_vein"), set("basalt", "bubbly_basalt"));
	/** A hut with its open side to the south, 5 wide, 5 deep and 3 high, with a low wall next to it. */
	private static final List<String> HUT = List.of(
		"fill ~ ~ ~ ~4 ~2 ~4 %s_bricks", "fill ~ ~ ~ ~4 ~ ~4 %s_cobble", "fill ~1 ~ ~1 ~3 ~2 ~3 air", "fill ~2 ~ ~ ~2 ~1 ~ air",
		"fill ~ ~ ~ ~ ~2 ~ %s_pillar", "fill ~4 ~ ~ ~4 ~2 ~ %s_pillar", "setblock ~2 ~2 ~ chiseled_%s", "setblock ~ ~1 ~2 air", "setblock ~4 ~1 ~2 air",
		"fill ~-1 ~3 ~-1 ~5 ~3 ~5 polished_%s_slab", "fill ~ ~3 ~ ~4 ~3 ~4 polished_%s", "fill ~ ~4 ~ ~4 ~4 ~ %s_brick_stairs[facing=south]", "fill ~ ~4 ~4 ~4 ~4 ~4 %s_brick_stairs[facing=north]",
		"fill ~ ~4 ~1 ~4 ~4 ~3 %s_bricks", "fill ~5 ~ ~1 ~7 ~ ~1 %s_cobble_wall", "setblock ~2 ~ ~-1 %s_cobble_slab");

	private static List<String> set(final String rock, final String variety) {
		return List.of(rock, variety, rock + "_bricks", "chiseled_" + rock, rock + "_brick_stairs[facing=south]", "polished_" + rock + "_slab", rock + "_pillar", "polished_" + rock,
			rock + "_cobble", rock + "_cobble_wall");
	}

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
				server.runCommand("fill " + (x - 2) + " 201 8 " + (x - 1) + " 201 8 from-ashes:" + rock.get(2));
				server.runCommand("setblock " + (x - 1) + " 202 8 from-ashes:" + rock.get(3));
				server.runCommand("setblock " + (x - 2) + " 202 8 from-ashes:" + rock.get(4));
				server.runCommand("setblock " + (x - 1) + " 201 7 from-ashes:" + rock.get(5));
				// Behind it, higher up: what is left of the set.
				server.runCommand("fill " + (x - 2) + " 203 9 " + (x - 2) + " 204 9 from-ashes:" + rock.get(6));
				server.runCommand("setblock " + (x - 1) + " 203 9 from-ashes:" + rock.get(7));
				server.runCommand("fill " + x + " 203 8 " + (x + 1) + " 203 8 from-ashes:" + rock.get(8));
				server.runCommand("fill " + x + " 204 8 " + (x + 1) + " 204 8 from-ashes:" + rock.get(9));
			}

			context.waitTicks(100);
			this.take(context, "stone");

			server.runCommand("fill -40 200 30 40 200 70 grass_block");
			for (int i = 0; i < ROCKS.size(); i++) {
				String at = "execute positioned " + (10 - 9 * i) + " 201 45 run ";
				for (String part : HUT) {
					String full = part.formatted(ROCKS.get(i).getFirst());
					int block = full.lastIndexOf(' ') + 1;
					server.runCommand(at + full.substring(0, block) + (full.endsWith("air") ? "" : "from-ashes:") + full.substring(block));
				}
			}

			server.runCommand("tp @a 0.5 201 33.0 0 0");
			context.waitTicks(100);
			this.take(context, "huts");
			server.runCommand("tp @a 17.5 201 39.5 40 2");
			context.waitTicks(60);
			this.take(context, "hut_near");
		}
	}

	private void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
