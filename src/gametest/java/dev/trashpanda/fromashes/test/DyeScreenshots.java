package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Dye baths in several colours, bark, and fur clothes that were dyed. */
public class DyeScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
			int x = -3;
			for (String color : List.of("brown", "purple", "yellow", "blue")) {
				server.runCommand("execute at @p run setblock ~%d ~-1 ~3 campfire[lit=true]".formatted(x));
				server.runCommand("execute at @p run setblock ~%d ~ ~3 from-ashes:cooking_pot[hanging=true,content=dye,color=%s,boiling=%s]".formatted(x, color, x < 0));
				x += 2;
			}

			// From above, to look into the pots.
			server.runCommand("execute at @p run setblock ~ ~1 ~1 oak_planks");
			server.runCommand("execute as @p at @s run tp @s ~ ~2 ~1 0 50");
			context.waitTicks(20);
			shot(context, "dye_baths");
			server.runCommand("execute as @p at @s run tp @s ~ ~-2 ~-1");
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				Map.of(EquipmentSlot.HEAD, dyed(Hides.FUR_HAT, DyeColor.RED), EquipmentSlot.CHEST, dyed(Hides.FUR_COAT, DyeColor.BLUE),
					EquipmentSlot.LEGS, dyed(Hides.FUR_TROUSERS, DyeColor.YELLOW), EquipmentSlot.FEET, new ItemStack(Hides.FUR_BOOTS)).forEach(player::setItemSlot);
				List<ItemStack> items = new ArrayList<>(List.of(new ItemStack(Harvesting.BARK, 8), new ItemStack(Items.LEAF_LITTER), new ItemStack(Items.GLOW_LICHEN),
					new ItemStack(Cooking.POT_ITEM), new ItemStack(Hides.FUR_COAT)));
				for (DyeColor color : List.of(DyeColor.RED, DyeColor.GREEN, DyeColor.WHITE, DyeColor.BLACK)) {
					items.add(dyed(Hides.FUR_COAT, color));
				}

				Items.DYE.asList().forEach(dye -> items.add(new ItemStack(dye)));
				for (int slot = 0; slot < items.size(); slot++) {
					player.getInventory().setItem(9 + slot, items.get(slot));
				}
			});
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(20);
			context.getInput().setCursorPos(5, 5);
			context.waitTicks(5);
			shot(context, "dye_items");
			double[] window = context.computeOnClient(client -> new double[]{client.getWindow().getScreenWidth() / 2.0, client.getWindow().getScreenHeight() / 2.0, client.getWindow().getGuiScale()});
			context.getInput().setCursorPos(window[0] - 72 * window[2], window[1] + 9 * window[2]);
			context.waitTicks(5);
			shot(context, "dye_tooltip");
			context.setScreen(() -> null);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 160 5");
			context.waitTicks(20);
			shot(context, "dyed_fur_worn");
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
	}

	private static ItemStack dyed(final Item clothes, final DyeColor color) {
		return DyedItemColor.applyDyes(new ItemStack(clothes), List.of(color));
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
