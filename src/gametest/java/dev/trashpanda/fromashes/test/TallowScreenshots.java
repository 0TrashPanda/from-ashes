package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.phys.Vec3;

/** The cooking pot with everything that can be in it, on the ground and over a fire, the frame it hangs from, and the cake of tallow from whole to its last piece. */
public class TallowScreenshots implements FabricClientGameTest {
	private static final String FAT = "water:4,quality:\"clean\",ingredients:[{id:\"from-ashes:fat\",count:8}],heat:100.0f,clock:6000L";
	private static final String MELTED = "tallow:8,ingredients:[{id:\"from-ashes:fat\",count:8}],heat:100.0f,clock:6000L";

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			run(world, "gamerule send_command_feedback false");
			run(world, "gamerule advance_time false");
			run(world, "gamemode spectator @a");
			run(world, "time set 6000");
			Screenshots.showHud(context, false);
			String[] items = {"tallow", "tallow_cake", "unfired_bowl", "unfired_jug", "unfired_jar", "unfired_pot", "cooking_pot", "jug", "jar"};
			for (int i = 0; i < items.length; i++) {
				run(world, "item replace entity @a hotbar." + i + " with from-ashes:" + items[i]);
			}

			String[] fat = {"fat", "soft_fat", "melting_fat", "golden_fat", "clear_fat", "tallow"};
			row(world, 0, fat);
			row(world, 20, "nothing", "water", "raw", "stew", "salt", "dye,color=purple");
			// From nearby, so that everything is seen without the bend at the edges.
			int fov = context.computeOnClient(client -> client.options.fov().get());
			context.runOnClient(client -> client.options.fov().set(30));
			shot(context, world, "pot_fat_ground", 0.5, -59.6, 3.5, 0, 45, 7.2);
			shot(context, world, "pot_fat_close_1", 2.5, -59.55, 3.5, 0, 55, 3.6);
			shot(context, world, "pot_fat_close_2", -0.5, -59.55, 3.5, 0, 55, 3.6);
			shot(context, world, "pot_food_ground", 21.0, -59.6, 3.5, 0, 45, 7.2);

			// Together with the other things of clay, and before it is fired.
			run(world, "setblock 43 -60 4 from-ashes:fired_pottery[shape=bowl]");
			run(world, "setblock 42 -60 4 from-ashes:fired_pottery[shape=jug]");
			run(world, "setblock 41 -60 4 from-ashes:cooking_pot");
			run(world, "setblock 40 -60 4 from-ashes:jar");
			run(world, "setblock 39 -60 4 from-ashes:unfired_pottery[shape=pot,stage=wet]");
			run(world, "setblock 38 -60 4 from-ashes:unfired_pottery[shape=pot,stage=dry]");
			run(world, "setblock 37 -61 4 from-ashes:unfired_pottery[shape=pot,stage=ready]");
			run(world, "setblock 36 -60 4 from-ashes:kiln");
			shot(context, world, "pot_with_others", 40.0, -59.6, 4.5, 0, 22, 8.5);

			// Beside vanilla's own, up close and from where a player stands.
			String[] beside = {"cauldron", "from-ashes:cooking_pot", "water_cauldron[level=3]", "from-ashes:cooking_pot[content=water]", "from-ashes:jar", "from-ashes:fired_pottery[shape=jug]"};
			String[] below = {"cake", "from-ashes:tallow_cake", "cake[bites=3]", "from-ashes:tallow_cake[pieces=5]", "from-ashes:cooking_pot[content=clear_fat]", "honey_block"};
			for (int i = 0; i < beside.length; i++) {
				run(world, "setblock " + (143 - i) + " -60 5 " + beside[i]);
				run(world, "setblock " + (143 - i) + " -60 3 " + below[i]);
			}

			shot(context, world, "pot_vanilla", 141.0, -59.6, 4.5, 0, 35, 8.4);
			shot(context, world, "pot_vanilla_close", 142.5, -59.6, 5.5, 20, 35, 4.6);
			context.runOnClient(client -> client.options.fov().set(70));
			shot(context, world, "pot_vanilla_play", 141.0, -59.6, 4.5, 15, 32, 4.5);
			context.runOnClient(client -> client.options.fov().set(30));

