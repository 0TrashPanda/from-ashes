package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.growing.Growing;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** From grain to bread, and compost for the field it comes from. */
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
		}
	}
}
