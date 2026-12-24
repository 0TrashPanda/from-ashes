package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A body in the grass, looking into it, and taking everything back, through a real client. */
public class CorpseScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute at @p run fill ~-6 ~-1 ~-6 ~6 ~-1 ~6 grass_block");
			server.runCommand("execute at @p run fill ~-6 ~ ~-6 ~6 ~4 ~6 air");
			server.runCommand("execute at @p run setworldspawn ~ ~ ~");
			server.runCommand("gamerule respawn_radius 0");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~-3 0 0");
			context.waitTicks(10);
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, new ItemStack(Items.BREAD, 5));
				player.getInventory().setItem(2, new ItemStack(Items.FLINT, 8));
				player.getInventory().setItem(14, new ItemStack(Items.STICK, 40));
				player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
				player.kill(player.level());
			});
			context.waitForScreen(DeathScreen.class);
			context.runOnClient(client -> client.player.respawn());
			context.waitForScreen(null);
			Screenshots.showHud(context, true);
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~-0.5 180 35");
			context.waitTicks(30);
			shot(context, "corpse_0_body");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			shot(context, "corpse_1_menu");
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(5);
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(3);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(3);
			context.getInput().releaseKey(options -> options.keyShift);
			shot(context, "corpse_2_taken");
			Screenshots.showHud(context, false);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