			// Clear fat lets the pot show through, like the water of a cauldron: with open water behind it, and with smoke and foam in front.
			String[] clear = {"water_cauldron[level=3]", "from-ashes:cooking_pot[content=clear_fat]", "from-ashes:cooking_pot[content=clear_fat]", "from-ashes:cooking_pot"};
			for (int i = 0; i < clear.length; i++) {
				run(world, "setblock " + (163 - i) + " -60 3 " + clear[i]);
				run(world, "setblock " + (163 - i) + " -61 4 water");
			}

			run(world, "setblock 157 -60 3 campfire[lit=true]");
			run(world, "setblock 157 -59 3 from-ashes:cooking_pot[hanging=true,content=clear_fat,boiling=true]{" + MELTED + "}");
			context.waitTicks(40);
			shot(context, world, "pot_clear_above", 162.0, -59.6, 3.5, 0, 75, 5.0);
			shot(context, world, "pot_clear_angle", 162.0, -59.6, 3.5, 0, 40, 5.0);
			shot(context, world, "pot_clear_low", 162.0, -59.6, 3.5, 25, 20, 5.0);
			shot(context, world, "pot_clear_fire", 157.5, -58.6, 3.5, 20, 45, 3.6);

			// Everything of clay, with the lamp; behind it unfired, and with grit in the clay.
			String[] clay = {"from-ashes:jar", "from-ashes:cooking_pot", "from-ashes:fired_pottery[shape=jug]", "from-ashes:fired_pottery[shape=bowl]", "from-ashes:fat_lamp"};
			String[] shapes = {"jar", "pot", "jug", "bowl"};
			for (int i = 0; i < clay.length; i++) {
				run(world, "setblock " + (203 - i) + " -60 3 " + clay[i]);
				if (i < shapes.length) {
					run(world, "setblock " + (223 - i) + " -60 5 from-ashes:unfired_pottery[shape=" + shapes[i] + ",stage=dry]");
					run(world, "setblock " + (223 - i) + " -60 3 from-ashes:unfired_pottery[shape=" + shapes[i] + ",stage=wet,tempered=true]");
				}
			}

			String[] lamps = {"lit=false", "lit=false,fat=1", "lit=true,fat=3", "lit=true,fat=2,shaded=true"};
			for (int i = 0; i < lamps.length; i++) {
				run(world, "setblock " + (243 - i) + " -60 3 from-ashes:fat_lamp[" + lamps[i] + "]{left:72000}");
			}

			shot(context, world, "lamps_above", 242.0, -59.7, 3.5, 0, 42, 4.6);
			shot(context, world, "lamps_side", 242.0, -59.6, 3.5, 25, 18, 4.6);
			shot(context, world, "clay_front", 201.5, -59.6, 3.5, 0, 28, 6.4);
			shot(context, world, "clay_side", 202.0, -59.6, 3.5, 40, 32, 5.6);
			shot(context, world, "clay_unfired", 222.0, -59.6, 4.5, 0, 38, 6.4);

			// Fires of each size and a dead one. Blocks can only be put where somebody is near.
			run(world, "tp @a 61 -60 0");
			context.waitTicks(20);
			String[] pots = {"content=fat,boiling=true]{" + FAT + ",progress:300}", "content=soft_fat,boiling=true]{" + FAT + ",progress:1000}", "content=melting_fat,boiling=true]{" + FAT + ",progress:1750}",
				"content=golden_fat,boiling=true]{" + MELTED + ",scraps:4}"};
			for (int i = 0; i < pots.length; i++) {
				run(world, "setblock " + (62 - i) + " -60 4 campfire[lit=" + (i < 3) + ",size=" + Math.max(1, 3 - i) + "]");
				run(world, "setblock " + (62 - i) + " -59 4 from-ashes:cooking_pot[hanging=true," + pots[i]);
			}

