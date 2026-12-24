package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.disease.Diseases;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Badly hurt, in the world and in the inventory, and putting on a bandage. */
public class WoundScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 50");
			context.waitTicks(20);
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, new ItemStack(Wounds.BANDAGE, 3));
				player.getInventory().setItem(1, new ItemStack(Wounds.POULTICE, 2));
				player.getInventory().setItem(2, new ItemStack(Wounds.SPLINT, 2));
				player.hurtServer(player.level(), player.damageSources().fall(), 6.0F);
			});
			context.waitTicks(25);
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				player.hurtServer(player.level(), player.damageSources().source(DamageTypes.ARROW), 7.0F);
			});
			Screenshots.showHud(context, true);
			context.waitTicks(40);
			shot(context, "wounds_0_hurt");
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			shot(context, "wounds_1_inventory");
			context.setScreen(() -> null);
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(20);
			shot(context, "wounds_2_treating");
			context.waitTicks(30);
			context.getInput().releaseKey(options -> options.keyUse);
			shot(context, "wounds_3_treated");
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				player.removeAllEffects();
				for (var illness : List.of(Diseases.STOMACH_SICKNESS, Diseases.INFECTION, Diseases.CHILL, Diseases.SCURVY)) {
					player.addEffect(Conditions.quiet(illness, 12_000, 0));
				}

				player.getInventory().setItem(3, new ItemStack(Diseases.NEEDLE_TEA));
				player.getInventory().setItem(4, new ItemStack(Harvesting.CONIFER_NEEDLES, 7));
			});
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			shot(context, "wounds_4_ill");
			context.setScreen(() -> null);
			Screenshots.showHud(context, false);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
