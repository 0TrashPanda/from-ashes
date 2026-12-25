package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.woods.Wood;
import dev.trashpanda.fromashes.woods.Woods;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.util.List;
import java.util.Map;

/** Each wood as a tree and as a house, and all of them next to each other. ASHES_WOODS picks some, separated by commas. */
public class WoodScreenshots implements FabricClientGameTest {
	private static final Map<String, String> TREES = Map.of("fruitwood", "apple", "sweet_cherry", "cherry", "date_palm", "date");

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		String picked = System.getenv("ASHES_WOODS");
		List<String> woods = Woods.all().stream().map(Wood::name).filter(name -> picked == null || List.of(picked.split(",")).contains(name)).toList();
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set 5000");
			server.runCommand("gamemode spectator @a");
			context.runOnClient(client -> client.options.fov().set(70));
			context.getInput().pressKey(InputConstants.KEY_F1);
			server.runCommand("tp @a 0 202 0");
			context.waitTicks(60);
			for (String wood : woods) {
				String id = "from-ashes:" + wood;
				server.runCommand("fill -20 199 -4 20 199 24 grass_block");
				for (int y = 200; y < 224; y += 8) {
					server.runCommand("fill -20 " + y + " -4 20 " + (y + 7) + " 24 air");
				}

				server.runCommand("place feature from-ashes:" + TREES.getOrDefault(wood, wood) + "_tree 7 200 9");
				// A house front: posts of logs, boards between, a door, a window with a trapdoor and a roof of stairs.
				server.runCommand("fill -7 200 8 -1 202 8 " + id + "_planks");
				for (int x : new int[]{-7, -1}) {
					server.runCommand("fill " + x + " 200 8 " + x + " 202 8 " + id + "_log");
				}

				server.runCommand("fill -7 203 7 -1 203 7 " + id + "_stairs[facing=south]");
				server.runCommand("fill -7 204 8 -1 204 8 " + id + "_slab");
				server.runCommand("fill -7 203 8 -1 203 8 from-ashes:stripped_" + wood + "_log[axis=x]");
				server.runCommand("setblock -4 200 8 " + id + "_door[facing=south,half=lower]");
				server.runCommand("setblock -4 201 8 " + id + "_door[facing=south,half=upper]");
				server.runCommand("setblock -2 201 7 " + id + "_trapdoor[facing=north,open=true]");
				server.runCommand("setblock -6 201 7 " + id + "_shelf[facing=north]");
				server.runCommand("setblock -3 201 7 " + id + "_button[facing=north,face=wall]");
				server.runCommand("fill 0 200 8 2 200 8 " + id + "_fence[east=true,west=true]");
				server.runCommand("setblock 3 200 8 " + id + "_fence_gate[facing=north]");
				server.runCommand("setblock -8 200 6 " + id + "_sign[rotation=8]");
				server.runCommand("setblock 0 202 8 " + id + "_wall_hanging_sign[facing=north]");
				server.runCommand("setblock -4 200 7 " + id + "_pressure_plate");
				server.runCommand("setblock 0 200 5 " + id + "_log[axis=x]");
				server.runCommand("setblock 1 200 5 " + id + "_log[axis=x]");
				server.runCommand("setblock 0 201 5 " + id + "_log[axis=z]");
				server.runCommand("summon " + id + "_boat -5 200 4 {Rotation:[60f,0f]}");
				server.runCommand("tp @a 0.5 200.4 -1.5 0 -8");
				context.waitTicks(30);
				world.getConnection().waitForChunksRender();
				context.takeScreenshot(TestScreenshotOptions.of("wood_" + wood).disableCounterPrefix().withSize(1280, 720));
				server.runCommand("kill @e[type=!player]");
			}

			if (picked == null || picked.contains("things")) {
				server.runCommand("fill -20 200 -4 20 207 24 air");
				server.runCommand("fill -5 200 3 5 203 3 from-ashes:pine_planks");
				String[] things = {"birch_bark", "lime_bast", "willow_bark", "bark", "ash_stave", "yew_stave", "yew_bow"};
				for (int i = 0; i < things.length; i++) {
					server.runCommand("summon item_frame " + (3 - i) + " 202 2 {Facing:2b,Item:{id:\"from-ashes:" + things[i] + "\"}}");
				}

				server.runCommand("item replace entity @a weapon.mainhand with from-ashes:yew_bow");
				server.runCommand("gamemode creative @a");
				server.runCommand("tp @a 0.5 200 -1.5 0 0");
				context.getInput().pressKey(InputConstants.KEY_F1);
				context.waitTicks(30);
				context.takeScreenshot(TestScreenshotOptions.of("wood_things").disableCounterPrefix().withSize(1280, 720));
				server.runCommand("give @a arrow 8");
				context.waitTicks(5);
				context.getInput().holdKey(options -> options.keyUse);
				context.waitTicks(30);
				context.takeScreenshot(TestScreenshotOptions.of("wood_bow").disableCounterPrefix().withSize(1280, 720));
				context.getInput().releaseKey(options -> options.keyUse);
			}
		}
	}
}
