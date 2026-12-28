package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.client.KnappingScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;

import java.util.List;

/** Knaps a shard with the mouse, the way a player does. */
public class KnappingScreenshots implements FabricClientGameTest {
	private static final int LEFT = 1;
	private static final int RIGHT = 3;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.getInput().resizeWindow(1280, 720);
		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set 5000", "gamemode survival @a")) {
				world.getServer().runCommand(command);
			}

			context.waitTicks(80);
			this.knap(context, world, "flint", true);
			this.knap(context, world, "obsidian", false);
		}

		Screenshots.showHud(context, false);
	}

	private void knap(final ClientGameTestContext context, final TestSingleplayerContext world, final String stone, final boolean leather) {
		this.give(context, world, "weapon.mainhand", "minecraft:stick");
		this.give(context, world, "weapon.offhand", "from-ashes:rock_shard[from-ashes:material=\"from-ashes:" + stone + "\"] 3");
		this.give(context, world, "armor.legs", leather ? "minecraft:leather" : "minecraft:air");
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		if (!context.computeOnClient(client -> KnappingScreen.isOpen())) {
			throw new AssertionError("the close-up did not open");
		}

		this.point(context, 250, 60);
		this.shot(context, stone + "_1_raw");
		this.side(context);
		this.shot(context, stone + "_2_one_side");
		for (int i = 0; i < 4; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}

		this.side(context);
		this.shot(context, stone + "_3_both_sides");
		for (int i = 0; i < 4; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}

		this.give(context, world, "weapon.mainhand", "minecraft:bone");
		for (int round = 0; round < 3; round++) {
			for (int[] at : new int[][]{{182, 48}, {190, 52}, {195, 60}, {198, 70}, {176, 50}, {173, 58}}) {
				this.hit(context, at[0], at[1]);
			}
		}

		this.shot(context, stone + "_4_tip");
		context.getInput().pressMouse(RIGHT);
		context.waitTicks(10);
		this.shot(context, stone + "_5_done");
	}

	private void side(final ClientGameTestContext context) {
		for (int y = 72; y <= 146; y += 9) {
			this.hit(context, 212, y);
		}
	}

	private void hit(final ClientGameTestContext context, final int x, final int y) {
		this.point(context, x, y);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(7);
	}

	/** On the picture, which is 356 by 215. */
	private void point(final ClientGameTestContext context, final int x, final int y) {
		double[] at = context.computeOnClient(client -> {
			var window = Minecraft.getInstance().getWindow();
			double scale = Math.min(window.getScreenWidth() / 356.0, window.getScreenHeight() / 215.0);
			return new double[]{window.getScreenWidth() / 2.0 + (x - 178.0) * scale, window.getScreenHeight() / 2.0 + (y - 107.5) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(1);
	}

	private void give(final ClientGameTestContext context, final TestSingleplayerContext world, final String slot, final String item) {
		world.getServer().runCommand("item replace entity @a " + slot + " with " + item);
		context.waitTicks(4);
	}

	private void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of("knapping_" + name).disableCounterPrefix());
	}
}
