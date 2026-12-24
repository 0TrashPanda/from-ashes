package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.preserving.Preserving;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Racks on the ground and over a fire, and what comes off them. */
public class PreservingScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 22");
			server.runCommand("execute at @p run setblock ~1 ~ ~3 from-ashes:drying_rack[facing=north]" + items("beef", "cod", "sweet_berries", "porkchop"));
			server.runCommand("execute at @p run setblock ~-2 ~ ~4 campfire[lit=true]");
			server.runCommand("execute at @p run setblock ~-2 ~1 ~4 from-ashes:drying_rack[facing=north,over_fire=true]" + items("mutton", "salmon", "rabbit", "beef"));
			server.runCommand("execute at @p run setblock ~3 ~ ~4 from-ashes:drying_rack[facing=west]");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				int slot = 1;
				for (Item item : List.of(Preserving.RACK_ITEM, Preserving.DRIED_MEAT, Preserving.SMOKED_MEAT, Preserving.SALTED_MEAT, Preserving.DRIED_FISH, Preserving.SMOKED_FISH, Preserving.SALTED_FISH, Preserving.DRIED_FRUIT)) {
					inventory.setItem(slot++, new ItemStack(item));
				}
			});
			Screenshots.showHud(context, true);
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("racks").disableCounterPrefix());
			Screenshots.showHud(context, false);
			server.runCommand("execute as @p at @s run tp @s ~1 ~ ~1.3 0 40");
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("rack_close").disableCounterPrefix());
			server.runCommand("execute as @p at @s run tp @s ~-3 ~ ~0.7 0 5");
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("rack_smoking").disableCounterPrefix());
		}
	}

	private static String items(final String... names) {
		StringBuilder items = new StringBuilder("{Items:[");
		for (int slot = 0; slot < names.length; slot++) {
			items.append(slot == 0 ? "" : ",").append("{Slot:%db,id:\"minecraft:%s\",count:1}".formatted(slot, names[slot]));
		}

		return items.append("]}").toString();
	}
}
