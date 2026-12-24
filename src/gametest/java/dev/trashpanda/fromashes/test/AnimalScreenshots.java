package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.item.ItemStack;

/** A dead cow, and cutting it up by holding use. */
public class AnimalScreenshots implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 35");
			server.runCommand("execute at @p run summon cow ~ ~ ~2.2 {NoAI:1b,Rotation:[90f,0f]}");
			server.runCommand("execute at @p run summon sheep ~2.5 ~ ~3 {NoAI:1b}");
			context.waitTicks(10);
			server.runCommand("kill @e[type=cow]");
			server.runCommand("kill @e[type=sheep]");
			server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getInventory().setItem(0, new ItemStack(ToolItems.KNIFE)));
			Screenshots.showHud(context, true);
			context.waitTicks(40);
			shot(context, "carcass_0");
			context.getInput().holdKeyFor(options -> options.keyUse, 50);
			shot(context, "carcass_1_cut");
			context.getInput().holdKeyFor(options -> options.keyUse, 220);
			shot(context, "carcass_2_parts");
			Screenshots.showHud(context, false);
			server.runCommand("execute at @p run fill ~-6 ~-1 ~3 ~-1 ~-1 ~9 sand");
			server.runCommand("execute at @p run fill ~0 ~ ~3 ~5 ~ ~9 snow");
			int x = -5;
			for (String kind : new String[]{"hoof", "paw", "blood"}) {
				for (int step = 0; step < 5; step++) {
					String faded = step < 2 ? "true" : "false";
					server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:tracks[kind=%s,facing=south,faded=%s]".formatted(x, 3 + step, kind, faded));
					server.runCommand("execute at @p run setblock ~%d ~1 ~%d from-ashes:tracks[kind=%s,facing=south,on_snow=true,faded=%s]".formatted(x + 6, 3 + step, kind, faded));
				}

				x += 2;
			}

			context.waitTicks(20);
			shot(context, "tracks");
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