			run(world, "setblock 66 -60 4 campfire[lit=true]");
			run(world, "setblock 66 -59 4 from-ashes:cooking_pot[hanging=true,content=stew]");
			context.waitTicks(60);
			shot(context, world, "pot_fire_row", 61.0, -59.0, 4.5, 0, 18, 6.6);
			shot(context, world, "pot_fire_inside", 61.0, -58.6, 4.5, 0, 48, 5.2);
			shot(context, world, "pot_fire_side", 66.5, -58.9, 4.5, -50, 25, 4.8);
			shot(context, world, "pot_fire_end", 66.5, -58.9, 4.5, 90, 15, 4.8);
			shot(context, world, "pot_fire_back", 61.0, -59.0, 4.5, 160, 22, 6.6);

			run(world, "fill 118 -60 0 126 -60 8 snow[layers=2]");
			row(world, 120, "nothing", "water", "tallow");
			run(world, "setblock 120 -60 3 from-ashes:cooking_pot[content=stew,hanging=true]");
			run(world, "setblock 120 -61 3 dirt");
			shot(context, world, "pot_in_snow", 122.0, -59.6, 3.5, 0, 30, 5.6);

			for (int pieces = 1; pieces <= 8; pieces++) {
				run(world, "setblock " + (83 - (pieces - 1) % 4) + " -60 " + (pieces > 4 ? 3 : 4) + " from-ashes:tallow_cake[pieces=" + pieces + "]");
			}

			shot(context, world, "cakes", 82.0, -59.9, 4.0, 0, 38, 5.6);
			shot(context, world, "cakes_other_side", 82.0, -59.9, 4.0, 180, 38, 5.6);

			context.runOnClient(client -> client.options.fov().set(fov));
			// Dropped and in a frame.
			String[] shown = {"cooking_pot", "jug", "jar"};
			for (int i = 0; i < shown.length; i++) {
				run(world, "setblock " + (183 - i) + " -59 5 stone");
				run(world, "summon item_frame " + (183 - i) + " -59 4 {Facing:2b,Item:{id:\"from-ashes:" + shown[i] + "\",count:1}}");
				run(world, "summon item " + (183.5 - i) + " -60 3.5 {Item:{id:\"from-ashes:" + shown[i] + "\",count:1},Motion:[0.0,0.0,0.0],PickupDelay:32767}");
			}

			context.waitTicks(20);
			shot(context, world, "pot_dropped", 182.5, -59.2, 4.0, 0, 20, 4.5);
			run(world, "gamemode survival @a");
			Screenshots.showHud(context, true);
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(6));
			run(world, "tp @a 100.5 -60 4.0 0 15");
			context.waitTicks(12);
			context.takeScreenshot(TestScreenshotOptions.of("pot_in_hand").disableCounterPrefix());
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(7));
			context.waitTicks(12);
			context.takeScreenshot(TestScreenshotOptions.of("jug_in_hand").disableCounterPrefix());
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			context.takeScreenshot(TestScreenshotOptions.of("pot_items").disableCounterPrefix());
			context.setScreen(() -> null);
		}

		Screenshots.showHud(context, false);
	}

	private static void row(final TestSingleplayerContext world, final int x, final String... contents) {
		for (int i = 0; i < contents.length; i++) {
			run(world, "setblock " + (x + 3 - i) + " -60 3 from-ashes:cooking_pot[content=" + contents[i] + "]");
		}
	}

	private static void run(final TestSingleplayerContext world, final String command) {
		world.getServer().runCommand(command);
	}

	/** Looks at a place from so far away. */
	private static void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name, final double x, final double y, final double z, final int yaw, final int pitch, final double away) {
		Vec3 from = new Vec3(x, y, z).subtract(Vec3.directionFromRotation(pitch, yaw).scale(away)).subtract(0.0, 1.62, 0.0);
		run(world, "tp @a %.3f %.3f %.3f %d %d".formatted(from.x, from.y, from.z, yaw, pitch));
		context.waitTicks(12);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1600, 900));
	}
}
