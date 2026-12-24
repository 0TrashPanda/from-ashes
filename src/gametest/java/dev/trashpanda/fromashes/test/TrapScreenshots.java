package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.traps.Traps;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Snares in every stage, and a pit with and without its cover. */
public class TrapScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 35");
			server.runCommand("execute at @p run setblock ~2 ~ ~2 from-ashes:snare{bait:{id:\"minecraft:carrot\",count:1}}");
			server.runCommand("execute at @p run setblock ~1 ~ ~3 from-ashes:snare[facing=east]{bait:{id:\"minecraft:sweet_berries\",count:1}}");
			server.runCommand("execute at @p run setblock ~-1 ~ ~2 from-ashes:snare[stage=sprung]");
			server.runCommand("execute at @p run setblock ~0 ~ ~2 from-ashes:snare");
			server.runCommand("execute at @p run summon rabbit ~0 ~ ~2 {RabbitType:0}");
			server.runOnServer(minecraft -> {
				var inventory = minecraft.getPlayerList().getPlayers().getFirst().getInventory();
				int slot = 1;
				for (Block block : List.of(Traps.SNARE, Traps.PIT_COVER, Traps.STAKES)) {
					inventory.setItem(slot++, new ItemStack(block));
				}
			});
			Screenshots.showHud(context, true);
			context.waitTicks(40);
			shot(context, "snares");
			Screenshots.showHud(context, false);
			server.runCommand("kill @e[type=rabbit]");
			server.runCommand("execute at @p run fill ~-3 ~ ~ ~3 ~ ~4 air");
			server.runCommand("execute at @p run fill ~1 ~-3 ~2 ~3 ~-1 ~4 air");
			server.runCommand("execute at @p run fill ~1 ~-3 ~2 ~3 ~-3 ~4 from-ashes:stakes");
			server.runCommand("execute at @p run fill ~-3 ~-3 ~2 ~-1 ~-2 ~4 air");
			server.runCommand("execute at @p run fill ~-3 ~-1 ~2 ~-1 ~-1 ~4 from-ashes:pit_cover");
			server.runCommand("execute at @p run setblock ~-2 ~-1 ~3 from-ashes:pit_cover{bait:{id:\"minecraft:carrot\",count:1}}");
			context.waitTicks(40);
			shot(context, "pits");
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
