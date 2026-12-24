package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.hides.Hides;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/** The bed of pelts from both sides, somebody hurt who sleeps in it, and how that person feels in the morning. */
public class BedScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
			server.runCommand("execute at @p run fill ~-4 ~ ~1 ~4 ~3 ~8 air");
			server.runCommand("execute at @p run fill ~-4 ~-1 ~1 ~4 ~-1 ~8 grass_block");
			bed(server::runCommand, 0, 2, "south", "from-ashes:pelt_bed");
			bed(server::runCommand, -2, 4, "north", "from-ashes:pelt_bed");
			bed(server::runCommand, 2, 2, "south", "white_bed");
			server.runCommand("execute at @p run setblock ~3 ~ ~5 from-ashes:pelt_bed[facing=west,part=foot]");
			server.runCommand("execute at @p run setblock ~2 ~ ~5 from-ashes:pelt_bed[facing=west,part=head]");
			context.waitTicks(40);
			shot(context, "bed_0");
			server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getInventory().setItem(0, new ItemStack(Hides.PELT_BED_ITEM)));
			Screenshots.showHud(context, true);
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			shot(context, "bed_1_item");
			context.setScreen(() -> null);

			// Test worlds stand still, and then a night is not skipped.
			server.runCommand("gamerule minecraft:advance_time true");
			server.runCommand("time set night");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				player.getInventory().clearContent();
				player.setHealth(6.0F);
			});
			context.waitTicks(40);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			server.runOnServer(minecraft -> check(minecraft.getPlayerList().getPlayers().getFirst().isSleeping(), "not asleep"));
			context.waitTicks(30);
			shot(context, "bed_2_asleep");
			context.waitTicks(140);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				check(!player.isSleeping(), "still asleep");
				check(!player.level().isDarkOutside(), "it is still night");
				check(player.getHealth() >= 10.0F, "a night's sleep did not heal: " + player.getHealth());
			});
			shot(context, "bed_3_morning");
			Screenshots.showHud(context, false);
		}
	}

	private static void bed(final Consumer<String> commands, final int x, final int z, final String facing, final String block) {
		int head = facing.equals("south") ? 1 : -1;
		commands.accept("execute at @p run setblock ~%d ~ ~%d %s[facing=%s,part=foot]".formatted(x, z, block, facing));
		commands.accept("execute at @p run setblock ~%d ~ ~%d %s[facing=%s,part=head]".formatted(x, z + head, block, facing));
	}

	private static void check(final boolean fine, final String problem) {
		if (!fine) {
			throw new AssertionError(problem);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
