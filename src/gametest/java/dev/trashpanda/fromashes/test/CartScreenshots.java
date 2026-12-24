package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class CartScreenshots implements FabricClientGameTest {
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
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 28");
			server.runCommand("execute at @p run fill ~-4 ~-1 ~3 ~4 ~-1 ~8 from-ashes:basalt_soil");
			server.runCommand("execute at @p run setblock ~4 ~ ~5 stone");
			server.runCommand("execute at @p run setblock ~-4 ~ ~3 from-ashes:wooden_rail[shape=north_south]");
			server.runCommand("execute at @p run setblock ~-4 ~ ~4 from-ashes:wooden_rail[shape=north_south]");
			server.runCommand("execute at @p run setblock ~-4 ~ ~5 from-ashes:wooden_rail[shape=north_east]");
			server.runCommand("execute at @p run fill ~-3 ~ ~5 ~2 ~ ~5 from-ashes:wooden_rail[shape=east_west]");
			server.runCommand("execute at @p run setblock ~3 ~ ~5 from-ashes:wooden_rail[shape=ascending_east]");
			server.runCommand("execute at @p run setblock ~4 ~1 ~5 from-ashes:wooden_rail[shape=east_west]");
			server.runCommand("execute at @p run fill ~-3 ~ ~7 ~3 ~ ~7 rail[shape=east_west]");
			server.runCommand("execute at @p run summon minecart ~-1 ~0.06 ~7.0");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				Item[] loads = {GeologyBlocks.chunk(Mineral.MALACHITE), GeologyBlocks.chunk(Rock.GRANITE), Items.STICK, Items.AIR};
				int[] stacks = {36, 20, 10, 0};
				List<MineCart> carts = new ArrayList<>();
				for (int i = 0; i < 4; i++) {
					BlockPos pos = player.blockPosition().offset(-2 + i * 2 - (i == 3 ? 1 : 0) - (i > 0 && i < 3 ? 1 : 0), 0, 5);
					MineCart cart = Carts.CART.create(player.level(), EntitySpawnReason.COMMAND);
					cart.setInitialPos(player.getBlockX() - 3 + i * 1.55 + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5);
					cart.setYRot(0.0F);
					for (int stack = 0; stack < stacks[i]; stack++) {
						cart.insert(new ItemStack(loads[i], loads[i].getDefaultMaxStackSize()));
					}

					player.level().addFreshEntity(cart);
					carts.add(cart);
				}

				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.ROPE_ITEM, 8));
				for (int i = 0; i < 2; i++) {
					carts.get(i).interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
				}

				player.getInventory().setItem(1, new ItemStack(Carts.CART_ITEM));
				player.getInventory().setItem(2, new ItemStack(Items.MINECART));
				player.getInventory().setItem(3, new ItemStack(Carts.WOODEN_RAIL_ITEM, 12));
				player.getInventory().setItem(4, new ItemStack(Items.RAIL, 12));
				player.getInventory().setItem(5, new ItemStack(GeologyBlocks.chunk(Rock.GRANITE), 8));
			});
			Screenshots.showHud(context, true);
			context.waitTicks(80);
			context.takeScreenshot(TestScreenshotOptions.of("carts").disableCounterPrefix().withSize(1280, 720));
			Screenshots.showHud(context, false);
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @p at @s run tp @s ~-1 ~0.2 ~2.2 10 35");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("carts_near").disableCounterPrefix().withSize(1280, 720));
			server.runCommand("execute as @p at @s run tp @s ~-0.4 ~0.6 ~1.4 0 62");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("carts_above").disableCounterPrefix().withSize(1280, 720));
			server.runCommand("gamemode survival @a");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				MineCart cart = player.level().getEntitiesOfClass(MineCart.class, player.getBoundingBox().inflate(8.0)).get(1);
				cart.insert(new ItemStack(GeologyBlocks.chunk(Mineral.FLINT), 8));
				cart.insert(new ItemStack(Items.STICK, 40));
				player.openMenu(cart);
			});
			context.waitTicks(10);
			context.takeScreenshot(TestScreenshotOptions.of("cart_menu").disableCounterPrefix().withSize(1280, 720));
		}
	}
}
