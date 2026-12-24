package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.food.Diet;
import dev.trashpanda.fromashes.food.Foods;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The inventory, with what you ate lately and food of different ages. */
public class FoodScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			context.waitTicks(20);
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				int now = (int) Math.floorDiv(minecraft.overworld().getOverworldClockTime(), 6_000L);
				int[] ages = {0, 60_000, 80_000};
				for (int i = 0; i < ages.length; i++) {
					ItemStack berries = new ItemStack(Items.SWEET_BERRIES, 12);
					berries.set(Spoiling.FRESHNESS, new Freshness(ages[i], now));
					player.getInventory().setItem(9 + i, berries);
				}

				player.getInventory().setItem(12, new ItemStack(Foods.ROTTEN_FOOD, 4));
				Diet.set(player, Diet.Group.MEAT, 1.0F);
				Diet.set(player, Diet.Group.FRUIT, 0.5F);
				Diet.set(player, Diet.Group.VEGETABLES, 0.2F);
			});
			context.waitTicks(5);
			context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
			context.waitTicks(5);
			double[] window = context.computeOnClient(client -> new double[]{client.getWindow().getScreenWidth() / 2.0, client.getWindow().getScreenHeight() / 2.0, client.getWindow().getGuiScale()});
			// Offsets from the middle of the inventory, in its own pixels.
			int[][] spots = {{42, -13}, {-56, 9}};
			for (int i = 0; i < spots.length; i++) {
				context.getInput().setCursorPos(window[0] + spots[i][0] * window[2], window[1] + spots[i][1] * window[2]);
				context.waitTicks(5);
				context.takeScreenshot(TestScreenshotOptions.of("food_" + i).disableCounterPrefix());
			}

			context.setScreen(() -> null);
		}
	}
}
