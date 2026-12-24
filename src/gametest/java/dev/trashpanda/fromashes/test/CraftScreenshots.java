package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.growing.Growing;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** From grain to bread, compost for the field it comes from, and from two logs to a boat. */
public class CraftScreenshots implements FabricClientGameTest {
	private static final Item[] SHOWN = {Items.WHEAT, Cooking.FLOUR, Cooking.DOUGH, Items.BREAD, Growing.COMPOST};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule send_command_feedback false");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				for (int i = 0; i < SHOWN.length; i++) {
					inventory.setItem(i, new ItemStack(SHOWN[i], 3));
				}
			});
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 25");
			server.runCommand("execute at @p run setblock ~-1 ~ ~2 from-ashes:crushing_stone{Items:[{Slot:0b,id:\"minecraft:wheat\",count:6},{Slot:1b,id:\"from-ashes:flour\",count:12}]}");
			server.runCommand("execute at @p run setblock ~1 ~ ~2 campfire[lit=true]{CookingTotalTimes:[I;600,600,600,600],Items:[%s]}".formatted(
				"{Slot:0b,id:\"from-ashes:dough\",count:1},{Slot:1b,id:\"from-ashes:dough\",count:1},{Slot:2b,id:\"from-ashes:dough\",count:1}"));
			server.runCommand("execute at @p run fill ~-2 ~-1 ~4 ~2 ~-1 ~4 farmland[moisture=7]");
			server.runCommand("execute at @p run fill ~-2 ~ ~4 ~2 ~ ~4 wheat[age=4]");
			server.runCommand("execute at @p run setblock ~3 ~ ~3 composter[level=8]");
			Screenshots.showHud(context, true);
			context.waitTicks(160);
			context.takeScreenshot(TestScreenshotOptions.of("bread").disableCounterPrefix());
			server.runCommand("execute as @p at @s run tp @s ~1 ~ ~0.6 0 40");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("dough").disableCounterPrefix());

			server.runCommand("execute as @p at @s run tp @s ~40 ~ ~ 0 32");
			context.waitTicks(40);
			// The logs first, then every stage, then the boat itself.
			server.runCommand("execute at @p run setblock ~-4 ~ ~3 spruce_log[axis=x]");
			server.runCommand("execute at @p run setblock ~-3 ~ ~3 spruce_log[axis=x]");
			boat(server, -1, 3, "stage=cut,lit=false");
			boat(server, 2, 3, "stage=hollow,lit=false");
			boat(server, -4, 5, "stage=hollow,lit=true");
			boat(server, -1, 5, "stage=charred,lit=false");
			server.runCommand("execute at @p run summon spruce_boat ~3 ~ ~6 {Rotation:[90f,0f]}");
			server.runCommand("clear @a");
			server.runCommand("effect give @a fire_resistance infinite 0 true");
			context.waitTicks(100);
			context.takeScreenshot(TestScreenshotOptions.of("boats").disableCounterPrefix());
			server.runCommand("execute as @p at @s run tp @s ~-1 ~ ~2.5 40 40");
			context.waitTicks(40);
			context.takeScreenshot(TestScreenshotOptions.of("boat_fire").disableCounterPrefix());
		}
	}

	private static void boat(final TestServerContext server, final int x, final int z, final String state) {
		server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:unfinished_boat[facing=east,wood=spruce,%s] strict".formatted(x, z, state));
		server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:unfinished_boat[facing=west,wood=spruce,%s] strict".formatted(x + 1, z, state));
		server.runCommand("execute at @p run data merge block ~%d ~ ~%d {clock:9000000000L}".formatted(x, z));
	}
}
