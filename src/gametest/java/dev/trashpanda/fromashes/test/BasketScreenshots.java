package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.baskets.Baskets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Willow in every stage, baskets, and a fish trap in a pond. */
public class BasketScreenshots implements FabricClientGameTest {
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
			for (int age = 0; age < 4; age++) {
				server.runCommand("execute at @p run setblock ~" + (3 - age) + " ~ ~4 from-ashes:willow[age=" + age + "]");
			}

			server.runCommand("execute at @p run setblock ~-1 ~ ~3 from-ashes:basket");
			server.runCommand("execute at @p run setblock ~-3 ~ ~4 chest");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				int slot = 1;
				for (Item item : List.of(Baskets.WILLOW_SHOOTS, Baskets.BASKET_ITEM, Baskets.GATHERING_BASKET, Baskets.FISH_TRAP_ITEM, Items.BUNDLE)) {
					inventory.setItem(slot++, new ItemStack(item));
				}
			});
			Screenshots.showHud(context, true);
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("baskets").disableCounterPrefix());
			Screenshots.showHud(context, false);
			server.runCommand("execute as @p at @s run tp @s ~-0.5 ~ ~1.2 0 35");
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("basket_close").disableCounterPrefix());
			server.runCommand("execute as @p at @s run tp @s ~1.5 ~ ~0.8 0 25");
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("willow_close").disableCounterPrefix());
			server.runCommand("execute as @p at @s run tp @s ~-1 ~ ~-2 0 25");

			server.runCommand("execute at @p run fill ~-3 ~-1 ~2 ~3 ~-1 ~6 water");
			server.runCommand("execute at @p run fill ~-3 ~ ~2 ~3 ~ ~6 air");
			String fish = "{Items:[{Slot:0b,id:\"minecraft:cod\",count:1},{Slot:1b,id:\"minecraft:salmon\",count:1}]}";
			server.runCommand("execute at @p run setblock ~1 ~-1 ~3 from-ashes:fish_trap[facing=west]" + fish);
			server.runCommand("execute at @p run setblock ~-1 ~-1 ~3 from-ashes:fish_trap[facing=north]" + fish);
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~1 0 50");
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("fish_traps").disableCounterPrefix());
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @p at @s run tp @s ~0.6 ~-1.9 ~0.2 -10 10");
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("fish_trap_close").disableCounterPrefix());
		}
	}
}
