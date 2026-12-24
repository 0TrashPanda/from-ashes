package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Spears in the hand and in the inventory, next to vanilla's. */
public class ToolScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				var materials = minecraft.registryAccess().lookupOrThrow(Materials.REGISTRY);
				var wood = materials.getOrThrow(Materials.key("wood"));
				var tendon = materials.getOrThrow(Materials.key("tendon"));
				var flint = materials.getOrThrow(Materials.key("flint"));
				var obsidian = materials.getOrThrow(Materials.key("obsidian"));
				inventory.setItem(0, ToolItems.SPEAR.assemble(new ToolParts(flint, wood, tendon)));
				inventory.setItem(1, ToolItems.SPEAR.assemble(new ToolParts(obsidian, wood, tendon)));
				inventory.setItem(2, new ItemStack(Items.STONE_SPEAR));
				inventory.setItem(3, ToolItems.SPEAR_HEAD.of(flint, 1));
				inventory.setItem(4, ToolItems.KNIFE_BLADE.of(flint, 1));
				inventory.setItem(5, new ItemStack(ToolItems.BONE_NEEDLE));
				inventory.setItem(6, new ItemStack(ToolItems.BONE_AWL));
				inventory.setItem(7, ToolItems.KNIFE.assemble(new ToolParts(flint, wood, tendon)));
				inventory.setItem(8, new ItemStack(Items.BONE));
			});
			Screenshots.showHud(context, true);
			context.waitTicks(30);
			context.takeScreenshot(TestScreenshotOptions.of("spear").disableCounterPrefix());
			Screenshots.showHud(context, false);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("spear_held").disableCounterPrefix());
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
	}
}
