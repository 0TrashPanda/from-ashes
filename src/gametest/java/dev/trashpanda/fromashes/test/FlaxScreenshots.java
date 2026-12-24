package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.flax.Flax;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Flax from seed to rope. */
public class FlaxScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 25");
			server.runCommand("execute at @p run fill ~-4 ~-1 ~3 ~4 ~-1 ~4 farmland[moisture=7]");
			for (int age = 0; age < 8; age++) {
				server.runCommand("execute at @p run setblock ~" + (4 - age) + " ~ ~4 from-ashes:flax_crop[age=" + age + "]");
			}

			server.runCommand("execute at @p run setblock ~2 ~ ~3 wheat[age=7]");
			server.runCommand("execute at @p run setblock ~-3 ~ ~2 from-ashes:wild_flax");
			server.runCommand("execute at @p run setblock ~-2 ~ ~2 cornflower");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				int slot = 1;
				for (Item item : List.of(Flax.SEEDS, Flax.STALKS, Flax.RETTED, Flax.DRIED, Flax.FIBRE, Flax.LINEN, Flax.COMB, Flax.SPINDLE)) {
					inventory.setItem(slot++, new ItemStack(item));
				}

				inventory.setItem(0, new ItemStack(Flax.ROPE_ITEM));
			});
			Screenshots.showHud(context, true);
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("flax").disableCounterPrefix());
			Screenshots.showHud(context, false);

			// A pool with every amount, and a cliff with a rope.
			server.runCommand("execute at @p run fill ~-4 ~ ~2 ~4 ~ ~4 air");
			server.runCommand("execute at @p run fill ~-4 ~-1 ~2 ~4 ~-1 ~4 water");
			for (int sheaves = 1; sheaves <= 4; sheaves++) {
				server.runCommand("execute at @p run setblock ~" + (5 - sheaves * 2) + " ~-1 ~3 from-ashes:soaking_flax[sheaves=" + sheaves + ",retted=" + (sheaves == 3) + "]");
			}

			server.runCommand("execute at @p run fill ~-2 ~ ~6 ~2 ~4 ~6 stone");
			server.runCommand("execute at @p run setblock ~ ~4 ~5 from-ashes:rope[facing=north,tied=true]");
			server.runCommand("execute at @p run fill ~ ~1 ~5 ~ ~3 ~5 from-ashes:rope[facing=north,tied=false]");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 15");
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("soaking_and_rope").disableCounterPrefix());
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~-0.6 ~1.2 0 55");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("soaking").disableCounterPrefix());
		}
	}
}
