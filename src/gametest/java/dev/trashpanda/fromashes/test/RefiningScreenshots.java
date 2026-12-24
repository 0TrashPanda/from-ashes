package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.refining.Refinable;
import dev.trashpanda.fromashes.refining.Refining;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class RefiningScreenshots implements FabricClientGameTest {
	private static String heap(final int slot, final Item item, final int count) {
		return "{Slot:%db,id:\"%s\",count:%d}".formatted(slot, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item), count);
	}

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
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 30");
			server.runCommand("execute at @p run fill ~-4 ~-1 ~2 ~4 ~-1 ~8 from-ashes:granite_soil");
			String[] stones = {
				heap(0, GeologyBlocks.chunk(Mineral.MALACHITE), 8),
				heap(0, GeologyBlocks.chunk(Mineral.NATIVE_COPPER), 4) + "," + heap(1, Refining.crushed(Refinable.NATIVE_COPPER), 8),
				heap(1, Refining.crushed(Refinable.HEMATITE), 24),
			};
			for (int i = 0; i < stones.length; i++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~3 from-ashes:crushing_stone{Items:[%s]}".formatted(i * 2 - 2, stones[i]));
			}

			server.runCommand("execute at @p run fill ~-3 ~ ~6 ~3 ~ ~7 stone");
			server.runCommand("execute at @p run fill ~-2 ~ ~6 ~2 ~ ~6 water");
			server.runCommand("execute at @p run setblock ~-1 ~ ~5 from-ashes:sluice[facing=north]{clock:1000000000L,Items:[%s,%s,%s]}".formatted(
				heap(0, Refining.crushed(Refinable.HEMATITE), 32), heap(1, Refining.RED_OCHRE, 20), heap(2, Refining.GRIT, 9)));
			server.runCommand("execute at @p run setblock ~1 ~ ~5 from-ashes:sluice[facing=north]");
			server.runCommand("execute at @p run fill ~-2 ~ ~5 ~-2 ~ ~5 stone");
			server.runCommand("execute at @p run fill ~0 ~ ~5 ~0 ~ ~5 stone");
			server.runCommand("execute at @p run fill ~2 ~ ~5 ~2 ~ ~5 stone");
			server.runCommand("execute at @p run setblock ~3 ~ ~4 from-ashes:sluice[facing=west]");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				Item[] items = {Refining.WASHING_PAN, Refining.crushed(Refinable.NATIVE_COPPER), Refining.crushed(Refinable.MALACHITE), Refining.crushed(Refinable.HEMATITE),
					Refining.crushed(Refinable.PYRITE), Refining.GRIT, Refining.MALACHITE, Refining.PYRITE_CRYSTALS, Refining.RED_OCHRE};
				for (int i = 0; i < items.length; i++) {
					player.getInventory().setItem(i, new ItemStack(items[i], i == 0 ? 1 : 12));
				}

				player.getInventory().setItem(9, new ItemStack(Refining.CRUSHING_STONE_ITEM));
				player.getInventory().setItem(10, new ItemStack(Refining.SLUICE_ITEM));
				player.getInventory().setItem(11, new ItemStack(Items.COPPER_NUGGET, 12));
			});
			Screenshots.showHud(context, true);
			context.waitTicks(40);
			context.takeScreenshot(TestScreenshotOptions.of("refining").disableCounterPrefix().withSize(1280, 720));
			Screenshots.showHud(context, false);
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @p at @s run tp @s ~-0.3 ~0.3 ~1.1 0 48");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("crushing_near").disableCounterPrefix().withSize(1280, 720));
			server.runCommand("execute as @p at @s run tp @s ~1.0 ~0.1 ~1.8 25 42");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("sluice_near").disableCounterPrefix().withSize(1280, 720));
		}
	}
}
