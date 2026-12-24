package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.thirst.Drinking;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/** A hide in every stage from both sides, and somebody dressed for winter. */
public class HideScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 18");
			int x = -4;
			for (String stage : new String[]{"empty", "raw", "fleshed", "bare", "drying_fur", "drying_bare", "pelt", "leather"}) {
				server.runCommand("execute at @p run setblock ~%d ~ ~5 from-ashes:hide_frame[facing=north,stage=%s]".formatted(x, stage));
				server.runCommand("execute at @p run setblock ~%d ~1 ~6 from-ashes:hide_frame[facing=south,stage=%s]".formatted(x++, stage));
			}

			context.waitTicks(20);
			shot(context, "frames");
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				Map.of(EquipmentSlot.HEAD, Hides.FUR_HAT, EquipmentSlot.CHEST, Hides.FUR_COAT, EquipmentSlot.LEGS, Hides.FUR_TROUSERS, EquipmentSlot.FEET, Hides.FUR_BOOTS)
					.forEach((slot, item) -> player.setItemSlot(slot, new ItemStack(item)));
				int slot = 9;
				for (Item item : List.of(Butchering.RAW_HIDE, Hides.PELT, Hides.FUR_HAT, Hides.FUR_COAT, Hides.FUR_TROUSERS, Hides.FUR_BOOTS, Hides.FRAME_ITEM, Drinking.WATERSKIN)) {
					player.getInventory().setItem(slot++, new ItemStack(item));
				}
			});
			context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
			context.waitTicks(20);
			shot(context, "fur_inventory");
			context.setScreen(() -> null);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 160 5");
			context.waitTicks(20);
			shot(context, "fur_worn");
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
