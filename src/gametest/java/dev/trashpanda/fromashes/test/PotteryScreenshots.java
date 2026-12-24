package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.thirst.Drinking;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Clay from the first coil to the fire, and what comes out of it, over a campfire and in the inventory. */
public class PotteryScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 32");
			for (int clay = 1; clay <= 8; clay++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~5 from-ashes:clay_work[clay=%d]".formatted(clay - 5, clay));
			}

			int x = -3;
			for (String shape : new String[]{"bowl", "jug", "pot", "jar"}) {
				server.runCommand("execute at @p run setblock ~%d ~ ~4 from-ashes:unfired_pottery[shape=%s,stage=wet]".formatted(x, shape));
				server.runCommand("execute at @p run setblock ~%d ~ ~3 from-ashes:unfired_pottery[shape=%s,stage=dry]".formatted(x, shape));
				server.runCommand("execute at @p run setblock ~%d ~ ~2 from-ashes:fired_pottery[shape=%s]".formatted(x++, shape));
			}

			server.runCommand("execute at @p run setblock ~2 ~-1 ~3 air");
			server.runCommand("execute at @p run setblock ~3 ~-1 ~3 air");
			server.runCommand("execute at @p run setblock ~2 ~-1 ~3 from-ashes:unfired_pottery[shape=jug,stage=stacked]");
			server.runCommand("execute at @p run setblock ~3 ~-1 ~3 from-ashes:unfired_pottery[shape=jug,stage=ready,lit=true]");
			context.waitTicks(20);
			shot(context, "pottery");
			server.runCommand("execute at @p run fill ~-6 ~ ~1 ~6 ~ ~6 air");
			server.runCommand("execute at @p run fill ~-6 ~-1 ~1 ~6 ~-1 ~6 grass_block");
			x = -3;
			for (String content : new String[]{"water", "raw", "stew", "salt"}) {
				server.runCommand("execute at @p run setblock ~%d ~-1 ~3 campfire[lit=%s]".formatted(x, !content.equals("salt")));
				server.runCommand("execute at @p run setblock ~%d ~ ~3 from-ashes:cooking_pot[hanging=true,content=%s,boiling=%s]".formatted(x, content, content.equals("raw")));
				x += 2;
			}

			context.waitTicks(20);
			shot(context, "pots_cooking");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				List<ItemStack> items = new ArrayList<>();
				for (Shape shape : Shape.values()) {
					items.add(new ItemStack(Pottery.unfired(shape)));
					items.add(new ItemStack(Pottery.fired(shape)));
				}

				items.addAll(List.of(new ItemStack(Cooking.STEW), new ItemStack(Cooking.SALT), new ItemStack(Drinking.WATER_BOWL), new ItemStack(Items.MUSHROOM_STEW),
					new ItemStack(Items.RABBIT_STEW), new ItemStack(Items.BEETROOT_SOUP), new ItemStack(Items.CLAY_BALL)));
				for (int slot = 0; slot < items.size(); slot++) {
					inventory.setItem(9 + slot, items.get(slot));
				}
			});
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(20);
			shot(context, "pottery_items");
			context.setScreen(() -> null);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
