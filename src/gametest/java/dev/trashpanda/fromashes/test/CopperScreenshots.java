package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.charcoal.Charcoal;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class CopperScreenshots implements FabricClientGameTest {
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
			server.runCommand("execute at @p run fill ~-4 ~-1 ~2 ~5 ~-1 ~8 from-ashes:granite_soil");
			String ingot = "{Slot:0b,id:\"copper_ingot\",count:1},{Slot:1b,id:\"from-ashes:malachite\",count:9},{Slot:2b,id:\"copper_nugget\",count:9}";
			String pots = "{Slot:0b,id:\"from-ashes:unfired_pot\",count:1},{Slot:1b,id:\"from-ashes:unfired_jar\",count:1},{Slot:2b,id:\"bowl\",count:1},{Slot:3b,id:\"from-ashes:unfired_jug\",count:1}";
			server.runCommand("execute at @p run setblock ~-2 ~ ~3 from-ashes:kiln[facing=north]");
			server.runCommand("execute at @p run setblock ~-1 ~ ~3 from-ashes:kiln[facing=north,fueled=true]{wood:9000,Items:[%s]}".formatted(pots));
			server.runCommand("execute at @p run setblock ~0 ~ ~3 from-ashes:kiln[facing=north,fueled=true,lit=true]{charcoal:9000,heat:900.0f,clock:1000000000L,Items:[%s]}".formatted(ingot));
			server.runCommand("execute at @p run setblock ~2 ~ ~3 from-ashes:crushing_stone{Items:[{Slot:0b,id:\"copper_nugget\",count:6},{Slot:1b,id:\"from-ashes:hammered_copper\",count:5}]}");
			server.runCommand("execute at @p run fill ~-3 ~ ~5 ~-2 ~1 ~5 from-ashes:woodpile[axis=z]");
			server.runCommand("execute at @p run fill ~-1 ~ ~5 ~-1 ~ ~5 from-ashes:woodpile[axis=x]");
			server.runCommand("execute at @p run fill ~1 ~ ~5 ~2 ~ ~5 from-ashes:woodpile[axis=z,lit=true]");
			server.runCommand("execute at @p run setblock ~3 ~ ~5 from-ashes:charcoal_heap");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				var materials = player.level().registryAccess().lookupOrThrow(Materials.REGISTRY);
				ToolParts parts = new ToolParts(materials.getOrThrow(Materials.key("copper")), materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("tendon")));
				ItemStack[] items = {ToolItems.AXE.assemble(parts), ToolItems.KNIFE.assemble(parts), ToolItems.SPEAR.assemble(parts), new ItemStack(Refining.HAMMERED_COPPER, 3),
					new ItemStack(Items.COPPER_INGOT, 4), new ItemStack(Kilns.BLOWPIPE), new ItemStack(Kilns.KILN_ITEM), new ItemStack(Charcoal.WOODPILE_ITEM), new ItemStack(Items.CHARCOAL, 5)};
				for (int i = 0; i < items.length; i++) {
					player.getInventory().setItem(i, items[i]);
				}
			});
			Screenshots.showHud(context, true);
			context.waitTicks(40);
			context.takeScreenshot(TestScreenshotOptions.of("copper").disableCounterPrefix().withSize(1280, 720));
			Screenshots.showHud(context, false);
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @p at @s run tp @s ~-0.6 ~0.9 ~2.0 0 62");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("kiln_near").disableCounterPrefix().withSize(1280, 720));
			server.runCommand("execute as @p at @s run tp @s ~1.0 ~0.2 ~1.6 0 30");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("woodpiles").disableCounterPrefix().withSize(1280, 720));
		}
	}
}
