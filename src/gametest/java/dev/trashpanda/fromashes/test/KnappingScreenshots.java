package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.client.KnappingScreen;
import dev.trashpanda.fromashes.knapping.HandKnapping;
import dev.trashpanda.fromashes.knapping.KnappedShape;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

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
			this.arrowTip(context, world);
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

		if (leather) {
			this.give(context, world, "weapon.mainhand", "minecraft:bone");
		}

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

	/** Breaks a shard in two with bone, and works a half until it is an arrow tip. */
	private void arrowTip(final ClientGameTestContext context, final TestSingleplayerContext world) {
		this.give(context, world, "weapon.mainhand", "minecraft:bone");
		this.give(context, world, "weapon.offhand", "from-ashes:rock_shard[from-ashes:material=\"from-ashes:flint\"] 1");
		this.give(context, world, "armor.legs", "minecraft:leather");
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		for (int blow = 0; blow < 80; blow++) {
			boolean left = blow % 2 == 0;
			boolean done = world.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				KnappedShape shape = player.getOffhandItem().get(HandKnapping.SHAPE);
				if (shape == null || shape.made() == KnappedShape.Made.ARROW_TIP) {
					return true;
				}

				boolean whole = shape.has(KnappedShape.WIDTH / 2, 30);
				for (int y = whole ? 20 : 0; y < (whole ? 21 : KnappedShape.HEIGHT); y++) {
					for (int i = 0; i < KnappedShape.WIDTH; i++) {
						int x = left ? i : KnappedShape.WIDTH - 1 - i;
						if (shape.isEdge(x, y) && (whole || shape.shade(x, y) < 0)) {
							HandKnapping.strike(player, new HandKnapping.Blow(x, y, 0.0F));
							return false;
						}
					}
				}

				return true;
			});
			if (done) {
				break;
			}

			context.waitTicks(4);
		}

		this.point(context, 250, 60);
		context.waitTicks(10);
		this.shot(context, "arrow_tip");
		context.getInput().pressMouse(RIGHT);
		context.waitTicks(10);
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
